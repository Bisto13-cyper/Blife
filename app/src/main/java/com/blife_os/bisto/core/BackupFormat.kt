package com.blife_os.bisto.core

import java.util.Base64

/**
 * The whole-app backup file format, as pure logic: encode, decode, validate, preview.
 *
 * Version 2 is a complete snapshot, not a selection: every database table with every row and
 * column typed cell by cell, every preference with its type, and the image/attachment files
 * as base64 assets. IDs are stored as they are, so a restore puts back the same database,
 * cross-references included. Version 1 files (the old lossy export) are still read, as a
 * legacy payload the repository appends the way it always did.
 *
 * ```json
 * {"app":"Blife","version":2,"exportedAt":1735689600000,"schemaVersion":29,
 *  "tables":{"notes":[{"id":{"t":"n","v":3},"title":{"t":"s","v":"…"}}]},
 *  "preferences":{"page_swipe_enabled":{"t":"b","v":true}},
 *  "assets":[{"path":"images/abc.jpg","base64":"…"}]}
 * ```
 *
 * Cell types: `s` string, `n` number, `b` boolean, `null`, `blob` (base64). Numbers travel
 * as JSON numbers, so integers are exact up to 2^53 — far beyond any id or timestamp here.
 * Preference types: `s`, `b`, `i` (Int), `l` (Long), `f` (Float), `ss` (string set).
 *
 * Validation rejects anything that is not a Blife backup, a version from the future, malformed
 * JSON or shapes, unsafe asset paths, and anything over the size caps below — before a single
 * row is touched. Tables this build does not know are not an error: they are named in the
 * preview so the restore can skip and report them instead of failing on a newer backup.
 */
data class BackupCell(val type: String, val value: Any?) {

    // ByteArray does not compare by content, so blob cells need their own equality.
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BackupCell || type != other.type) return false
        return if (value is ByteArray && other.value is ByteArray) {
            value.contentEquals(other.value)
        } else {
            value == other.value
        }
    }

    override fun hashCode(): Int =
        31 * type.hashCode() + if (value is ByteArray) value.contentHashCode() else value.hashCode()

    companion object {
        const val TEXT = "s"
        const val NUMBER = "n"
        const val BOOLEAN = "b"
        const val NULL = "null"
        const val BLOB = "blob"

        fun text(value: String) = BackupCell(TEXT, value)
        fun number(value: Number) = BackupCell(NUMBER, value.toDouble())
        fun boolean(value: Boolean) = BackupCell(BOOLEAN, value)
        fun blob(value: ByteArray) = BackupCell(BLOB, value)
        val NULL_CELL = BackupCell(NULL, null)
    }
}

/** One file carried inside the backup, at a path relative to the app's files directory. */
data class BackupAsset(val path: String, val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean =
        other is BackupAsset && path == other.path && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * path.hashCode() + bytes.contentHashCode()
}

/** A complete version 2 snapshot, ready to encode or freshly decoded. */
data class BackupData(
    val exportedAt: Long,
    val schemaVersion: Int,
    val tables: Map<String, List<Map<String, BackupCell>>>,
    val preferences: Map<String, Any?>,
    val assets: List<BackupAsset>
)

/** What a backup contains, without restoring it: counts per table, assets, preferences. */
data class BackupPreview(
    val version: Int,
    val exportedAt: Long,
    val schemaVersion: Int,
    /** True for a version 1 file, which appends instead of replacing. */
    val legacy: Boolean,
    val tableCounts: Map<String, Int>,
    val totalRows: Int,
    val assetCount: Int,
    val assetBytes: Long,
    val preferenceCount: Int,
    /** Tables in the file that this build has no table for; a restore skips and reports them. */
    val unknownTables: List<String>,
    val warnings: List<String>
)

/** A backup that passed validation, in whichever version it was written. */
sealed interface DecodedBackup {
    val preview: BackupPreview

    data class V2(val data: BackupData, override val preview: BackupPreview) : DecodedBackup

    /** The old shape, kept as its parsed JSON for the repository's append import. */
    data class V1(val root: JsonValue.Obj, override val preview: BackupPreview) : DecodedBackup
}

/** The file is not a backup this build can restore; the message says why, for the user. */
class BackupException(message: String) : IllegalArgumentException(message)

object BackupFormat {

    const val APP = "Blife"
    const val VERSION = 2

