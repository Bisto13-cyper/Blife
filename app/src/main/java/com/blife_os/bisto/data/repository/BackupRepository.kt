package com.blife_os.bisto.data.repository

import android.content.Context
import android.database.Cursor
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.blife_os.bisto.core.BackupAsset
import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupException
import com.blife_os.bisto.core.BackupFormat
import com.blife_os.bisto.core.BackupPreview
import com.blife_os.bisto.core.DecodedBackup
import com.blife_os.bisto.core.JsonValue
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.AchievementEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.QuickNoteEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.data.entity.TimeEntryEntity
import com.blife_os.bisto.data.prefs.Preferences
import java.io.File
import java.time.LocalDate

/** What a restore actually did, so the screen can say it instead of guessing. */
data class BackupImportResult(
    /** Rows written: replaced rows for a v2 backup, appended rows for a v1 backup. */
    val importedRows: Int,
    /** Tables in the file this build has no table for; skipped, never silently dropped. */
    val skippedTables: List<String>,
    val warnings: List<String>,
    val restoredAssets: Int = 0,
    val restoredPreferences: Int = 0,
    /** True when the file was a version 1 backup, appended the old way. */
    val legacy: Boolean = false
)

/**
 * Export and import.
 *
 * JSON version 2 is the whole app: every table (found from `sqlite_master`, so a table added
 * by a later phase is in the backup without anyone remembering to add it here), every
 * preference, and the image/attachment files. Restoring it replaces those tables row for row
 * with the same ids, in one transaction, after the file has been validated and previewed.
 * Version 1 files still import the way they always did: appended as new rows.
 *
 * The Markdown export is for reading and keeping, and is deliberately not importable. It
 * lists everything it claims to: all notes (not only project notes) and all ideas included.
 */
