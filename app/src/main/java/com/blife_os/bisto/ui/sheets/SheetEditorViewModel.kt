package com.blife_os.bisto.ui.sheets

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.ColorBand
import com.blife_os.bisto.core.ColumnKind
import com.blife_os.bisto.core.ModelNameProblem
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetModel
import com.blife_os.bisto.core.SheetModels
import com.blife_os.bisto.data.entity.SheetGroupEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.blife_os.bisto.data.entity.SheetModelEntity
import com.blife_os.bisto.core.ColumnRule
import com.blife_os.bisto.core.ColumnRules
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetGrid
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.data.entity.SheetViewEntity
import com.blife_os.bisto.core.CellType
import com.blife_os.bisto.core.ConditionalRule
import com.blife_os.bisto.core.ConditionalRules
import com.blife_os.bisto.core.Formula
import com.blife_os.bisto.core.SheetTypes
import com.blife_os.bisto.core.SheetViewConfig
import com.blife_os.bisto.core.SheetViewDef
import com.blife_os.bisto.core.SheetViews
import com.blife_os.bisto.core.TypedCell
import com.blife_os.bisto.core.ViewKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.room.withTransaction

class SheetEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database
    private val prefs = (application as BlifeApplication).preferences
    private val historyRepo =
        com.blife_os.bisto.data.history.HistoryRepository(
            db, application.filesDir
        )
    private val fileGuard =
        com.blife_os.bisto.data.repository.FileDeletionGuard(db) {
            prefs.protectedFilePaths()
        }

    /** Saved versions of the open sheet, newest first. */
    private val _versions = MutableStateFlow<
        List<com.blife_os.bisto.data.entity.HistoryVersionEntity>
    >(emptyList())
    val versions: StateFlow<
        List<com.blife_os.bisto.data.entity.HistoryVersionEntity>
    > = _versions.asStateFlow()

    fun refreshVersions() {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            _versions.value = runCatching {
                historyRepo.versions(
                    com.blife_os.bisto.core.SheetHistory.OWNER_KIND,
                    sheet.stableId
                )
            }.getOrDefault(emptyList())
        }
    }

    /** Manual Save version; always allowed, deduped when unchanged. */
    fun saveVersion(
        label: String,
        onResult: (com.blife_os.bisto.data.history.HistoryRepository
            .CaptureResult) -> Unit
    ) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            val result = runCatching {
                historyRepo.captureSheet(
                    sheet.id, prefs.historySettings.value,
                    com.blife_os.bisto.core.HistoryCore.Trigger.MANUAL,
                    label.trim()
                )
            }.getOrDefault(
                com.blife_os.bisto.data.history.HistoryRepository
                    .CaptureResult.DocumentMissing
            )
            if (result is com.blife_os.bisto.data.history
                    .HistoryRepository.CaptureResult.Saved
            ) {
                runCatching {
                    historyRepo.cleanup(prefs.historySettings.value)
                }
            }
            refreshVersions()
            onResult(result)
        }
    }

    /** Automatic version when leaving the sheet, per history policy. */
    fun captureHistoryOnClose() {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            val result = runCatching {
                historyRepo.captureSheet(
                    sheet.id, prefs.historySettings.value,
                    com.blife_os.bisto.core.HistoryCore.Trigger.CLOSE
                )
            }.getOrNull()
            if (result is com.blife_os.bisto.data.history
                    .HistoryRepository.CaptureResult.Saved
            ) {
                runCatching {
                    historyRepo.cleanup(prefs.historySettings.value)
                }
            }
        }
    }

    fun setVersionPinned(versionId: Long, pinned: Boolean) {
        viewModelScope.launch {
            runCatching { historyRepo.setPinned(versionId, pinned) }
            refreshVersions()
        }
    }

    fun deleteVersion(versionId: Long) {
        viewModelScope.launch {
            runCatching { historyRepo.deleteVersion(versionId) }
            refreshVersions()
        }
    }

    fun compareVersion(
        versionId: Long,
        onResult: (com.blife_os.bisto.core.SheetHistory.SheetCompare?) -> Unit
    ) {
        viewModelScope.launch {
            onResult(
                runCatching { historyRepo.compareSheetWithCurrent(versionId) }
                    .getOrNull()
            )
        }
    }

    /** Restore a version, then reload the sheet exactly as restored. */
    fun restoreVersion(
        versionId: Long,
        onResult: (com.blife_os.bisto.data.history.HistoryRepository
            .RestoreResult?) -> Unit
    ) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            val result = runCatching {
                historyRepo.restoreSheet(
                    versionId, prefs.historySettings.value
                )
            }.getOrNull()
            if (result != null) {
                val restored = runCatching { db.sheetDao().byId(sheet.id) }
                    .getOrNull()
                if (restored != null) {
                    _sheet.value = restored
                    _rows.value = runCatching {
                        db.sheetRowDao().forSheet(sheet.id)
                    }.getOrDefault(emptyList())
                    _views.value = runCatching {
                        db.sheetViewDao().forSheet(sheet.id)
                    }.getOrDefault(emptyList())
                    past.clear(); future.clear()
                    _canUndo.value = false; _canRedo.value = false
                }
            }
            refreshVersions()
            onResult(result)
        }
    }

    private val _sheet = MutableStateFlow<SheetEntity?>(null)
    val sheet: StateFlow<SheetEntity?> = _sheet.asStateFlow()

    /** The groups he can move this sheet into. */
    val groups: StateFlow<List<SheetGroupEntity>> = db.sheetGroupDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The last changes to cells and rows, so a slip can be taken back. */
    private val past = ArrayDeque<List<SheetRowEntity>>()
    // Relations of rows deleted in this session, so undoing the delete
    // restores the links too instead of silently losing them (Phase 9).
    private val deletedRowRelations =
        mutableMapOf<String, List<com.blife_os.bisto.data.entity.RelationEntity>>()
    private val future = ArrayDeque<List<SheetRowEntity>>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _rows = MutableStateFlow<List<SheetRowEntity>>(emptyList())
    val rows: StateFlow<List<SheetRowEntity>> = _rows.asStateFlow()

    private val _views = MutableStateFlow<List<SheetViewEntity>>(emptyList())
    val views: StateFlow<List<SheetViewEntity>> = _views.asStateFlow()

    /** People for person-reference cells; the cell stores stable id + label. */
    val people: StateFlow<List<com.blife_os.bisto.data.entity.PersonEntity>> =
        db.personDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Live-reference targets by "kind:stableId" (plus legacy "person:<longId>"
     * for pre-Phase-7 cells): current label to current image. Room Flow
     * invalidation per table means renaming a person re-renders live cells
     * pointing at them; snapshot cells never read this map.
     */
    val referenceTargets: StateFlow<Map<String, Pair<String, String>>> =
        kotlinx.coroutines.flow.combine(
            db.personDao().observeAll(),
            db.noteDao().observeAll(),
            db.ideaDao().observeAll(),
            db.projectDao().observeAll(),
            db.sheetDao().observeAll()
        ) { people, notes, ideas, projects, sheets ->
            buildMap {
                people.forEach {
                    put("person:" + it.stableId, it.name to it.photoUri.orEmpty())
                    put("person:" + it.id, it.name to it.photoUri.orEmpty())
                }
                notes.forEach { put("note:" + it.stableId, it.title to it.coverUri.orEmpty()) }
                ideas.forEach { put("idea:" + it.stableId, it.title to it.coverUri.orEmpty()) }
                projects.forEach {
                    put("project:" + it.stableId, it.name to it.coverUri.orEmpty())
                }
                sheets.forEach { put("sheet:" + it.stableId, it.title to it.coverUri.orEmpty()) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private var loadedId: Long = 0L

    fun load(sheetId: Long) {
        if (loadedId == sheetId) return
        loadedId = sheetId
        viewModelScope.launch {
            val loaded = runCatching { db.sheetDao().byId(sheetId) }
                .getOrNull() ?: return@launch
            try {
                loadSheet(sheetId, loaded)
            } catch (failure: Throwable) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                // Opening must never crash on legacy/malformed data: fall
                // back to the sheet exactly as stored (the grid decoders
                // are tolerant) and whatever rows can be read.
                if (_sheet.value?.id != sheetId) _sheet.value = loaded
                _views.value = runCatching { db.sheetViewDao().forSheet(sheetId) }
                    .getOrDefault(emptyList())
                _rows.value = runCatching { db.sheetRowDao().forSheet(sheetId) }
                    .getOrDefault(emptyList())
            }
        }
    }

    private suspend fun loadSheet(sheetId: Long, loaded: SheetEntity) {
        var columns = SheetCodec.ensureIds(SheetCodec.decodeColumns(loaded.columnsJson))

        // A sheet made before the grid existed has no percentage column and may have no rows.
        // Both are filled in on open, without touching a single cell he typed.
        if (loaded.type == com.blife_os.bisto.core.SheetType.EXAMES &&
            columns.none { it.kind == ColumnKind.PERCENT }
        ) {
            columns = SheetCodec.ensureIds(
                columns + SheetColumn(
                    getApplication<Application>()
                        .getString(com.blife_os.bisto.R.string.sheet_percent),
                    ColumnKind.PERCENT
                )
            )
        }
        // Codec v2 migration, once, in a transaction: stable column ids,
        // formula/special references stored by id, bands+word rules become
        // preset conditional rules. Cells are not rewritten here; plain
        // strings remain valid text cells until edited.
        val migratedSpecials = com.blife_os.bisto.core.SpecialRows
            .decode(loaded.specialRowsJson).map { special ->
                special.copy(
                    columnIds = special.columnIds.ifEmpty {
                        special.columns.mapNotNull { columns.getOrNull(it)?.id }
                    },
                    expression = Formula.toStored(special.expression, columns),
                    formula = Formula.toStored(special.formula, columns)
                )
            }
        val migratedColumns = columns.map { column ->
            column.copy(formulaExpr = Formula.toStored(column.formulaExpr, columns))
        }
        val migratedRules = if (loaded.rulesJson.isBlank()) {
            ConditionalRules.encode(
                ConditionalRules.fromBands(
                    SheetCodec.decodeBands(loaded.bandsJson),
                    columns.firstOrNull { it.kind == ColumnKind.PERCENT }?.id.orEmpty()
                ) + ConditionalRules.fromWordRules(migratedColumns)
            )
        } else {
            loaded.rulesJson
        }
        val migrated = loaded.copy(
            columnsJson = SheetCodec.encodeColumns(migratedColumns),
            specialRowsJson = com.blife_os.bisto.core.SpecialRows.encode(migratedSpecials),
            rulesJson = migratedRules
        )
        if (migrated != loaded) {
            db.withTransaction { db.sheetDao().update(migrated) }
        }
        _sheet.value = migrated
        columns = migratedColumns

        _views.value = db.sheetViewDao().forSheet(sheetId)
        val existing = db.sheetRowDao().forSheet(sheetId)
        if (existing.isEmpty()) {
            db.withTransaction {
                db.sheetRowDao().insertAll(List(SheetGrid.DEFAULT_ROWS) { index ->
                    SheetRowEntity(
                        sheetId = sheetId,
                        position = index,
                        cellsJson = SheetCodec.encodeCells(List(columns.size) { TypedCell() })
                    )
                })
            }
            _rows.value = db.sheetRowDao().forSheet(sheetId)
        } else {
            _rows.value = existing
        }
    }

    private fun fitCells(cells: List<TypedCell>, width: Int): List<TypedCell> =
        if (cells.size >= width) cells.take(width)
        else cells + List(width - cells.size) { TypedCell() }

    fun columns(): List<SheetColumn> = SheetCodec.decodeColumns(_sheet.value?.columnsJson)

    fun rules(): List<ConditionalRule> =
        ConditionalRules.decode(_sheet.value?.rulesJson)

    fun setRules(rules: List<ConditionalRule>) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(rulesJson = ConditionalRules.encode(rules)))
    }

    fun saveView(view: SheetViewDef, onSaved: (Long) -> Unit = {}) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = SheetViewEntity(
                id = view.id.toLongOrNull() ?: 0L,
                sheetId = sheet.id,
                name = view.name.ifBlank { view.kind.name.lowercase() },
                kind = view.unknownKind.ifBlank { view.kind.name },
                configJson = SheetViews.encodeConfig(view.config),
                position = _views.value.size,
                createdAt = now,
                updatedAt = now
            )
            val savedId = if (entity.id == 0L) {
                db.sheetViewDao().insert(entity)
            } else {
                db.sheetViewDao().update(entity)
                entity.id
            }
            _views.value = db.sheetViewDao().forSheet(sheet.id)
            onSaved(savedId)
        }
    }

    fun deleteView(viewId: Long) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            _views.value.firstOrNull { it.id == viewId }?.let { db.sheetViewDao().delete(it) }
            _views.value = db.sheetViewDao().forSheet(sheet.id)
        }
    }

    /** Board move: the group-by cell changes, transactionally, nothing else. */
    fun setCellByColumnId(rowId: Long, columnId: String, value: String): Boolean {
        val index = columns().indexOfFirst { it.id == columnId }
        if (index < 0) return false
        return setCell(rowId, index, value)
    }

    private var builtInModels: List<SheetModel> = emptyList()
    private val modelActions = SheetModelActions(db) { builtInModels }

    /** The app's own shapes, so save-as validation can refuse their names too. */
    fun noteBuiltIns(models: List<SheetModel>) { builtInModels = models }

    /** Saved global models, for the explicit update-from-source action. */
    val savedModels: StateFlow<List<SheetModel>> = db.sheetModelDao().observeAll()
        .let { flow ->
            kotlinx.coroutines.flow.MutableStateFlow<List<SheetModel>>(emptyList()).also { state ->
                viewModelScope.launch {
                    flow.collect { rows ->
                        state.value = rows.mapNotNull {
                            runCatching { it.toSheetModel() }.getOrNull()
                        }
                    }
                }
            }
        }

    /** The Sheets default theme, the fallback for a sheet with no theme of its own. */
    val defaultTheme: StateFlow<com.blife_os.bisto.core.SheetTheme> = prefs.sheetTheme

    /**
     * Keeps this sheet's whole local configuration as a global model. A taken saved
     * name answers NeedsOverwrite and writes nothing until confirmed with its id.
     */
    fun saveAsModel(
        name: String,
        overwriteId: Long? = null,
        onResult: (SheetModels.SaveResult) -> Unit
    ) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch { onResult(modelActions.saveAsModel(name, sheet, overwriteId)) }
    }

    /** What updating this sheet from [model] would change; empty means already matching. */
    fun updatePreview(model: SheetModel): List<com.blife_os.bisto.core.SheetConfigChange> {
        val sheet = _sheet.value ?: return emptyList()
        return com.blife_os.bisto.core.SheetModelOps.diff(sheet.localConfig(), model)
    }

    /**
     * The explicit update: the sheet takes the model's configuration, rows are refit
     * to the new width by position, and title/note/cover/group stay the sheet's own.
     * This is the only path by which a global model ever changes an existing sheet.
     */
    fun applyUpdateFromModel(model: SheetModel) {
        val sheet = _sheet.value ?: return
        val applied = com.blife_os.bisto.core.SheetModelOps.applied(sheet.localConfig(), model)
        val updated = sheet.copy(
            type = applied.type,
            columnsJson = SheetCodec.encodeColumns(applied.columns),
            bandsJson = SheetCodec.encodeBands(applied.bands),
            restrictScores = applied.restrictScores,
            themeJson = com.blife_os.bisto.core.SheetThemes.encode(applied.theme),
            specialRowsJson = com.blife_os.bisto.core.SpecialRows.encode(applied.specialRows),
            rulesJson = ConditionalRules.encode(applied.rules),
            sourceModelId = model.id.takeIf { it != 0L },
            updatedAt = System.currentTimeMillis()
        )
        val refit = _rows.value.map { row ->
            row.copy(
                cellsJson = SheetCodec.encodeCells(
                    fitCells(SheetCodec.decodeCells(row.cellsJson), applied.columns.size)
                )
            )
        }
        _sheet.value = updated
        _rows.value = refit
        viewModelScope.launch {
            db.withTransaction {
                db.sheetDao().update(updated)
                db.sheetRowDao().updateAll(refit)
            }
        }
    }

    /** The sheet's own special rows, edited in its settings and rendered under the grid. */
    fun setSpecialRows(rows: List<com.blife_os.bisto.core.SpecialRow>) {
        val sheet = _sheet.value ?: return
        val columns = columns()
        val stored = rows.map { row ->
            row.copy(
                columnIds = row.columns.mapNotNull { columns.getOrNull(it)?.id },
                expression = Formula.toStored(row.expression, columns),
                formula = Formula.toStored(row.formula, columns)
            )
        }
        save(
            sheet.copy(
                specialRowsJson = com.blife_os.bisto.core.SpecialRows.encode(stored)
            )
        )
    }

    private fun save(sheet: SheetEntity) {
        val stamped = sheet.copy(updatedAt = System.currentTimeMillis())
        _sheet.value = stamped
        viewModelScope.launch { db.sheetDao().update(stamped) }
    }

    fun setTitle(title: String) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(title = title))
    }

    fun setNote(note: String) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(note = note))
    }

    fun setCover(uri: String?) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(coverUri = uri))
    }

    /** Which group this sheet sits in; 0 means no group. Moving it never touches its data. */
    fun setGroup(groupId: Long) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(groupId = groupId))
        _sheet.value = sheet.copy(groupId = groupId)
    }

    /** What the table is printed on: auto, black, silver, gold, or his own colour. */
    /** The named themes he can put on this sheet, and the default a new sheet starts with. */
    val savedThemes: kotlinx.coroutines.flow.StateFlow<List<com.blife_os.bisto.core.SheetTheme>> =
        prefs.sheetThemes

    fun saveThemeAs(theme: com.blife_os.bisto.core.SheetTheme) = prefs.saveSheetTheme(theme)

    fun deleteTheme(name: String) = prefs.deleteSheetTheme(name)

    /** The sheet's own four colours. An empty theme puts it back on the Sheets default. */
    fun setTheme(theme: com.blife_os.bisto.core.SheetTheme) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(themeJson = com.blife_os.bisto.core.SheetThemes.encode(theme)))
    }

    fun setTint(tint: String) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(tint = tint))
        _sheet.value = sheet.copy(tint = tint)
    }

    fun setBands(bands: List<ColorBand>) {
        val sheet = _sheet.value ?: return
        val percentId = columns().firstOrNull { it.kind == ColumnKind.PERCENT }?.id.orEmpty()
        val kept = rules().filter { it.preset != "band" }
        save(
            sheet.copy(
                bandsJson = SheetCodec.encodeBands(bands),
                rulesJson = ConditionalRules.encode(
                    ConditionalRules.fromBands(bands, percentId) + kept
                )
            )
        )
    }

    /** Rewrites one column wholesale; existing cells convert where they validly can. */
    fun setColumn(index: Int, column: SheetColumn) {
        val sheet = _sheet.value ?: return
        val columns = SheetCodec.decodeColumns(sheet.columnsJson).toMutableList()
        if (index !in columns.indices) return
        val stored = column.copy(
            id = column.id.ifBlank { columns[index].id },
            formulaExpr = Formula.toStored(column.formulaExpr, columns)
        )
        columns[index] = stored
        val keptRules = rules().filter { it.preset != "word" }
        val updated = sheet.copy(
            columnsJson = SheetCodec.encodeColumns(columns),
            rulesJson = ConditionalRules.encode(
                keptRules + ConditionalRules.fromWordRules(columns)
            )
        )
        save(updated)
        _sheet.value = updated.copy(updatedAt = System.currentTimeMillis())
        val refit = _rows.value.map { row ->
            val cells = fitCells(SheetCodec.decodeCells(row.cellsJson), columns.size)
                .toMutableList()
            val old = cells[index]
            if (!old.unknown && !old.empty) {
                val parsed = SheetTypes.parse(stored, old.value, old.label)
                if (parsed is SheetTypes.Parsed.Ok) cells[index] = parsed.cell
                // Invalid under the new type: keep the original cell verbatim.
                // Nothing is silently discarded by a type change.
            }
            row.copy(cellsJson = SheetCodec.encodeCells(cells))
        }
        _rows.value = refit
        viewModelScope.launch { db.withTransaction { db.sheetRowDao().updateAll(refit) } }
    }


    /** A new column goes on the end and every row grows a cell for it. False at the cap. */
    fun addColumn(): Boolean {
        val sheet = _sheet.value ?: return false
        val columns = SheetCodec.decodeColumns(sheet.columnsJson)
        if (columns.size >= SheetModels.MAX_COLUMNS) return false
        val next = SheetCodec.ensureIds(columns + SheetColumn("${columns.size + 1}", ColumnKind.TEXT))
        save(sheet.copy(columnsJson = SheetCodec.encodeColumns(next)))
        val refit = _rows.value.map { row ->
            row.copy(
                cellsJson = SheetCodec.encodeCells(
                    fitCells(SheetCodec.decodeCells(row.cellsJson), next.size)
                )
            )
        }
        _rows.value = refit
        viewModelScope.launch { db.withTransaction { db.sheetRowDao().updateAll(refit) } }
        return true
    }

    /**
     * Deletes a column with its cells and every reference to it, in one transaction.
     * The last column cannot go; a sheet with no columns is not a sheet.
     */
    fun deleteColumn(index: Int): Boolean {
        val sheet = _sheet.value ?: return false
        val columns = SheetCodec.decodeColumns(sheet.columnsJson)
        if (index !in columns.indices || columns.size <= 1) return false
        val specials = com.blife_os.bisto.core.SpecialRows.decode(sheet.specialRowsJson)
        val (_, _, nextSpecials) = com.blife_os.bisto.core.SheetModelOps
            .deleteColumn(columns, emptyList(), specials, index) ?: return false
        val nextColumns = columns.filterIndexed { at, _ -> at != index }
            .map { column ->
                column.copy(
                    formula = column.formula.mapNotNull { ref ->
                        when {
                            ref == index -> null
                            ref > index -> ref - 1
                            else -> ref
                        }
                    }
                )
            }
        val deletedId = columns[index].id
        val nextRules = rules().filter {
            it.columnId != deletedId && it.otherColumnId != deletedId
        }
        val updated = sheet.copy(
            columnsJson = SheetCodec.encodeColumns(nextColumns),
            specialRowsJson = com.blife_os.bisto.core.SpecialRows.encode(nextSpecials),
            rulesJson = ConditionalRules.encode(nextRules),
            updatedAt = System.currentTimeMillis()
        )
        val refit = _rows.value.map { row ->
            val cells = fitCells(SheetCodec.decodeCells(row.cellsJson), columns.size)
                .filterIndexed { at, _ -> at != index }
            row.copy(cellsJson = SheetCodec.encodeCells(cells))
        }
        _sheet.value = updated
        _rows.value = refit
        viewModelScope.launch {
            db.withTransaction {
                db.sheetDao().update(updated)
                db.sheetRowDao().updateAll(refit)
            }
        }
        return true
    }

    /** A new row goes at the bottom, the way the add-row bar at the end implies. */
    fun addRow() {
        val sheet = _sheet.value ?: return
        remember()
        val width = SheetCodec.decodeColumns(sheet.columnsJson).size
        viewModelScope.launch {
            val row = SheetRowEntity(
                sheetId = sheet.id,
                position = _rows.value.size,
                cellsJson = SheetCodec.encodeCells(List(width) { TypedCell() })
            )
            val id = db.sheetRowDao().insert(row)
            _rows.value = _rows.value + row.copy(id = id)
        }
    }

    fun setRestrictScores(on: Boolean) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(restrictScores = on))
    }

    /**
     * Writes one cell. On an Exams sheet with the restriction on, a mark above its maximum is
     * refused: the cell keeps what it had, so "1000 out of 100" cannot be typed in at all.
     */
    private var lastEditKey: String = ""
    private var lastEditAt: Long = 0L

    /**
     * Remembers the rows before a change. Typing in one cell is one edit session, not
     * one snapshot per keystroke: a snapshot is taken when the cell changes or after a
     * pause, so undo steps back over words, not characters.
     */
    private fun remember(editKey: String = "") {
        val now = System.currentTimeMillis()
        if (editKey.isNotEmpty() && editKey == lastEditKey && now - lastEditAt < 2_000) {
            lastEditAt = now
            return
        }
        lastEditKey = editKey
        lastEditAt = now
        past.addLast(_rows.value)
        if (past.size > 40) past.removeFirst()
        future.clear()
        _canUndo.value = true
        _canRedo.value = false
    }

    /**
     * Reconciles rows AND their relations to [target]: rows leaving the
     * sheet have their links stashed then removed (no orphans); rows coming
     * back get their stashed links re-inserted (unique index de-dupes).
     */
    private suspend fun reconcileRows(
        current: List<SheetRowEntity>,
        target: List<SheetRowEntity>
    ) {
        db.withTransaction {
            val extra = com.blife_os.bisto.core.SheetModelOps.rowIdsToDelete(
                current.map { it.id }, target.map { it.id }
            )
            if (extra.isNotEmpty()) {
                current.filter { it.id in extra }.forEach { row ->
                    val links = db.relationDao().forEntity("sheet_row", row.stableId)
                    if (links.isNotEmpty()) deletedRowRelations[row.stableId] = links
                    db.relationDao().deleteForEntity("sheet_row", row.stableId)
                }
                db.sheetRowDao().deleteByIds(extra)
            }
            db.sheetRowDao().restore(target)
            val currentIds = current.map { it.id }.toSet()
            target.filter { it.id !in currentIds }.forEach { row ->
                deletedRowRelations[row.stableId]?.forEach { link ->
                    db.relationDao().insert(link.copy(id = 0L))
                }
            }
        }
    }

    /** Takes the last change back, reconciling the database to exactly those rows. */
    fun undo() {
        val previous = past.removeLastOrNull() ?: return
        val current = _rows.value
        future.addLast(current)
        _rows.value = previous
        _canUndo.value = past.isNotEmpty()
        _canRedo.value = true
        lastEditKey = ""
        viewModelScope.launch { reconcileRows(current, previous) }
    }

    /** Puts back the change that was taken back, re-deleting what undo restored. */
    fun redo() {
        val next = future.removeLastOrNull() ?: return
        val current = _rows.value
        past.addLast(current)
        _rows.value = next
        _canUndo.value = true
        _canRedo.value = future.isNotEmpty()
        lastEditKey = ""
        viewModelScope.launch { reconcileRows(current, next) }
    }

    /**
     * Writes one cell, typed and validated. False when refused (restrict rule
     * or a value invalid for the column type), so the screen can say so and
     * the cell keeps what it had.
     */
    fun setCell(rowId: Long, index: Int, value: String, label: String = ""): Boolean {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return true
        val columns = columns()
        val column = columns.getOrNull(index) ?: return true
        if (column.computed) return false
        val accepted = if (column.effectiveType == CellType.TEXT) {
            ColumnRules.accept(column.rule, value, column.choices)
        } else {
            value
        }
        val parsed = SheetTypes.parse(column, accepted, label)
        if (parsed is SheetTypes.Parsed.Refused) return false
        val cell = (parsed as SheetTypes.Parsed.Ok).cell
        val cells = fitCells(SheetCodec.decodeCells(row.cellsJson), columns.size)
            .toMutableList()
        cells[index] = cell
        if (refuses(sheet = _sheet.value, cells = cells.map { it.value })) return false
        val updated = row.copy(
            cellsJson = SheetCodec.encodeCells(cells),
            updatedAt = System.currentTimeMillis()
        )
        remember(editKey = "$rowId:$index")
        _rows.value = _rows.value.map { if (it.id == rowId) updated else it }
        viewModelScope.launch { db.sheetRowDao().update(updated) }
        return true
    }

    /** Writes an already-typed cell (pickers, board moves, image cells). */
    fun setTypedCell(rowId: Long, index: Int, cell: TypedCell): Boolean {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return true
        val columns = columns()
        val column = columns.getOrNull(index) ?: return true
        if (!SheetTypes.isValid(column, cell)) return false
        val cells = fitCells(SheetCodec.decodeCells(row.cellsJson), columns.size)
            .toMutableList()
        cells[index] = cell
        if (refuses(sheet = _sheet.value, cells = cells.map { it.value })) return false
        val updated = row.copy(
            cellsJson = SheetCodec.encodeCells(cells),
            updatedAt = System.currentTimeMillis()
        )
        remember(editKey = "$rowId:$index")
        _rows.value = _rows.value.map { if (it.id == rowId) updated else it }
        viewModelScope.launch { db.sheetRowDao().update(updated) }
        return true
    }

    /** True when the restriction is on and the mark this row would hold is above its maximum. */
    private fun refuses(sheet: SheetEntity?, cells: List<String>): Boolean {
        if (sheet == null || (sheet.type != SheetType.EXAMES && sheet.type != SheetType.WEIGHTED) || !sheet.restrictScores) return false
        val numbers = SheetCodec.decodeColumns(sheet.columnsJson)
            .withIndex()
            .filter { it.value.kind == ColumnKind.NUMBER }
        val scoreAt = numbers.getOrNull(0)?.index ?: return false
        val maxAt = numbers.getOrNull(1)?.index ?: return false
        val score = SheetMath.parseNumber(cells.getOrNull(scoreAt))
        val max = SheetMath.parseNumber(cells.getOrNull(maxAt))
        return SheetMath.overMaximum(score, max)
    }

    fun moveRow(from: Int, to: Int) {
        val current = _rows.value
        val moved = SheetGrid.moved(current, from, to)
        if (moved === current) return
        val renumbered = moved.mapIndexed { index, row -> row.copy(position = index) }
        _rows.value = renumbered
        viewModelScope.launch { db.withTransaction { db.sheetRowDao().updateAll(renumbered) } }
    }

    fun moveColumn(from: Int, to: Int) {
        val sheet = _sheet.value ?: return
        val columns = SheetCodec.decodeColumns(sheet.columnsJson)
        if (from !in columns.indices || to !in columns.indices || from == to) return
        val specials = com.blife_os.bisto.core.SpecialRows.decode(sheet.specialRowsJson)
        val (moved, nextSpecials) = com.blife_os.bisto.core.SheetModelOps
            .moveColumnRefs(columns, specials, from, to)
        val updated = sheet.copy(
            columnsJson = SheetCodec.encodeColumns(moved),
            specialRowsJson = com.blife_os.bisto.core.SpecialRows.encode(nextSpecials),
            updatedAt = System.currentTimeMillis()
        )
        val refit = _rows.value.map { row ->
            val fitted = fitCells(SheetCodec.decodeCells(row.cellsJson), columns.size)
            row.copy(cellsJson = SheetCodec.encodeCells(SheetGrid.moved(fitted, from, to)))
        }
        _sheet.value = updated
        _rows.value = refit
        viewModelScope.launch {
            db.withTransaction {
                db.sheetDao().update(updated)
                db.sheetRowDao().updateAll(refit)
            }
        }
    }

    fun deleteRow(rowId: Long) {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return
        remember()
        _rows.value = _rows.value.filterNot { it.id == rowId }
        viewModelScope.launch {
            db.withTransaction {
                val links = db.relationDao().forEntity("sheet_row", row.stableId)
                if (links.isNotEmpty()) deletedRowRelations[row.stableId] = links
                db.sheetRowDao().delete(row)
                db.relationDao().deleteForEntity("sheet_row", row.stableId)
            }
            cleanupImages(listOf(row))
        }
    }

    /**
     * Deletes image-cell files no remaining row references. Only app-relative
     * images/... paths are ours to remove; anything else is left alone.
     */
    private suspend fun cleanupImages(deleted: List<SheetRowEntity>) {
        // Image cells (images/…) and file cells (attachments/…) alike:
        // a stored copy goes only when no remaining row references it.
        val candidates = deleted.flatMap { row ->
            SheetCodec.decodeCells(row.cellsJson)
                .filter { it.type == CellType.IMAGE || it.type == CellType.FILE }
                .map { it.value }
        }.filter {
            (it.startsWith("images/") || it.startsWith("attachments/")) &&
                ".." !in it
        }.toSet()
        if (candidates.isEmpty()) return
        val stillUsed = db.sheetRowDao().listAll().flatMap { row ->
            SheetCodec.decodeCells(row.cellsJson)
                .filter { it.type == CellType.IMAGE || it.type == CellType.FILE }
                .map { it.value }
        }.toMutableSet()
        // Undo/redo snapshots still hold the deleted row: its file must
        // survive until the snapshot itself is gone (a leak after eviction
        // is acceptable; undo restoring a dead path is not).
        (past + future).forEach { snapshot ->
            snapshot.forEach { row ->
                SheetCodec.decodeCells(row.cellsJson)
                    .filter { it.type == CellType.IMAGE || it.type == CellType.FILE }
                    .forEach { stillUsed += it.value }
            }
        }
        val filesDir = getApplication<Application>().filesDir
        // History versions, settings and live covers/backgrounds may also
        // reference a candidate (see FileDeletionGuard).
        fileGuard.unreferenced(candidates - stillUsed).forEach { path ->
            runCatching { java.io.File(filesDir, path).delete() }
        }
    }

    fun deleteSheet(onDone: () -> Unit) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            val rows = db.sheetRowDao().forSheet(sheet.id)
            db.withTransaction {
                rows.forEach { row ->
                    db.relationDao().deleteForEntity("sheet_row", row.stableId)
                }
                db.sheetViewDao().deleteForSheet(sheet.id)
                db.sheetRowDao().deleteForSheet(sheet.id)
                db.sheetDao().delete(sheet)
                db.relationDao().deleteForEntity("sheet", sheet.stableId)
                // Its saved versions go with it, like a document's.
                historyRepo.deleteForDocument(
                    com.blife_os.bisto.core.SheetHistory.OWNER_KIND,
                    sheet.stableId
                )
            }
            cleanupImages(rows)
            onDone()
        }
    }
}