    // Caps: generous for a personal database, small enough that a hostile or corrupted file
    // cannot exhaust memory before validation has had its say.
    const val MAX_TEXT_CHARS = 128 * 1024 * 1024
    const val MAX_TABLES = 256
    const val MAX_ROWS_PER_TABLE = 250_000
    const val MAX_TOTAL_ROWS = 1_000_000
    const val MAX_COLUMNS_PER_ROW = 256
    const val MAX_ASSETS = 4_096
    const val MAX_ASSET_BYTES = 32 * 1024 * 1024
    const val MAX_TOTAL_ASSET_BYTES = 128L * 1024 * 1024
    const val MAX_PREFERENCES = 4_096

    /**
     * The oversize gate, as a predicate on length so it can be boundary-tested
     * without allocating a cap-sized string (which OOMs small test heaps).
     */
    internal fun textTooLarge(length: Int): Boolean = length > MAX_TEXT_CHARS

    private val IDENTIFIER = Regex("[A-Za-z_][A-Za-z0-9_]*")
    private val LEGACY_KEYS = listOf("tasks", "projects", "notes", "quickNotes", "achievements", "timeEntries")

    // ---------- encode ----------

    /** Writes a version 2 backup. Throws [BackupException] if the snapshot is over a cap. */
    fun encode(data: BackupData): String {
        checkCaps(
            tableCount = data.tables.size,
            rowCounts = data.tables.values.map { it.size },
            assetCount = data.assets.size,
            assetBytes = data.assets.sumOf { it.bytes.size.toLong() },
            preferenceCount = data.preferences.size
        )
        data.assets.forEach { asset ->
            requireSafeAssetPath(asset.path)
            if (asset.bytes.size > MAX_ASSET_BYTES) {
                throw BackupException("asset ${asset.path} is larger than the backup limit")
            }
        }
        val root = MiniJson.obj(
            "app" to MiniJson.str(APP),
            "version" to MiniJson.num(VERSION),
            "exportedAt" to MiniJson.num(data.exportedAt),
            "schemaVersion" to MiniJson.num(data.schemaVersion),
            "tables" to JsonValue.Obj(
                data.tables.entries.sortedBy { it.key }.associate { (table, rows) ->
                    table to MiniJson.arr(rows.map { row ->
                        JsonValue.Obj(row.mapValues { (_, cell) -> encodeCell(cell) })
                    })
                }
            ),
            "preferences" to JsonValue.Obj(
                data.preferences.entries.sortedBy { it.key }
                    .associate { (key, value) -> key to encodePreference(key, value) }
            ),
            "assets" to MiniJson.arr(
                data.assets.sortedBy { it.path }.map { asset ->
                    MiniJson.obj(
                        "path" to MiniJson.str(asset.path),
                        "base64" to MiniJson.str(Base64.getEncoder().encodeToString(asset.bytes))
                    )
                }
            )
        )
        val text = MiniJson.write(root)
        // Never hand back a backup this build would refuse to restore:
        // base64 inflation can push a within-caps snapshot past the text
        // cap decode enforces. Failing here is reported to the user;
        // writing an unrestorable file would not be.
        if (textTooLarge(text.length)) {
            throw BackupException(
                "backup is larger than the backup limit; " +
                    "remove some large attachments and try again"
            )
        }
        return text
    }

    private fun encodeCell(cell: BackupCell): JsonValue = when (cell.type) {
        BackupCell.TEXT -> MiniJson.obj(
            "t" to MiniJson.str(cell.type),
            "v" to MiniJson.str(cell.value as? String ?: throw BackupException("text cell without text"))
        )
        BackupCell.NUMBER -> MiniJson.obj(
            "t" to MiniJson.str(cell.type),
            "v" to MiniJson.num(
                (cell.value as? Number)?.toDouble()
                    ?: throw BackupException("number cell without a number")
            )
        )
        BackupCell.BOOLEAN -> MiniJson.obj(
            "t" to MiniJson.str(cell.type),
            "v" to MiniJson.bool(cell.value as? Boolean ?: throw BackupException("boolean cell without a boolean"))
        )
        BackupCell.BLOB -> MiniJson.obj(
            "t" to MiniJson.str(cell.type),
            "v" to MiniJson.str(
                Base64.getEncoder().encodeToString(
                    cell.value as? ByteArray ?: throw BackupException("blob cell without bytes")
                )
            )
        )
        BackupCell.NULL -> MiniJson.obj("t" to MiniJson.str(cell.type), "v" to JsonValue.Null)
        else -> throw BackupException("unknown cell type ${cell.type}")
    }

