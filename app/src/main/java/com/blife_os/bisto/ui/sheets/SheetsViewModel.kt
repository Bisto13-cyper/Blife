package com.blife_os.bisto.ui.sheets

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.ModelNameProblem
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.GroupNameProblem
import com.blife_os.bisto.core.SheetExchange
import com.blife_os.bisto.core.SheetGroups
import com.blife_os.bisto.core.SheetModel
import com.blife_os.bisto.core.SheetModels
import com.blife_os.bisto.core.SheetGrid
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetGroupEntity
import com.blife_os.bisto.data.entity.SheetModelEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.data.entity.SheetEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction

class SheetsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database
    private val prefs = (application as BlifeApplication).preferences
    private val historyRepo =
        com.blife_os.bisto.data.history.HistoryRepository(db)
    private val fileGuard =
        com.blife_os.bisto.data.repository.FileDeletionGuard(db) {
            prefs.protectedFilePaths()
        }

    val sheets: StateFlow<List<SheetEntity>> = db.sheetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _found = MutableStateFlow<List<SheetEntity>?>(null)

    /** The sheets a search turned up; null means he is not searching. */
    val found: StateFlow<List<SheetEntity>?> = _found.asStateFlow()

    /** Searches every sheet's title, note, columns and cells. A blank query clears the search. */
    fun search(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _found.value = null
            return
        }
        viewModelScope.launch {
            _found.value = runCatching { db.sheetDao().searchDeep(clean) }
                .getOrDefault(emptyList())
        }
    }

    /** The shapes he saved himself, oldest first, offered next to the three the app ships with. */
    val savedModels: StateFlow<List<SheetModel>> = db.sheetModelDao().observeAll()
        .map { rows ->
            rows.mapNotNull { runCatching { it.toSheetModel() }.getOrNull() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var builtInModels: List<SheetModel> = emptyList()
    private val modelActions = SheetModelActions(db) { builtInModels }

    /** The shapes the app ships with, named with whatever the screen passes in for its language. */
    fun builtIns(
        subject: String,
        exam: String,
        score: String,
        max: String,
        percent: String,
        weight: String
    ): List<SheetModel> = SheetModels.builtIns(subject, exam, score, max, percent, weight)
        .also { builtInModels = it }

    /** What an import turned out to be, so the screen can say it plainly. */
    sealed interface ImportOutcome {
        data class SheetMade(val title: String) : ImportOutcome
        data class SheetUpdated(val title: String, val detail: String) : ImportOutcome
        data class ModelSaved(val name: String) : ImportOutcome
        data class Refused(val message: String) : ImportOutcome
    }

    /** A validated import file plus its preview; nothing is written until commit. */
    sealed interface ParsedImport {
        data class Ready(
            val payload: com.blife_os.bisto.core.SheetPayload,
            val preview: com.blife_os.bisto.core.SheetImportPreview,
            val fileName: String,
            /** Saved model with the same name, when a model import could replace it. */
            val existingModelId: Long? = null
        ) : ParsedImport

        data class Refused(val message: String) : ParsedImport
    }

    /**
     * Phase 6 import, step one: parse and validate only (CSV sniffing/inference or
     * BCSV v1/v2/v3 with caps, asset hashes and reference checks), resolve person
     * references against the local people, and build the preview the user confirms.
     * A refused file has changed nothing.
     */
    suspend fun parseImport(text: String, fileName: String): ParsedImport =
        // Parsing/base64/hashing a file up to the 64 MB cap is not main-thread work.
        withContext(Dispatchers.Default) { parseImportImpl(text, fileName) }

    private suspend fun parseImportImpl(text: String, fileName: String): ParsedImport {
        val trimmed = text.trimStart()
        val read = if (trimmed.startsWith(SheetExchange.MAGIC)) {
            SheetExchange.fromBcsv(trimmed)
        } else {
            SheetExchange.fromCsv(text)
        }
        if (read is SheetExchange.Result.Refused) {
            return ParsedImport.Refused(
                when (read.problem) {
                    SheetExchange.Problem.UNSUPPORTED_VERSION ->
                        "version ${read.version ?: 0}"
                    else -> read.problem.name
                }
            )
        }
        val payload = (read as SheetExchange.Result.Ok).payload
        // Phase 7: references resolve by stable id, any kind; legacy person
        // cells by their old numeric id. Snapshots never count unresolved.
        val knownIds = buildSet {
            db.personDao().listAll().forEach {
                add("person:" + it.stableId); add("person:" + it.id)
            }
            db.noteDao().listAll().forEach { add("note:" + it.stableId) }
            db.ideaDao().listAll().forEach { add("idea:" + it.stableId) }
            db.projectDao().listAll().forEach { add("project:" + it.stableId) }
            db.sheetDao().listAll().forEach { add("sheet:" + it.stableId) }
        }
        val unresolved = com.blife_os.bisto.core.SheetImport
            .unresolvedReferences(payload, knownIds)
        val extra = mutableListOf<String>()
        extra += com.blife_os.bisto.core.SheetImport
            .referenceWarnings(payload, knownIds)
        if (payload.stableId.isNotBlank() &&
            db.sheetDao().byStableId(payload.stableId) != null
        ) {
            extra += "This sheet already exists here (same stable id): " +
                "creating new keeps both under a fresh identity; merge or " +
                "replace updates the existing sheet."
        }
        var existingModelId: Long? = null
        if (payload.kind == SheetExchange.KIND_MODEL) {
            val name = payload.title.trim()
                .ifBlank { fileName.substringBeforeLast('.').ifBlank { "Model" } }
            existingModelId = db.sheetModelDao().listAll()
                .firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
            if (existingModelId != null) {
                extra += "A model named \"$name\" already exists; creating new " +
                    "will be refused, or replace it after confirmation."
            }
            if (payload.assets.isNotEmpty() || payload.views.isNotEmpty() ||
                payload.typed().isNotEmpty()
            ) {
                extra += "Models carry the shape only: rows, views and embedded " +
                    "images in this file are not stored with the model."
            }
        }
        return ParsedImport.Ready(
            payload = payload,
            preview = com.blife_os.bisto.core.SheetImport.preview(
                payload,
                unresolvedReferences = unresolved.size,
                extraWarnings = extra
            ),
            fileName = fileName,
            existingModelId = existingModelId
        )
    }

    /**
     * Phase 6 import, step two: commit under the conflict choice the user picked
     * in the preview. Assets are remapped to content-addressed names and written
     * first; the database change is one transaction; if it fails, newly written
     * asset files that nothing references are removed again. Replace is only
     * reachable from the explicit confirmation in the UI.
     */
    suspend fun commitImport(
        ready: ParsedImport.Ready,
        mode: com.blife_os.bisto.core.ConflictMode,
        targetSheetId: Long? = null
    ): ImportOutcome = withContext(Dispatchers.IO) {
        commitImportImpl(ready, mode, targetSheetId)
    }

    private suspend fun commitImportImpl(
        ready: ParsedImport.Ready,
        mode: com.blife_os.bisto.core.ConflictMode,
        targetSheetId: Long? = null
    ): ImportOutcome {
        val payload = com.blife_os.bisto.core.SheetImport.remapAssets(ready.payload)
        if (payload.kind == SheetExchange.KIND_MODEL) {
            return commitModelImport(ready, payload, mode)
        }
        // Validate the merge plan before writing any asset file.
        var mergePlan: com.blife_os.bisto.core.SheetImport.MergeOutcome.Ok? = null
        var target: SheetEntity? = null
        if (mode != com.blife_os.bisto.core.ConflictMode.CREATE_NEW) {
            target = targetSheetId?.let { db.sheetDao().byId(it) }
                ?: return ImportOutcome.Refused("NO_TARGET")
        }
        if (mode == com.blife_os.bisto.core.ConflictMode.MERGE) {
            val sheet = target!!
            val existingRows = db.sheetRowDao().forSheet(sheet.id)
            when (val plan = com.blife_os.bisto.core.SheetImport.planMerge(
                existingColumns = SheetCodec.decodeColumns(sheet.columnsJson),
                existingRows = existingRows.map { SheetCodec.decodeCells(it.cellsJson) },
                existingRowIds = existingRows.map { it.stableId },
                existingCreatedAt = existingRows.map { it.createdAt },
                existingUpdatedAt = existingRows.map { it.updatedAt },
                payload = payload
            )) {
                is com.blife_os.bisto.core.SheetImport.MergeOutcome.Refused ->
                    return ImportOutcome.Refused(plan.reason)
                is com.blife_os.bisto.core.SheetImport.MergeOutcome.Ok ->
                    mergePlan = plan
            }
        }
        val oldImages = if (mode == com.blife_os.bisto.core.ConflictMode.REPLACE) {
            db.sheetRowDao().forSheet(target!!.id).flatMap { row ->
                SheetCodec.decodeCells(row.cellsJson)
                    .filter {
                        it.type == com.blife_os.bisto.core.CellType.IMAGE ||
                            it.type == com.blife_os.bisto.core.CellType.FILE
                    }
                    .map { it.value }
            } + listOfNotNull(target.coverUri)
        } else {
            emptyList()
        }
        val newlyWritten = mutableListOf<java.io.File>()
        return try {
            writeAssets(payload, newlyWritten)
            val title = when (mode) {
                com.blife_os.bisto.core.ConflictMode.CREATE_NEW -> {
                    val name = payload.title
                        .ifBlank { ready.fileName.substringBeforeLast('.') }
                        .ifBlank { "Imported" }
                    makeSheet(name, payload)
                    name
                }
                com.blife_os.bisto.core.ConflictMode.MERGE -> {
                    mergeIntoSheet(target!!, payload, mergePlan!!)
                    target.title
                }
                com.blife_os.bisto.core.ConflictMode.REPLACE -> {
                    replaceSheet(target!!, payload)
                    target.title
                }
            }
            if (oldImages.isNotEmpty()) deleteUnreferencedImages(oldImages)
            when (mode) {
                com.blife_os.bisto.core.ConflictMode.CREATE_NEW ->
                    ImportOutcome.SheetMade(title)
                com.blife_os.bisto.core.ConflictMode.MERGE -> ImportOutcome.SheetUpdated(
                    title,
                    "merged: ${mergePlan!!.added} added, ${mergePlan.updated} updated"
                )
                com.blife_os.bisto.core.ConflictMode.REPLACE ->
                    ImportOutcome.SheetUpdated(title, "replaced")
            }
        } catch (failure: Exception) {
            // No orphans from a failed import: files this commit wrote and the
            // database does not reference are removed again.
            deleteUnreferencedImages(
                newlyWritten.map {
                    it.relativeTo(getApplication<Application>().filesDir).path
                }
            )
            ImportOutcome.Refused("IMPORT_FAILED")
        }
    }

    private suspend fun commitModelImport(
        ready: ParsedImport.Ready,
        payload: com.blife_os.bisto.core.SheetPayload,
        mode: com.blife_os.bisto.core.ConflictMode
    ): ImportOutcome {
        if (mode == com.blife_os.bisto.core.ConflictMode.MERGE) {
            return ImportOutcome.Refused("MERGE_MODEL")
        }
        val existing = builtInModels + db.sheetModelDao().listAll().map { it.toSheetModel() }
        val name = payload.title.trim()
            .ifBlank { ready.fileName.substringBeforeLast('.').ifBlank { "Model" } }
        val replacing = if (mode == com.blife_os.bisto.core.ConflictMode.REPLACE) {
            ready.existingModelId?.let { db.sheetModelDao().byId(it) }
                ?: return ImportOutcome.Refused("NO_TARGET")
        } else {
            null
        }
        val candidate = SheetModel(
            key = "candidate",
            name = name,
            type = payload.type,
            columns = SheetCodec.ensureIds(payload.columns),
            bands = payload.bands,
            restrictScores = payload.restrictScores,
            description = payload.description.ifBlank { payload.note },
            specialRows = payload.specialRows,
            theme = payload.theme,
            rules = payload.rules,
            id = replacing?.id ?: 0L,
            // Replace keeps the local model's identity; create-new preserves
            // the file's identity only when it is unknown here, else mints.
            stableId = replacing?.stableId ?: payload.stableId.takeIf {
                it.isNotBlank() && db.sheetModelDao().byStableId(it) == null
            }.orEmpty()
        )
        val others = existing.filter { it.id != candidate.id || it.id == 0L }
        when (SheetModels.validate(candidate, others)) {
            SheetModels.Refusal.DUPLICATE -> return ImportOutcome.Refused("DUPLICATE_NAME")
            SheetModels.Refusal.NO_COLUMNS -> return ImportOutcome.Refused("NO_COLUMNS")
            SheetModels.Refusal.TOO_MANY_COLUMNS ->
                return ImportOutcome.Refused("TOO_MANY_COLUMNS")
            SheetModels.Refusal.EMPTY -> return ImportOutcome.Refused("DUPLICATE_NAME")
            SheetModels.Refusal.TOO_LONG -> return ImportOutcome.Refused("TOO_LONG")
            else -> Unit
        }
        if (replacing == null && existing.any { SheetModels.sameShape(it, candidate) }) {
            return ImportOutcome.Refused("SAME_SHAPE")
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (replacing == null) {
                db.sheetModelDao().insert(candidate.toEntity(createdAt = now, updatedAt = now))
            } else {
                db.sheetModelDao().update(
                    candidate.toEntity(createdAt = replacing.createdAt, updatedAt = now)
                )
            }
        }
        return ImportOutcome.ModelSaved(name)
    }

    /** Writes embedded assets; existing identical content is reused, never overwritten. */
    private fun writeAssets(
        payload: com.blife_os.bisto.core.SheetPayload,
        newlyWritten: MutableList<java.io.File>
    ) {
        val filesDir = getApplication<Application>().filesDir
        payload.assets.forEach { asset ->
            require(SheetExchange.isSafeAssetPath(asset.path)) { "unsafe asset path" }
            val target = java.io.File(filesDir, asset.path)
            val canonicalRoot = filesDir.canonicalPath
            require(target.canonicalPath.startsWith(canonicalRoot)) { "asset escapes storage" }
            if (target.exists() && target.length() == asset.bytes.size.toLong()) {
                return@forEach
            }
            target.parentFile?.mkdirs()
            val temp = java.io.File(target.parentFile, target.name + ".tmp")
            try {
                temp.writeBytes(asset.bytes)
                if (!temp.renameTo(target)) {
                    target.writeBytes(asset.bytes)
                    temp.delete()
                }
            } catch (failure: Exception) {
                temp.delete()
                throw failure
            }
            newlyWritten += target
        }
    }

    /** Creates/finds the nested group path inside the caller's transaction. */
    private suspend fun ensureGroupPath(path: List<String>): Long {
        var parentId = SheetGroups.NO_GROUP
        for (name in path) {
            val existing = db.sheetGroupDao().listAll()
                .firstOrNull { it.parentId == parentId && it.name == name }
            parentId = existing?.id ?: db.sheetGroupDao().insert(
                SheetGroupEntity(
                    name = name,
                    parentId = parentId,
                    position = db.sheetGroupDao().listAll().size
                )
            )
        }
        return parentId
    }

    /**
     * Row identities for an import landing in [sheetId]: a file row id is
     * preserved when valid and not held by a row of another sheet (or an
     * earlier row of this file); otherwise a fresh id is minted. Identity is
     * never duplicated under the unique index.
     */
    private suspend fun landedRowIds(
        sheetId: Long,
        wanted: List<String>,
        count: Int
    ): List<String> {
        val taken = db.sheetRowDao().listAll()
            .filter { it.sheetId != sheetId }
            .map { it.stableId }.toMutableSet()
        return List(count) { index ->
            val candidate = wanted.getOrElse(index) { "" }
            if (com.blife_os.bisto.core.StableIds.isValid(candidate) &&
                candidate !in taken
            ) {
                taken += candidate
                candidate
            } else {
                com.blife_os.bisto.core.StableIds.newId().also { taken += it }
            }
        }
    }

    private suspend fun insertRowsAndViews(
        sheetId: Long,
        payload: com.blife_os.bisto.core.SheetPayload,
        columns: List<SheetColumn>
    ) {
        val now = System.currentTimeMillis()
        val filled = payload.typed()
            .ifEmpty { List(SheetGrid.DEFAULT_ROWS) { emptyList() } }
        val rowIds = landedRowIds(sheetId, payload.rowIds, filled.size)
        db.sheetRowDao().insertAll(filled.mapIndexed { index, cells ->
            SheetRowEntity(
                stableId = rowIds[index],
                sheetId = sheetId,
                position = index,
                cellsJson = SheetCodec.encodeCells(
                    if (cells.size >= columns.size) cells.take(columns.size)
                    else cells + List(columns.size - cells.size) {
                        com.blife_os.bisto.core.TypedCell()
                    }
                ),
                createdAt = payload.rowCreatedAt.getOrElse(index) { 0L }
                    .takeIf { it > 0 } ?: now,
                updatedAt = payload.rowUpdatedAt.getOrElse(index) { 0L }
                    .takeIf { it > 0 } ?: now
            )
        })
        if (payload.views.isNotEmpty()) {
            db.sheetViewDao().insertAll(payload.views.mapIndexed { index, view ->
                com.blife_os.bisto.data.entity.SheetViewEntity(
                    sheetId = sheetId,
                    name = view.name,
                    kind = view.unknownKind.ifBlank { view.kind.name },
                    configJson = com.blife_os.bisto.core.SheetViews
                        .encodeConfig(view.config),
                    position = index
                )
            })
        }
    }

    /** An imported sheet lands whole — restrict, note, theme, tint, cover, group, rows, views. */
    private suspend fun makeSheet(title: String, payload: com.blife_os.bisto.core.SheetPayload) {
        val theme = if (payload.theme.blank) prefs.sheetTheme.value else payload.theme
        val columns = SheetCodec.ensureIds(payload.columns)
        db.withTransaction {
            val id = db.sheetDao().insert(
                SheetEntity(
                    title = title,
                    type = payload.type,
                    coverUri = payload.coverUri.ifBlank { null },
                    columnsJson = SheetCodec.encodeColumns(columns),
                    bandsJson = SheetCodec.encodeBands(payload.bands),
                    restrictScores = payload.restrictScores,
                    tint = payload.tint,
                    groupId = ensureGroupPath(payload.groupPath),
                    themeJson = com.blife_os.bisto.core.SheetThemes.encode(theme),
                    note = payload.note.ifBlank { payload.description },
                    specialRowsJson = com.blife_os.bisto.core.SpecialRows
                        .encode(payload.specialRows),
                    rulesJson = com.blife_os.bisto.core.ConditionalRules
                        .encode(payload.rules),
                    position = db.sheetDao().listAll().size,
                    sourceModelId = payload.sourceModelStableId
                        .takeIf { it.isNotBlank() }
                        ?.let { db.sheetModelDao().byStableId(it)?.id },
                    // Unknown stable id is preserved; a known one means this
                    // is a second copy, which mints a fresh identity.
                    stableId = payload.stableId.takeIf {
                        it.isNotBlank() && db.sheetDao().byStableId(it) == null
                    } ?: com.blife_os.bisto.core.StableIds.newId()
                )
            )
            insertRowsAndViews(id, payload, columns)
        }
    }

    private suspend fun mergeIntoSheet(
        target: SheetEntity,
        payload: com.blife_os.bisto.core.SheetPayload,
        plan: com.blife_os.bisto.core.SheetImport.MergeOutcome.Ok
    ) {
        val columns = SheetCodec.decodeColumns(target.columnsJson)
        db.withTransaction {
            val oldRows = db.sheetRowDao().forSheet(target.id)
            val rowIds = landedRowIds(target.id, plan.rowIds, plan.rows.size)
            oldRows.filter { it.stableId !in rowIds }.forEach { row ->
                db.relationDao().deleteForEntity("sheet_row", row.stableId)
            }
            db.sheetRowDao().deleteForSheet(target.id)
            val now = System.currentTimeMillis()
            db.sheetRowDao().insertAll(plan.rows.mapIndexed { index, cells ->
                SheetRowEntity(
                    stableId = rowIds[index],
                    sheetId = target.id,
                    position = index,
                    cellsJson = SheetCodec.encodeCells(cells),
                    createdAt = plan.rowCreatedAt.getOrElse(index) { 0L }
                        .takeIf { it > 0 } ?: now,
                    updatedAt = plan.rowUpdatedAt.getOrElse(index) { 0L }
                        .takeIf { it > 0 } ?: now
                )
            })
            // Views merge by name+kind; the sheet's own configuration stays its own.
            val existingViews = db.sheetViewDao().forSheet(target.id)
            payload.views.forEach { view ->
                val kind = view.unknownKind.ifBlank { view.kind.name }
                val match = existingViews.firstOrNull {
                    it.name == view.name && it.kind == kind
                }
                if (match != null) {
                    db.sheetViewDao().update(
                        match.copy(
                            configJson = com.blife_os.bisto.core.SheetViews
                                .encodeConfig(view.config),
                            updatedAt = now
                        )
                    )
                } else {
                    db.sheetViewDao().insert(
                        com.blife_os.bisto.data.entity.SheetViewEntity(
                            sheetId = target.id,
                            name = view.name,
                            kind = kind,
                            configJson = com.blife_os.bisto.core.SheetViews
                                .encodeConfig(view.config),
                            position = existingViews.size
                        )
                    )
                }
            }
            db.sheetDao().update(target.copy(updatedAt = now))
        }
    }

    /** Explicit replace: same sheet row (id/group/position/createdAt), new everything else. */
    private suspend fun replaceSheet(
        target: SheetEntity,
        payload: com.blife_os.bisto.core.SheetPayload
    ) {
        val theme = if (payload.theme.blank) prefs.sheetTheme.value else payload.theme
        val columns = SheetCodec.ensureIds(payload.columns)
        db.withTransaction {
            db.sheetDao().update(
                target.copy(
                    type = payload.type,
                    coverUri = payload.coverUri.ifBlank { null },
                    columnsJson = SheetCodec.encodeColumns(columns),
                    bandsJson = SheetCodec.encodeBands(payload.bands),
                    restrictScores = payload.restrictScores,
                    tint = payload.tint,
                    themeJson = com.blife_os.bisto.core.SheetThemes.encode(theme),
                    note = payload.note.ifBlank { payload.description },
                    specialRowsJson = com.blife_os.bisto.core.SpecialRows
                        .encode(payload.specialRows),
                    rulesJson = com.blife_os.bisto.core.ConditionalRules
                        .encode(payload.rules),
                    updatedAt = System.currentTimeMillis()
                )
            )
            val keptIds = payload.rowIds.toSet()
            db.sheetRowDao().forSheet(target.id)
                .filter { it.stableId !in keptIds }
                .forEach { row ->
                    db.relationDao().deleteForEntity("sheet_row", row.stableId)
                }
            db.sheetRowDao().deleteForSheet(target.id)
            db.sheetViewDao().deleteForSheet(target.id)
            insertRowsAndViews(target.id, payload, columns)
        }
    }

    /** Writes a model from the editor, validated the same way as every other save path. */
    fun saveModel(model: SheetModel, onResult: (SheetModels.SaveResult) -> Unit = {}) {
        viewModelScope.launch {
            onResult(
                runCatching { modelActions.saveModel(model) }
                    .getOrElse {
                        SheetModels.SaveResult.Refused(SheetModels.Refusal.DUPLICATE)
                    }
            )
        }
    }

    /** A copy under a fresh name; the way a built-in becomes an editable saved model. */
    fun duplicateModel(model: SheetModel, onResult: (SheetModels.SaveResult) -> Unit = {}) {
        viewModelScope.launch {
            onResult(
                runCatching { modelActions.duplicate(model) }
                    .getOrElse {
                        SheetModels.SaveResult.Refused(SheetModels.Refusal.DUPLICATE)
                    }
            )
        }
    }

    fun deleteModel(model: SheetModel) {
        if (model.builtIn || model.id == 0L) return
        viewModelScope.launch {
            db.withTransaction {
                db.sheetModelDao().byId(model.id)?.let { row ->
                    db.sheetModelDao().delete(row)
                    db.relationDao().deleteForEntity("sheet_model", row.stableId)
                }
            }
        }
    }

    /**
     * A new sheet from a global model: the whole configuration is copied into the
     * sheet's own row, so later model edits cannot reach it. The source id is kept
     * only to name where it came from for the explicit update action.
     */
    fun createFromModel(title: String, model: SheetModel, groupId: Long = SheetGroups.NO_GROUP) {
        val name = title.trim().ifBlank { return }
        if (model.columns.isEmpty()) return
        val theme = if (model.theme.blank) prefs.sheetTheme.value else model.theme
        viewModelScope.launch {
            runCatching {
            db.withTransaction {
                val id = db.sheetDao().insert(
                    SheetEntity(
                        title = name,
                        type = model.type,
                        columnsJson = SheetCodec.encodeColumns(SheetCodec.ensureIds(model.columns)),
                        bandsJson = SheetCodec.encodeBands(model.bands),
                        restrictScores = model.restrictScores,
                        groupId = groupId,
                        themeJson = com.blife_os.bisto.core.SheetThemes.encode(theme),
                        note = model.description,
                        position = db.sheetDao().listAll().size,
                        specialRowsJson = com.blife_os.bisto.core.SpecialRows.encode(model.specialRows),
                        rulesJson = com.blife_os.bisto.core.ConditionalRules.encode(model.rules),
                        sourceModelId = model.id.takeIf { it != 0L }
                    )
                )
                db.sheetRowDao().insertAll(List(SheetGrid.DEFAULT_ROWS) { index ->
                    SheetRowEntity(
                        sheetId = id,
                        position = index,
                        cellsJson = SheetCodec.encodeCells(List(model.columns.size) { com.blife_os.bisto.core.TypedCell() })
                    )
                })
            }
            }
        }
    }

    fun create(
        title: String,
        type: SheetType,
        columns: List<SheetColumn>,
        bandsJson: String,
        groupId: Long = SheetGroups.NO_GROUP
    ) {
        val name = title.trim().ifBlank { return }
        viewModelScope.launch {
            db.withTransaction {
                val id = db.sheetDao().insert(
                    SheetEntity(
                        title = name,
                        type = type,
                        columnsJson = SheetCodec.encodeColumns(SheetCodec.ensureIds(columns)),
                        bandsJson = bandsJson,
                        groupId = groupId,
                        themeJson = com.blife_os.bisto.core.SheetThemes.encode(prefs.sheetTheme.value),
                        position = db.sheetDao().listAll().size
                    )
                )
                db.sheetRowDao().insertAll(List(SheetGrid.DEFAULT_ROWS) { index ->
                    SheetRowEntity(
                        sheetId = id,
                        position = index,
                        cellsJson = SheetCodec.encodeCells(List(columns.size) { com.blife_os.bisto.core.TypedCell() })
                    )
                })
            }
        }
    }

    /** The named sheet themes, and the one a new table is built with. */
    val sheetThemes: StateFlow<List<com.blife_os.bisto.core.SheetTheme>> = prefs.sheetThemes
    val sheetTheme: StateFlow<com.blife_os.bisto.core.SheetTheme> = prefs.sheetTheme

    fun setDefaultTheme(theme: com.blife_os.bisto.core.SheetTheme) = prefs.setSheetTheme(theme)
    fun saveThemeAs(theme: com.blife_os.bisto.core.SheetTheme) = prefs.saveSheetTheme(theme)
    fun deleteTheme(name: String) = prefs.deleteSheetTheme(name)

    val groups: StateFlow<List<SheetGroupEntity>> = db.sheetGroupDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every group as the tree needs it. */
    private suspend fun groupRefs(): List<com.blife_os.bisto.core.GroupRef> =
        db.sheetGroupDao().listAll().map {
            com.blife_os.bisto.core.GroupRef(it.id, it.name, it.parentId)
        }

    /**
     * Makes a group, or says why it cannot: a blank name or one already used by a group that would
     * sit beside it. Two subjects may each have a "Term 1"; one level may not have two.
     */
    suspend fun createGroup(name: String, parentId: Long = SheetGroups.NO_GROUP): SheetGroups.NameResult {
        val siblings = db.sheetGroupDao().listAll()
            .filter { it.parentId == parentId }
            .map { it.id to it.name }
        when (SheetGroups.nameProblemAmong(name, siblings)) {
            GroupNameProblem.EMPTY -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.EMPTY)
            GroupNameProblem.TOO_LONG -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.TOO_LONG)
            GroupNameProblem.DUPLICATE -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.DUPLICATE)
            null -> Unit
        }
        val position = db.sheetGroupDao().listAll().size
        db.sheetGroupDao().insert(
            SheetGroupEntity(name = name.trim(), parentId = parentId, position = position)
        )
        return SheetGroups.NameResult.Made(name.trim())
    }

    suspend fun renameGroup(group: SheetGroupEntity, name: String): SheetGroups.NameResult {
        val siblings = db.sheetGroupDao().listAll()
            .filter { it.parentId == group.parentId }
            .map { it.id to it.name }
        when (SheetGroups.nameProblemAmong(name, siblings, selfId = group.id)) {
            GroupNameProblem.EMPTY -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.EMPTY)
            GroupNameProblem.TOO_LONG -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.TOO_LONG)
            GroupNameProblem.DUPLICATE -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.DUPLICATE)
            null -> Unit
        }
        db.sheetGroupDao().update(group.copy(name = name.trim()))
        return SheetGroups.NameResult.Made(name.trim())
    }

    /**
     * Removing a group never removes anything inside it. Its sheets move up to its own parent, and
     * so do the groups nested inside it, so no branch of the tree is lost by deleting a folder.
     */
    fun deleteGroup(group: SheetGroupEntity) {
        viewModelScope.launch {
            db.withTransaction {
                db.sheetGroupDao().moveSheets(from = group.id, to = group.parentId)
                db.sheetGroupDao().moveChildren(from = group.id, to = group.parentId)
                db.sheetGroupDao().delete(group)
            }
        }
    }

    /** Puts a group inside another, refusing to put it inside itself or its own children. */
    fun moveGroup(group: SheetGroupEntity, parentId: Long, onRefused: () -> Unit = {}) {
        viewModelScope.launch {
            val tree = groupRefs()
            if (!SheetGroups.canMove(tree, group.id, parentId)) {
                onRefused()
                return@launch
            }
            db.sheetGroupDao().update(group.copy(parentId = parentId))
        }
    }

    /** Puts every sheet he picked into one group, or out of all groups when [groupId] is 0. */
    fun moveManyToGroup(ids: List<Long>, groupId: Long) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            db.withTransaction {
                ids.forEach { id ->
                    val sheet = db.sheetDao().byId(id) ?: return@forEach
                    db.sheetDao().update(
                        sheet.copy(groupId = groupId, updatedAt = System.currentTimeMillis())
                    )
                }
            }
        }
    }

    /**
     * Copies a sheet: its columns, its tint, its rules and every row, under a name that says it is
     * a copy and sitting in the same group. The copy is its own sheet from the first moment, so
     * editing one never touches the other.
     */
    fun duplicate(sheet: SheetEntity) {
        viewModelScope.launch { duplicateNow(sheet) }
    }

    private suspend fun duplicateNow(sheet: SheetEntity) {
        db.withTransaction {
            val copy = sheet.copy(
                id = 0L,
                stableId = com.blife_os.bisto.core.StableIds.newId(),
                title = copyName(sheet.title),
                position = db.sheetDao().listAll().size,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val id = db.sheetDao().insert(copy)
            db.sheetRowDao().insertAll(db.sheetRowDao().forSheet(sheet.id).map { row ->
                SheetRowEntity(
                    sheetId = id, position = row.position, cellsJson = row.cellsJson,
                    createdAt = row.createdAt, updatedAt = row.updatedAt
                )
            })
            db.sheetViewDao().insertAll(db.sheetViewDao().forSheet(sheet.id).map { view ->
                view.copy(id = 0L, sheetId = id)
            })
        }
    }

    fun duplicateMany(ids: List<Long>) {
        viewModelScope.launch {
            ids.forEach { id -> db.sheetDao().byId(id)?.let { duplicateNow(it) } }
        }
    }

    fun deleteMany(ids: List<Long>) {
        viewModelScope.launch {
            val images = ids.flatMap { id ->
                db.sheetRowDao().forSheet(id).flatMap { row ->
                    SheetCodec.decodeCells(row.cellsJson)
                        .filter {
                        it.type == com.blife_os.bisto.core.CellType.IMAGE ||
                            it.type == com.blife_os.bisto.core.CellType.FILE
                    }
                        .map { it.value }
                }
            }
            db.withTransaction {
                ids.forEach { id ->
                    db.sheetDao().byId(id)?.let { sheet ->
                        db.sheetRowDao().forSheet(sheet.id).forEach { row ->
                            db.relationDao().deleteForEntity("sheet_row", row.stableId)
                        }
                        db.sheetViewDao().deleteForSheet(sheet.id)
                        db.sheetRowDao().deleteForSheet(sheet.id)
                        db.sheetDao().delete(sheet)
                        db.relationDao().deleteForEntity("sheet", sheet.stableId)
                        historyRepo.deleteForDocument(
                            com.blife_os.bisto.core.SheetHistory.OWNER_KIND,
                            sheet.stableId
                        )
                    }
                }
            }
            deleteUnreferencedImages(images)
        }
    }

    /** "Physics" becomes "Physics copy", then "Physics copy 2" if that is taken too. */
    private suspend fun copyName(title: String): String {
        val existing = db.sheetDao().listAll().map { it.title }
        val base = title + " copy"
        if (base !in existing) return base
        var index = 2
        while ("$base $index" in existing) index++
        return "$base $index"
    }

    /**
     * Applies the same settings to every sheet he picked. Only the settings he actually chose are
     * touched, so a bulk change cannot quietly rewrite something he did not ask about.
     */
    fun applyToMany(
        ids: List<Long>,
        tint: String? = null,
        groupId: Long? = null,
        restrict: Boolean? = null
    ) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            db.withTransaction {
                ids.forEach { id ->
                    val sheet = db.sheetDao().byId(id) ?: return@forEach
                    db.sheetDao().update(
                        sheet.copy(
                            tint = tint ?: sheet.tint,
                            groupId = groupId ?: sheet.groupId,
                            restrictScores = restrict ?: sheet.restrictScores,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }


    fun delete(sheet: SheetEntity) {
        viewModelScope.launch {
            val images = db.sheetRowDao().forSheet(sheet.id).flatMap { row ->
                SheetCodec.decodeCells(row.cellsJson)
                    .filter {
                        it.type == com.blife_os.bisto.core.CellType.IMAGE ||
                            it.type == com.blife_os.bisto.core.CellType.FILE
                    }
                    .map { it.value }
            }
            db.withTransaction {
                db.sheetRowDao().forSheet(sheet.id).forEach { row ->
                    db.relationDao().deleteForEntity("sheet_row", row.stableId)
                }
                db.sheetViewDao().deleteForSheet(sheet.id)
                db.sheetRowDao().deleteForSheet(sheet.id)
                db.sheetDao().delete(sheet)
                db.relationDao().deleteForEntity("sheet", sheet.stableId)
                historyRepo.deleteForDocument(
                    com.blife_os.bisto.core.SheetHistory.OWNER_KIND,
                    sheet.stableId
                )
            }
            deleteUnreferencedImages(images)
        }
    }

    /** Image-cell files go only when no remaining row anywhere references them. */
    private suspend fun deleteUnreferencedImages(paths: List<String>) {
        val wanted = paths.filter {
            (it.startsWith("images/") || it.startsWith("attachments/")) &&
                !it.contains("..")
        }.toSet()
        if (wanted.isEmpty()) return
        val stillUsed = db.sheetRowDao().listAll().flatMap { row ->
            SheetCodec.decodeCells(row.cellsJson).map { it.value }
        }.toSet()
        val app = getApplication<Application>()
        // REPLACE keeps the sheet's history, and settings/live covers may
        // reference a candidate too (see FileDeletionGuard); a failed
        // import's cleanup goes through the same check.
        fileGuard.unreferenced(wanted - stillUsed).forEach { path ->
            runCatching { java.io.File(app.filesDir, path).delete() }
        }
    }
}