class BackupRepository(
    private val db: BlifeDatabase,
    private val preferences: Preferences,
    context: Context
) {

    private val filesDir: File = context.applicationContext.filesDir
    private val appContext: Context = context.applicationContext

    // ---------- export ----------

    suspend fun exportJson(): String {
        val (schemaVersion, tables) = db.withTransaction {
            val sqlite = db.openHelper.readableDatabase
            sqlite.version to readAllTables(sqlite)
        }
        val data = BackupData(
            exportedAt = System.currentTimeMillis(),
            schemaVersion = schemaVersion,
            tables = tables,
            preferences = preferences.exportAll(),
            assets = readAssets()
        )
        return BackupFormat.encode(data)
    }

    /** Every user table with every row, typed cell by cell. Room's own tables stay out. */
    private fun readAllTables(sqlite: SupportSQLiteDatabase): Map<String, List<Map<String, BackupCell>>> {
        val tables = linkedMapOf<String, List<Map<String, BackupCell>>>()
        tableNames(sqlite).forEach { table ->
            val rows = mutableListOf<Map<String, BackupCell>>()
            sqlite.query("SELECT * FROM `$table`").use { cursor ->
                val columns = cursor.columnNames.toList()
                while (cursor.moveToNext()) {
                    rows += columns.mapIndexed { index, column -> column to readCell(cursor, index) }
                        .toMap()
                }
            }
            tables[table] = rows
        }
        return tables
    }

    private fun readCell(cursor: Cursor, index: Int): BackupCell = when (cursor.getType(index)) {
        Cursor.FIELD_TYPE_NULL -> BackupCell.NULL_CELL
        Cursor.FIELD_TYPE_INTEGER -> BackupCell.number(cursor.getLong(index))
        Cursor.FIELD_TYPE_FLOAT -> BackupCell.number(cursor.getDouble(index))
        Cursor.FIELD_TYPE_BLOB -> BackupCell.blob(cursor.getBlob(index) ?: ByteArray(0))
        else -> BackupCell.text(cursor.getString(index) ?: "")
    }

    /**
     * The files a backup carries: in-note images/covers and attachments, if
     * they exist. Sizes are checked from file lengths BEFORE reading, so an
     * oversize file fails with its name and size instead of being loaded
     * whole into memory first; nothing is silently left out of the backup.
     */
    private fun readAssets(): List<BackupAsset> {
        val assets = mutableListOf<BackupAsset>()
        var totalBytes = 0L
        ASSET_FOLDERS.forEach { folder ->
            val root = File(filesDir, folder)
            if (!root.isDirectory) return@forEach
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val relative = file.relativeTo(filesDir).path.replace(File.separatorChar, '/')
                val length = file.length()
                if (length > BackupFormat.MAX_ASSET_BYTES) {
                    throw BackupException(
                        "file $relative is ${length / (1024 * 1024)} MB, larger than " +
                            "the ${BackupFormat.MAX_ASSET_BYTES / (1024 * 1024)} MB " +
                            "backup limit; remove it and export again"
                    )
                }
                totalBytes += length
                if (totalBytes > BackupFormat.MAX_TOTAL_ASSET_BYTES) {
                    throw BackupException(
                        "stored files total more than the " +
                            "${BackupFormat.MAX_TOTAL_ASSET_BYTES / (1024 * 1024)} MB " +
                            "backup limit; remove some large attachments and export again"
                    )
                }
                if (assets.size >= BackupFormat.MAX_ASSETS) {
                    throw BackupException(
                        "more than ${BackupFormat.MAX_ASSETS} stored files; " +
                            "the backup limit is ${BackupFormat.MAX_ASSETS}"
                    )
                }
                assets += BackupAsset(relative, file.readBytes())
            }
        }
        return assets.sortedBy { it.path }
    }

    suspend fun exportMarkdown(): String = db.withTransaction {
        val builder = StringBuilder()
        builder.append("# Blife backup\n\n")
        builder.append("Tasks\n\n")
        db.taskDao().listAll().forEach { task ->
            builder.append("- [${if (task.status == TaskStatus.DONE) "x" else " "}] ")
                .append(task.title)
                .append(" · ").append(task.date)
                .append(" · ").append(task.priority.name.lowercase())
                .append('\n')
            if (task.notes.isNotBlank()) builder.append("  > ").append(task.notes.replace("\n", " ")).append('\n')
        }
        builder.append("\nProjects\n\n")
        val projects = db.projectDao().listAll()
        projects.forEach { project ->
            builder.append("## ").append(project.name).append('\n')
            if (project.description.isNotBlank()) builder.append(project.description).append('\n')
            builder.append("Status: ").append(project.status.name.lowercase()).append("\n\n")
        }
        // Every note, project-attached or not: the old export silently omitted the rest.
        builder.append("\nNotes\n\n")
        val projectNames = projects.associate { it.id to it.name }
        db.noteDao().listAll().forEach { note ->
            builder.append("## ").append(note.title.ifBlank { "Untitled" }).append('\n')
            note.projectId?.let { projectId ->
                projectNames[projectId]?.let { builder.append("Project: ").append(it).append("\n\n") }
            }
            if (note.bodyMarkdown.isNotBlank()) builder.append(note.bodyMarkdown).append("\n\n")
        }
        builder.append("\nIdeas\n\n")
        db.ideaDao().listAll().forEach { idea ->
            builder.append("## ").append(idea.title.ifBlank { "Untitled" }).append('\n')
            builder.append("Status: ").append(idea.status.name.lowercase())
                .append(" · Priority: ").append(idea.priority.name.lowercase())
                .append(" · ").append(
                    when (idea.kind.name) {
                        "ONE_LINE" -> "one-line"
                        "TODO" -> "to-do"
                        else -> "full"
                    }
                )
            idea.reminderAt?.let { at ->
                builder.append(" · Reminder: ")
                    .append(java.time.Instant.ofEpochMilli(at).toString())
            }
            builder.append("\n\n")
            if (idea.notes.isNotBlank()) builder.append(idea.notes).append("\n\n")
        }
        builder.append("\nQuick notes\n\n")
        db.quickNoteDao().listAll().forEach { note ->
            builder.append("- ").append(note.text.replace("\n", " ")).append('\n')
        }
        builder.append("\nAchievements\n\n")
        db.achievementDao().listAll().forEach { achievement ->
            builder.append("- ").append(achievement.date).append(" · ").append(achievement.title)
            if (achievement.note.isNotBlank()) builder.append(" — ").append(achievement.note.replace("\n", " "))
            builder.append('\n')
        }
        builder.toString()
    }

    // ---------- import ----------

    /** Validates a backup file and summarises it, without changing anything. */
    suspend fun previewImport(text: String): BackupPreview =
        BackupFormat.preview(text, knownTables())

    /** Import for the existing screen: rows written, or a thrown BackupException with why. */
    suspend fun importJson(text: String): Int = importJsonDetailed(text).importedRows

    /**
     * Validates first, then restores. A v2 backup replaces every table it carries (ids
     * preserved) in one transaction, then writes its files and preferences; tables it does
     * not carry are left as they are and named in the warnings, and tables this build does
     * not know are skipped and reported. A v1 backup appends, as it always did.
     */
    suspend fun importJsonDetailed(text: String): BackupImportResult {
        val known = knownTables()
        return when (val decoded = BackupFormat.decodeAny(text, known)) {
            is DecodedBackup.V1 -> BackupImportResult(
                importedRows = importLegacy(decoded.root),
                skippedTables = emptyList(),
                warnings = decoded.preview.warnings,
                legacy = true
            )
            is DecodedBackup.V2 -> restore(decoded)
        }
    }

    private suspend fun restore(decoded: DecodedBackup.V2): BackupImportResult {
        val restoreStartedAt = System.currentTimeMillis()
        val data = decoded.data
        val warnings = decoded.preview.warnings.toMutableList()
        val skippedTables = decoded.preview.unknownTables
        var importedRows = 0

        db.withTransaction {
            val sqlite = db.openHelper.writableDatabase
            val present = tableNames(sqlite).toSet()
            val absent = present.filter { it !in data.tables }.sorted()
            if (absent.isNotEmpty()) {
                warnings += "tables not in this backup were left as they are: " +
                    absent.joinToString(", ")
            }
            val columnsByTable = present.associateWith { columnNames(sqlite, it).toSet() }
            val toRestore = data.tables.filterKeys { it in present }

            // Unknown columns (a newer build's) are skipped per table and reported once,
            // instead of failing the whole restore on one column.
            toRestore.forEach { (table, rows) ->
                val knownColumns = columnsByTable.getValue(table)
                val unknownColumns = rows.flatMap { it.keys }.toSet() - knownColumns
                if (unknownColumns.isNotEmpty()) {
                    warnings += "columns this build does not know were skipped in $table: " +
                        unknownColumns.sorted().joinToString(", ")
                }
            }

            // Phase 7: a pre-v33 backup has no stableId column and a damaged
            // one may repeat ids. Substitute a fresh UUID for every blank,
            // invalid or duplicate stable id before inserting, so the unique
            // index can never fail the restore halfway; valid ids — and the
            // relations pointing at them — survive exactly.
            var mintedStableIds = 0
            val prepared = toRestore.mapValues { (table, rows) ->
                if (table !in com.blife_os.bisto.data.BlifeMigrations.STABLE_ID_TABLES_CURRENT) {
                    rows
                } else {
                    val seen = mutableSetOf<String>()
                    rows.map { row ->
                        val current = (row["stableId"]?.value as? String).orEmpty()
                        if (com.blife_os.bisto.core.StableIds.isValid(current) &&
                            seen.add(current)
                        ) {
                            row
                        } else {
                            mintedStableIds++
                            val fresh = com.blife_os.bisto.core.StableIds.newId()
                            seen += fresh
                            row + ("stableId" to BackupCell.text(fresh))
                        }
                    }
                }
            }
            if (mintedStableIds > 0) {
                warnings += "$mintedStableIds row(s) had no usable stable id " +
                    "and were given a fresh one"
            }
            // A backup from before relations existed must not leave today's
            // links pointing at the entities it just replaced.
            if ("relations" in present && "relations" !in data.tables) {
                sqlite.execSQL("DELETE FROM `relations`")
                warnings += "this backup predates links between items, " +
                    "so existing links were cleared"
            }
            // Same rule for version history (Phase 8): a pre-history backup
            // replaces the documents, so today's versions would point at
            // documents that no longer exist in that form. Clear + warn.
            val historyAbsent = listOf("history_versions", "history_blobs")
                .filter { it in present && it !in data.tables }
            if (historyAbsent.isNotEmpty()) {
                historyAbsent.forEach { sqlite.execSQL("DELETE FROM `$it`") }
                warnings += "this backup predates version history, " +
                    "so existing saved versions were cleared"
            }

            toRestore.keys.forEach { table -> sqlite.execSQL("DELETE FROM `$table`") }
            prepared.forEach { (table, rows) ->
                val knownColumns = columnsByTable.getValue(table)
                rows.forEach { row ->
                    val columns = row.keys.filter { it in knownColumns }
                    if (columns.isEmpty()) {
                        sqlite.execSQL("INSERT INTO `$table` DEFAULT VALUES")
                    } else {
                        val placeholders = columns.joinToString(", ") { "?" }
                        val sql = "INSERT INTO `$table` (" +
                            columns.joinToString(", ") { "`$it`" } +
                            ") VALUES ($placeholders)"
                        sqlite.execSQL(sql, columns.map { bindValue(row.getValue(it)) }.toTypedArray())
                    }
                    importedRows++
                }
            }
        }

        // Files and preferences after the database transaction: if a file cannot be written
        // the restored rows still stand, and the failure is reported, not hidden.
        var restoredAssets = 0
        data.assets.forEach { asset ->
            val failure = runCatching { writeAsset(asset) }.exceptionOrNull()
            if (failure == null) {
                restoredAssets++
            } else {
                warnings += "could not restore file ${asset.path}: ${failure.message}"
            }
        }
        preferences.importAll(data.preferences)

        // History integrity (Phase 8): backup restore is generic and does
        // not validate manifests, so prune versions whose manifest does not
        // decode and blobs no surviving manifest references. Live documents
        // are never touched by this.
        runCatching {
            val historyRepo = com.blife_os.bisto.data.history.HistoryRepository(db)
            val pruned = historyRepo.pruneDamaged()
            if (pruned > 0) {
                warnings += "$pruned damaged saved version(s) were removed after restore"
            }
        }.onFailure { failure ->
            warnings += "version history could not be checked after restore: ${failure.message}"
        }

        // Stale files: restore replaces tables/prefs/assets, but files only
        // the pre-restore state referenced used to linger forever and be
        // resurrected into every later backup (a stale oversize file then
        // breaks export with no way to remove it). Delete on-disk files
        // nothing surviving references, and say how many. V2 only: a v1
        // backup appends and carries no assets, so cleanup never runs there.
        runCatching {
            val removed = deleteStaleAssets(
                backupPaths = data.assets.map { it.path }.toSet(),
                restoreStartedAt = restoreStartedAt
            )
            if (removed > 0) {
                warnings += "$removed stored file(s) nothing references " +
                    "after restore were removed"
            }
        }.onFailure { failure ->
            warnings += "stale stored files could not be checked after " +
                "restore: ${failure.message}"
        }

        // Missing files, said out loud: rows/preferences may point at
        // app files this backup did not carry (an older or trimmed
        // backup, a failed file write above). The reference would
        // otherwise dangle silently until something opens it — a sheet
        // file cell, a cover, a default cover. Scan the surviving live
        // state (every table text cell + every preference string);
        // history-only references are reported when that version is
        // restored, as before. Advisory: nothing is deleted or rewritten.
        runCatching {
            val texts = readAllTables(db.openHelper.readableDatabase).values
                .flatMap { rows -> rows.flatMap { it.values } }
                .mapNotNull { it.value as? String } +
                preferences.exportAll().values.flatMap { value ->
                    when (value) {
                        is String -> listOf(value)
                        is Set<*> -> value.filterIsInstance<String>()
                        else -> emptyList()
                    }
                }
            val missing = com.blife_os.bisto.core.FileReferences
                .missingAmong(texts) { path -> File(filesDir, path).isFile }
            if (missing.isNotEmpty()) {
                warnings += "${missing.size} referenced file(s) are not on " +
                    "this device after restore (e.g. ${missing.first()}); " +
                    "they will show as missing where they are used"
            }
        }.onFailure { failure ->
            warnings += "referenced files could not be checked after " +
                "restore: ${failure.message}"
        }

        // Restored idea reminders (Phase 3) need their work back: the rows carry
        // reminderAt/reminderFired, but WorkManager state is not in the backup.
        // Past-due unfired reminders schedule with zero delay and deliver late.
        runCatching {
            IdeaRepository(db) { preferences.protectedFilePaths() }.pendingReminders().forEach { idea ->
                idea.reminderAt?.let { at ->
                    com.blife_os.bisto.work.ReminderScheduler
                        .enqueueIdeaReminder(appContext, idea.id, at)
                }
            }
        }.onFailure { failure ->
            warnings += "idea reminders could not be rescheduled: ${failure.message}"
        }

        // Clock (G11): clock_alarms/clock_timers ride the generic
        // table backup; AlarmManager state does not. Re-arm from the
        // restored rows now (app start and boot also re-arm, so a
        // failure here is a warning, not a lost alarm). An older
        // backup without the tables leaves Clock untouched and is
        // already named in the absent-tables warning above.
        runCatching {
            com.blife_os.bisto.clock.ClockScheduler.rescheduleAll(appContext)
            if ("clock_alarms" in data.tables) {
                warnings += "clock alarms and timers were rescheduled " +
                    "from the restored rows"
            }
        }.onFailure { failure ->
            warnings += "clock alarms could not be rescheduled yet " +
                "(${failure.message}); they re-arm on next app start"
        }

        return BackupImportResult(
            importedRows = importedRows,
            skippedTables = skippedTables,
            warnings = warnings,
            restoredAssets = restoredAssets,
            restoredPreferences = data.preferences.size,
            legacy = false
        )
    }

    /**
     * Deletes files under images//attachments/ that nothing surviving a
     * restore references. The keep-set is deliberately wide, because a
     * wrong delete is data loss and a wrong keep is only a leaked file:
     * every asset the backup carried, every path mentioned in any
     * post-restore table text cell (covers tables the backup did not carry
     * and left intact, and rows whose asset the backup omitted), every
     * path in restored preferences (default covers/backgrounds), and every
     * path a surviving history version references (fail-closed if history
     * cannot be fully read). Files modified since the restore began are
     * never touched, so a concurrent attach cannot lose its copy.
     * Returns how many files were removed.
     */
    private suspend fun deleteStaleAssets(
        backupPaths: Set<String>,
        restoreStartedAt: Long
    ): Int {
        val onDisk = mutableMapOf<String, File>()
        ASSET_FOLDERS.forEach { folder ->
            val root = File(filesDir, folder)
            if (!root.isDirectory) return@forEach
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val relative = file.relativeTo(filesDir).path
                    .replace(File.separatorChar, '/')
                if (file.lastModified() < restoreStartedAt) {
                    onDisk[relative] = file
                }
            }
        }
        var candidates = onDisk.keys - backupPaths
        if (candidates.isEmpty()) return 0
        candidates -= preferences.protectedFilePaths()
        if (candidates.isEmpty()) return 0
        val tableTexts = readAllTables(db.openHelper.readableDatabase).values
            .flatMap { rows -> rows.flatMap { it.values } }
            .mapNotNull { it.value as? String }
        candidates -= com.blife_os.bisto.core.FileReferences
            .referencedAmong(candidates, tableTexts)
        if (candidates.isEmpty()) return 0
        val prefTexts = preferences.exportAll().values.flatMap { value ->
            when (value) {
                is String -> listOf(value)
                is Set<*> -> value.filterIsInstance<String>()
                else -> emptyList()
            }
        }
        candidates -= com.blife_os.bisto.core.FileReferences
            .referencedAmong(candidates, prefTexts)
        if (candidates.isEmpty()) return 0
        candidates -= com.blife_os.bisto.data.history.HistoryRepository(db)
            .referencedAmong(candidates)
        var removed = 0
        candidates.forEach { path ->
            if (onDisk[path]?.delete() == true) removed++
        }
        // Prune subdirectories the deletions emptied (never the roots).
        ASSET_FOLDERS.forEach { folder ->
            File(filesDir, folder).walkBottomUp()
                .filter { it.isDirectory && it.name != folder }
                .forEach { dir -> if (dir.list()?.isEmpty() == true) dir.delete() }
        }
        return removed
    }

    private fun bindValue(cell: BackupCell): Any? = when (cell.type) {
        BackupCell.NULL -> null
        BackupCell.TEXT -> cell.value as String
        BackupCell.BOOLEAN -> if (cell.value as Boolean) 1L else 0L
        BackupCell.BLOB -> cell.value as ByteArray
        BackupCell.NUMBER -> {
            val number = cell.value as Double
            if (number % 1.0 == 0.0 && number >= Long.MIN_VALUE.toDouble() &&
                number <= Long.MAX_VALUE.toDouble()
            ) {
                number.toLong()
            } else {
                number
            }
        }
        else -> null
    }

    /**
     * Writes one restored file under filesDir. The path was already held to images/ and
     * attachments/ by BackupFormat; the canonical-path check here is the second lock, so a
     * crafted path can never write outside the app's own files.
     */
    private fun writeAsset(asset: BackupAsset) {
        BackupFormat.requireSafeAssetPath(asset.path)
        val target = File(filesDir, asset.path)
        val filesRoot = filesDir.canonicalFile
        val canonicalTarget = target.canonicalFile
        require(canonicalTarget.path.startsWith(filesRoot.path + File.separator)) {
            "path escapes the app files directory"
        }
        canonicalTarget.parentFile?.mkdirs()
        canonicalTarget.writeBytes(asset.bytes)
    }

    // ---------- schema discovery ----------

    private suspend fun knownTables(): Set<String> = db.withTransaction {
        tableNames(db.openHelper.readableDatabase).toSet()
    }

    private fun tableNames(sqlite: SupportSQLiteDatabase): List<String> {
        val names = mutableListOf<String>()
        sqlite.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT IN ('sqlite_sequence', 'room_master_table') " +
                "AND name NOT LIKE 'sqlite_%' ORDER BY name"
        ).use { cursor ->
            while (cursor.moveToNext()) cursor.getString(0)?.let { names += it }
        }
        return names
    }

    private fun columnNames(sqlite: SupportSQLiteDatabase, table: String): List<String> {
        val names = mutableListOf<String>()
        sqlite.query("PRAGMA table_info(`$table`)").use { cursor ->
            while (cursor.moveToNext()) cursor.getString(1)?.let { names += it }
        }
        return names
    }

    // ---------- version 1: the old append import, unchanged in behaviour ----------

    private suspend fun importLegacy(root: JsonValue.Obj): Int = db.withTransaction {
        var imported = 0

        fun objects(key: String): List<JsonValue.Obj> =
            (root.values[key] as? JsonValue.Arr)?.values?.filterIsInstance<JsonValue.Obj>() ?: emptyList()

        fun stringOf(obj: JsonValue.Obj, key: String): String =
            (obj.values[key] as? JsonValue.Str)?.value ?: ""

        fun longOf(obj: JsonValue.Obj, key: String): Long =
            (obj.values[key] as? JsonValue.Num)?.value?.toLong() ?: 0L

        objects("tasks").forEach { obj ->
            val title = stringOf(obj, "title")
            if (title.isNotBlank()) {
                db.taskDao().insert(
                    TaskEntity(
                        title = title,
                        notes = stringOf(obj, "notes"),
                        date = runCatching { LocalDate.parse(stringOf(obj, "date")) }.getOrDefault(LocalDate.now()),
                        priority = runCatching { Priority.valueOf(stringOf(obj, "priority")) }.getOrDefault(Priority.NORMAL),
                        status = runCatching { TaskStatus.valueOf(stringOf(obj, "status")) }.getOrDefault(TaskStatus.TODO),
                        kind = runCatching { TaskKind.valueOf(stringOf(obj, "kind")) }.getOrDefault(TaskKind.TASK),
                        rolloverCount = longOf(obj, "rolloverCount").toInt(),
                        pinned = (obj.values["pinned"] as? JsonValue.Bool)?.value ?: false
                    )
                )
                imported++
            }
        }

        objects("projects").forEach { obj ->
            val name = stringOf(obj, "name")
            if (name.isNotBlank()) {
                db.projectDao().insert(
                    ProjectEntity(name = name, description = stringOf(obj, "description"))
                )
                imported++
            }
        }

        objects("notes").forEach { obj ->
            val title = stringOf(obj, "title")
            if (title.isNotBlank()) {
                db.noteDao().insert(NoteEntity(title = title, bodyMarkdown = stringOf(obj, "body")))
                imported++
            }
        }

        objects("quickNotes").forEach { obj ->
            val textValue = stringOf(obj, "text")
            if (textValue.isNotBlank()) {
                db.quickNoteDao().insert(
                    QuickNoteEntity(text = textValue, createdAt = longOf(obj, "createdAt"))
                )
                imported++
            }
        }

        objects("achievements").forEach { obj ->
            val title = stringOf(obj, "title")
            if (title.isNotBlank()) {
                db.achievementDao().insert(
                    AchievementEntity(
                        title = title,
                        note = stringOf(obj, "note"),
                        date = runCatching { LocalDate.parse(stringOf(obj, "date")) }.getOrDefault(LocalDate.now())
                    )
                )
                imported++
            }
        }

        objects("timeEntries").forEach { obj ->
            val startedAt = longOf(obj, "startedAt")
            if (startedAt > 0) {
                db.timeEntryDao().insert(
                    TimeEntryEntity(
                        label = stringOf(obj, "label"),
                        startedAt = startedAt,
                        endedAt = longOf(obj, "endedAt").takeIf { it > 0 },
                        date = runCatching { LocalDate.parse(stringOf(obj, "date")) }.getOrDefault(LocalDate.now())
                    )
                )
                imported++
            }
        }

        imported
    }

    private companion object {
        val ASSET_FOLDERS = listOf("images", "attachments")
    }
}