    private fun encodePreference(key: String, value: Any?): JsonValue = when (value) {
        is String -> MiniJson.obj("t" to MiniJson.str("s"), "v" to MiniJson.str(value))
        is Boolean -> MiniJson.obj("t" to MiniJson.str("b"), "v" to MiniJson.bool(value))
        is Int -> MiniJson.obj("t" to MiniJson.str("i"), "v" to MiniJson.num(value))
        is Long -> MiniJson.obj("t" to MiniJson.str("l"), "v" to MiniJson.num(value))
        is Float -> MiniJson.obj("t" to MiniJson.str("f"), "v" to MiniJson.num(value.toDouble()))
        is Set<*> -> MiniJson.obj(
            "t" to MiniJson.str("ss"),
            "v" to MiniJson.arr(value.filterIsInstance<String>().sorted().map { MiniJson.str(it) })
        )
        else -> throw BackupException("preference $key has a type a backup cannot carry")
    }

    // ---------- decode / validate / preview ----------

    /**
     * Parses and fully validates a backup file, either version. [knownTables], when given,
     * names the tables this build has; anything else in the file is flagged in the preview
     * as unknown rather than rejected. Throws [BackupException] on anything unrestorable.
     */
    fun decodeAny(text: String, knownTables: Set<String>? = null): DecodedBackup {
        if (textTooLarge(text.length)) {
            throw BackupException("backup file is larger than the backup limit")
        }
        val root = try {
            MiniJson.parse(text)
        } catch (failure: Exception) {
            throw BackupException("backup file is not readable JSON: ${failure.message}")
        } as? JsonValue.Obj ?: throw BackupException("backup file is not a Blife backup")

        val app = (root.values["app"] as? JsonValue.Str)?.value
        if (app != APP) throw BackupException("not a Blife backup")
        val version = integral(root.values["version"], "version")
        return when {
            version == 1L -> decodeV1(root)
            version == VERSION.toLong() -> decodeV2(root, knownTables)
            version > VERSION -> throw BackupException(
                "backup version $version is newer than this build understands ($VERSION)"
            )
            else -> throw BackupException("backup version $version is not supported")
        }
    }

    /** Validates a backup and summarises it, without restoring anything. */
    fun preview(text: String, knownTables: Set<String>? = null): BackupPreview =
        decodeAny(text, knownTables).preview

    /** The same validation as [preview], for callers that only need the yes or the reason. */
    fun validate(text: String, knownTables: Set<String>? = null): BackupPreview =
        preview(text, knownTables)

    /** Decodes a version 2 backup, refusing a version 1 file by name. */
    fun decode(text: String, knownTables: Set<String>? = null): BackupData =
        when (val decoded = decodeAny(text, knownTables)) {
            is DecodedBackup.V2 -> decoded.data
            is DecodedBackup.V1 -> throw BackupException("version 1 backup has no complete snapshot")
        }

    private fun decodeV1(root: JsonValue.Obj): DecodedBackup.V1 {
        val counts = linkedMapOf<String, Int>()
        LEGACY_KEYS.forEach { key ->
            val value = root.values[key] ?: return@forEach
            val rows = value as? JsonValue.Arr
                ?: throw BackupException("version 1 backup field $key is not a list")
            if (rows.values.any { it !is JsonValue.Obj }) {
                throw BackupException("version 1 backup field $key holds a malformed entry")
            }
            counts[key] = rows.values.size
        }
        val preview = BackupPreview(
            version = 1,
            exportedAt = 0L,
            schemaVersion = 0,
            legacy = true,
            tableCounts = counts,
            totalRows = counts.values.sum(),
            assetCount = 0,
            assetBytes = 0L,
            preferenceCount = 0,
            unknownTables = emptyList(),
            warnings = listOf(
                "version 1 backup: only tasks, projects, notes, quick notes, achievements " +
                    "and time entries, appended as new rows; settings and images are not in it"
            )
        )
        return DecodedBackup.V1(root, preview)
    }

    private fun decodeV2(root: JsonValue.Obj, knownTables: Set<String>?): DecodedBackup.V2 {
        val exportedAt = integral(root.values["exportedAt"] ?: JsonValue.Num(0.0), "exportedAt")
        val schemaVersion = integral(root.values["schemaVersion"] ?: JsonValue.Num(0.0), "schemaVersion")
        if (exportedAt < 0 || schemaVersion < 0 || schemaVersion > Int.MAX_VALUE) {
            throw BackupException("backup header is malformed")
        }
        val tablesObj = root.values["tables"] as? JsonValue.Obj
            ?: throw BackupException("backup has no tables")
        if (tablesObj.values.size > MAX_TABLES) throw BackupException("backup has too many tables")

        val tables = linkedMapOf<String, List<Map<String, BackupCell>>>()
        var totalRows = 0
        tablesObj.values.forEach { (table, value) ->
            if (!IDENTIFIER.matches(table)) throw BackupException("malformed table name $table")
            val rows = value as? JsonValue.Arr
                ?: throw BackupException("table $table is not a list of rows")
            if (rows.values.size > MAX_ROWS_PER_TABLE) {
                throw BackupException("table $table has more rows than the backup limit")
            }
            totalRows += rows.values.size
            if (totalRows > MAX_TOTAL_ROWS) throw BackupException("backup has more rows than the backup limit")
            tables[table] = rows.values.map { rowValue ->
                val row = rowValue as? JsonValue.Obj
                    ?: throw BackupException("a row of $table is malformed")
                if (row.values.size > MAX_COLUMNS_PER_ROW) {
                    throw BackupException("a row of $table has too many columns")
                }
                row.values.mapValues { (column, cellValue) ->
                    if (!IDENTIFIER.matches(column)) {
                        throw BackupException("malformed column name $column in $table")
                    }
                    decodeCell(table, column, cellValue)
                }
            }
        }

        val preferences = linkedMapOf<String, Any?>()
        val preferencesObj = root.values["preferences"]
        if (preferencesObj != null) {
            val entries = (preferencesObj as? JsonValue.Obj)?.values
                ?: throw BackupException("backup preferences are malformed")
            if (entries.size > MAX_PREFERENCES) throw BackupException("backup has too many preferences")
            entries.forEach { (key, value) -> preferences[key] = decodePreference(key, value) }
        }

        val assets = mutableListOf<BackupAsset>()
        var assetBytes = 0L
        val assetsValue = root.values["assets"]
        if (assetsValue != null) {
            val entries = (assetsValue as? JsonValue.Arr)?.values
                ?: throw BackupException("backup assets are malformed")
            if (entries.size > MAX_ASSETS) throw BackupException("backup has too many files")
            entries.forEach { entry ->
                val obj = entry as? JsonValue.Obj ?: throw BackupException("a backup file entry is malformed")
                val path = (obj.values["path"] as? JsonValue.Str)?.value
                    ?: throw BackupException("a backup file has no path")
                requireSafeAssetPath(path)
                val base64 = (obj.values["base64"] as? JsonValue.Str)?.value
                    ?: throw BackupException("backup file $path has no content")
                val bytes = decodeBase64(base64, "backup file $path")
                if (bytes.size > MAX_ASSET_BYTES) {
                    throw BackupException("backup file $path is larger than the backup limit")
                }
                assetBytes += bytes.size
                if (assetBytes > MAX_TOTAL_ASSET_BYTES) {
                    throw BackupException("backup files are larger than the backup limit")
                }
                assets += BackupAsset(path, bytes)
            }
        }

        val unknownTables = if (knownTables == null) {
            emptyList()
        } else {
            tables.keys.filter { it !in knownTables }.sorted()
        }
        val warnings = mutableListOf<String>()
        if (unknownTables.isNotEmpty()) {
            warnings += "tables this build does not know will be skipped: " +
                unknownTables.joinToString(", ")
        }
        val preview = BackupPreview(
            version = VERSION,
            exportedAt = exportedAt,
            schemaVersion = schemaVersion.toInt(),
            legacy = false,
            tableCounts = tables.mapValues { it.value.size }.toSortedMap(),
            totalRows = totalRows,
            assetCount = assets.size,
            assetBytes = assetBytes,
            preferenceCount = preferences.size,
            unknownTables = unknownTables,
            warnings = warnings
        )
        return DecodedBackup.V2(
            BackupData(exportedAt, schemaVersion.toInt(), tables, preferences, assets),
            preview
        )
    }

    private fun decodeCell(table: String, column: String, value: JsonValue): BackupCell {
        val obj = value as? JsonValue.Obj
            ?: throw BackupException("cell $table.$column is malformed")
        val type = (obj.values["t"] as? JsonValue.Str)?.value
            ?: throw BackupException("cell $table.$column has no type")
        val cellValue = obj.values["v"]
        return when (type) {
            BackupCell.TEXT -> BackupCell.text(
                (cellValue as? JsonValue.Str)?.value
                    ?: throw BackupException("cell $table.$column is not text")
            )
            BackupCell.NUMBER -> BackupCell.number(
                (cellValue as? JsonValue.Num)?.value?.takeIf { it.isFinite() }
                    ?: throw BackupException("cell $table.$column is not a number")
            )
            BackupCell.BOOLEAN -> BackupCell.boolean(
                (cellValue as? JsonValue.Bool)?.value
                    ?: throw BackupException("cell $table.$column is not a boolean")
            )
            BackupCell.BLOB -> BackupCell.blob(
                decodeBase64(
                    (cellValue as? JsonValue.Str)?.value
                        ?: throw BackupException("cell $table.$column is not base64"),
                    "cell $table.$column"
                )
            )
            BackupCell.NULL -> BackupCell.NULL_CELL
            else -> throw BackupException("cell $table.$column has unknown type $type")
        }
    }

    private fun decodePreference(key: String, value: JsonValue): Any {
        val obj = value as? JsonValue.Obj
            ?: throw BackupException("preference $key is malformed")
        val type = (obj.values["t"] as? JsonValue.Str)?.value
            ?: throw BackupException("preference $key has no type")
        val prefValue = obj.values["v"]
        return when (type) {
            "s" -> (prefValue as? JsonValue.Str)?.value
                ?: throw BackupException("preference $key is not text")
            "b" -> (prefValue as? JsonValue.Bool)?.value
                ?: throw BackupException("preference $key is not a boolean")
            "i" -> integral(prefValue, "preference $key").also {
                if (it < Int.MIN_VALUE || it > Int.MAX_VALUE) {
                    throw BackupException("preference $key is out of range")
                }
            }.toInt()
            "l" -> integral(prefValue, "preference $key")
            "f" -> ((prefValue as? JsonValue.Num)?.value?.takeIf { it.isFinite() }
                ?: throw BackupException("preference $key is not a number")).toFloat()
            "ss" -> ((prefValue as? JsonValue.Arr)?.values
                ?: throw BackupException("preference $key is not a set"))
                .map {
                    (it as? JsonValue.Str)?.value
                        ?: throw BackupException("preference $key holds a non-text entry")
                }.toSet()
            else -> throw BackupException("preference $key has unknown type $type")
        }
    }

    // ---------- shared checks ----------

    /**
     * Asset paths are the one place a backup file names somewhere on disk, so they are held
     * to the two folders backups carry: no absolute paths, no `..`, no backslashes, no empty
     * segments. The repository checks again against the real files directory before writing.
     */
    fun requireSafeAssetPath(path: String) {
        val safe = path.length in 1..512 &&
            (path.startsWith("images/") || path.startsWith("attachments/")) &&
            !path.contains('\\') &&
            path.split('/').none { it.isEmpty() || it == "." || it == ".." }
        if (!safe) throw BackupException("unsafe backup file path: $path")
    }

    private fun checkCaps(
        tableCount: Int,
        rowCounts: List<Int>,
        assetCount: Int,
        assetBytes: Long,
        preferenceCount: Int
    ) {
        if (tableCount > MAX_TABLES) throw BackupException("too many tables for a backup")
        if (rowCounts.any { it > MAX_ROWS_PER_TABLE } || rowCounts.sum() > MAX_TOTAL_ROWS) {
            throw BackupException("too many rows for a backup")
        }
        if (assetCount > MAX_ASSETS || assetBytes > MAX_TOTAL_ASSET_BYTES) {
            throw BackupException("too many files for a backup")
        }
        if (preferenceCount > MAX_PREFERENCES) throw BackupException("too many preferences for a backup")
    }

    private fun integral(value: JsonValue?, what: String): Long {
        val number = (value as? JsonValue.Num)?.value
            ?: throw BackupException("backup $what is missing or not a number")
        if (!number.isFinite() || number % 1.0 != 0.0 ||
            number < Long.MIN_VALUE.toDouble() || number > Long.MAX_VALUE.toDouble()
        ) {
            throw BackupException("backup $what is not a whole number")
        }
        return number.toLong()
    }

    private fun decodeBase64(text: String, what: String): ByteArray = try {
        Base64.getDecoder().decode(text)
    } catch (failure: IllegalArgumentException) {
        throw BackupException("$what is not valid base64")
    }
}
