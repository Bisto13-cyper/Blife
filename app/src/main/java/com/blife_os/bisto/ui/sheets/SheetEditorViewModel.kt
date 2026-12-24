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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SheetEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database
    private val prefs = (application as BlifeApplication).preferences

    private val _sheet = MutableStateFlow<SheetEntity?>(null)
    val sheet: StateFlow<SheetEntity?> = _sheet.asStateFlow()

    /** The groups he can move this sheet into. */
    val groups: StateFlow<List<SheetGroupEntity>> = db.sheetGroupDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The last changes to cells and rows, so a slip can be taken back. */
    private val past = ArrayDeque<List<SheetRowEntity>>()
    private val future = ArrayDeque<List<SheetRowEntity>>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _rows = MutableStateFlow<List<SheetRowEntity>>(emptyList())
    val rows: StateFlow<List<SheetRowEntity>> = _rows.asStateFlow()

    private var loadedId: Long = 0L

    fun load(sheetId: Long) {
        if (loadedId == sheetId) return
        loadedId = sheetId
        viewModelScope.launch {
            val loaded = db.sheetDao().byId(sheetId) ?: return@launch
            var columns = SheetCodec.decodeColumns(loaded.columnsJson)

            // A sheet made before the grid existed has no percentage column and may have no rows.
            // Both are filled in on open, without touching a single cell he typed.
            if (loaded.type == com.blife_os.bisto.core.SheetType.EXAMES && columns.none { it.computed }) {
                columns = columns + SheetColumn(
                    getApplication<Application>().getString(com.blife_os.bisto.R.string.sheet_percent),
                    ColumnKind.PERCENT
                )
                val updated = loaded.copy(columnsJson = SheetCodec.encodeColumns(columns))
                db.sheetDao().update(updated)
                _sheet.value = updated
            } else {
                _sheet.value = loaded
            }

            val existing = db.sheetRowDao().forSheet(sheetId)
            if (existing.isEmpty()) {
                repeat(SheetGrid.DEFAULT_ROWS) { index ->
                    db.sheetRowDao().insert(
                        SheetRowEntity(
                            sheetId = sheetId,
                            position = index,
                            cellsJson = SheetCodec.encodeStrings(SheetGrid.emptyCells(columns.size))
                        )
                    )
                }
                _rows.value = db.sheetRowDao().forSheet(sheetId)
            } else {
                _rows.value = existing
            }
        }
    }

    fun columns(): List<SheetColumn> = SheetCodec.decodeColumns(_sheet.value?.columnsJson)

    /**
     * Keeps this sheet's shape as a model, so a new sheet can start from it. The answer comes back
     * as a value, so the screen can say "saved" or exactly why not.
     */
    fun saveAsModel(name: String, onResult: (SheetModels.SaveResult) -> Unit) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            val existing = db.sheetModelDao().listAll().mapNotNull { row ->
                val columns = SheetCodec.decodeColumns(row.columnsJson)
                if (columns.isEmpty()) null else SheetModel(
                    key = "saved-${row.id}",
                    name = row.name,
                    type = row.type,
                    columns = columns,
                    bands = SheetCodec.decodeBands(row.bandsJson),
                    restrictScores = row.restrictScores,
                    id = row.id
                )
            }
            val trimmed = name.trim()
            when (SheetModels.nameProblem(trimmed, existing)) {
                ModelNameProblem.EMPTY -> return@launch onResult(SheetModels.SaveResult.Refused(SheetModels.Refusal.EMPTY))
                ModelNameProblem.TOO_LONG -> return@launch onResult(SheetModels.SaveResult.Refused(SheetModels.Refusal.TOO_LONG))
                ModelNameProblem.DUPLICATE -> return@launch onResult(SheetModels.SaveResult.Refused(SheetModels.Refusal.DUPLICATE))
                null -> Unit
            }
            val columns = SheetCodec.decodeColumns(sheet.columnsJson)
            if (columns.isEmpty()) {
                return@launch onResult(SheetModels.SaveResult.Refused(SheetModels.Refusal.EMPTY_SHEET))
            }
            val candidate = SheetModel(
                key = "candidate",
                name = trimmed,
                type = sheet.type,
                columns = columns,
                bands = SheetCodec.decodeBands(sheet.bandsJson),
                restrictScores = sheet.restrictScores
            )
            if (existing.any { SheetModels.sameShape(it, candidate) }) {
                return@launch onResult(SheetModels.SaveResult.Refused(SheetModels.Refusal.SAME_SHAPE))
            }
            db.sheetModelDao().insert(
                SheetModelEntity(
                    name = trimmed,
                    type = sheet.type,
                    columnsJson = sheet.columnsJson,
                    bandsJson = sheet.bandsJson,
                    restrictScores = sheet.restrictScores,
                    description = "",
                    specialRowsJson = "",
                    themeJson = sheet.themeJson
                )
            )
            onResult(SheetModels.SaveResult.Saved(trimmed))
        }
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
        save(sheet.copy(bandsJson = SheetCodec.encodeBands(bands)))
    }

    /** Rewrites one column wholesale: its name, what it does, and the rules he set on it. */
    fun setColumn(index: Int, column: SheetColumn) {
        val sheet = _sheet.value ?: return
        val columns = SheetCodec.decodeColumns(sheet.columnsJson).toMutableList()
        if (index !in columns.indices) return
        columns[index] = column
        save(sheet.copy(columnsJson = SheetCodec.encodeColumns(columns)))
        _sheet.value = sheet.copy(columnsJson = SheetCodec.encodeColumns(columns))
        viewModelScope.launch {
            val width = columns.size
            _rows.value.forEach { row ->
                val fitted = SheetGrid.fit(SheetCodec.decodeStrings(row.cellsJson), width)
                val updated = row.copy(cellsJson = SheetCodec.encodeStrings(fitted))
                db.sheetRowDao().update(updated)
            }
            _rows.value = _rows.value.map { row ->
                row.copy(cellsJson = SheetCodec.encodeStrings(SheetGrid.fit(SheetCodec.decodeStrings(row.cellsJson), width)))
            }
        }
    }

    fun setColumnName(index: Int, name: String) {
        val sheet = _sheet.value ?: return
        val columns = SheetCodec.decodeColumns(sheet.columnsJson).toMutableList()
        if (index !in columns.indices) return
        columns[index] = columns[index].copy(name = name)
        save(sheet.copy(columnsJson = SheetCodec.encodeColumns(columns)))
    }

    /** A new column goes on the end and every row grows a cell for it. */
    fun addColumn() {
        val sheet = _sheet.value ?: return
        val columns = SheetCodec.decodeColumns(sheet.columnsJson)
        val next = columns + SheetColumn("${columns.size + 1}", ColumnKind.TEXT)
        save(sheet.copy(columnsJson = SheetCodec.encodeColumns(next)))
        viewModelScope.launch {
            val width = next.size
            _rows.value.forEach { row ->
                val fitted = SheetGrid.fit(SheetCodec.decodeStrings(row.cellsJson), width)
                val updated = row.copy(cellsJson = SheetCodec.encodeStrings(fitted))
                db.sheetRowDao().update(updated)
            }
            _rows.value = _rows.value.map { row ->
                row.copy(cellsJson = SheetCodec.encodeStrings(SheetGrid.fit(SheetCodec.decodeStrings(row.cellsJson), width)))
            }
        }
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
                cellsJson = SheetCodec.encodeStrings(SheetGrid.emptyCells(width))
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
    /** Remembers the shape of the rows before a change, and clears anything that was undone. */
    private fun remember() {
        past.addLast(_rows.value)
        if (past.size > 40) past.removeFirst()
        future.clear()
        _canUndo.value = true
        _canRedo.value = false
    }

    /** Takes the last change back, putting the rows exactly as they were. */
    fun undo() {
        val previous = past.removeLastOrNull() ?: return
        future.addLast(_rows.value)
        _rows.value = previous
        _canUndo.value = past.isNotEmpty()
        _canRedo.value = true
        // restore, not update: a row that was deleted is gone from the table, and an update would
        // quietly do nothing, which is how an undo after a delete used to lose the row for good.
        viewModelScope.launch { db.sheetRowDao().restore(previous) }
    }

    /** Puts back the change that was taken back. */
    fun redo() {
        val next = future.removeLastOrNull() ?: return
        past.addLast(_rows.value)
        _rows.value = next
        _canUndo.value = true
        _canRedo.value = future.isNotEmpty()
        viewModelScope.launch { next.forEach { db.sheetRowDao().update(it) } }
    }

    fun setCell(rowId: Long, index: Int, value: String) {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return
        val columns = SheetCodec.decodeColumns(_sheet.value?.columnsJson)
        val rule = columns.getOrNull(index)?.rule ?: ColumnRule.ANY
        val allowed = ColumnRules.accept(rule, value, columns.getOrNull(index)?.choices.orEmpty())
        val cells = SheetCodec.decodeStrings(row.cellsJson).toMutableList()
        while (cells.size <= index) cells.add("")
        cells[index] = allowed
        if (refuses(sheet = _sheet.value, cells = cells)) return
        val updated = row.copy(cellsJson = SheetCodec.encodeStrings(cells))
        remember()
        _rows.value = _rows.value.map { if (it.id == rowId) updated else it }
        viewModelScope.launch { db.sheetRowDao().update(updated) }
    }

    /** True when the restriction is on and the mark this row would hold is above its maximum. */
    private fun refuses(sheet: SheetEntity?, cells: List<String>): Boolean {
        if (sheet == null || sheet.type != SheetType.EXAMES || !sheet.restrictScores) return false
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
        viewModelScope.launch { renumbered.forEach { db.sheetRowDao().update(it) } }
    }

    fun moveColumn(from: Int, to: Int) {
        val sheet = _sheet.value ?: return
        val columns = SheetCodec.decodeColumns(sheet.columnsJson)
        val moved = SheetGrid.moved(columns, from, to)
        if (moved === columns) return
        save(sheet.copy(columnsJson = SheetCodec.encodeColumns(moved)))
        viewModelScope.launch {
            _rows.value.forEach { row ->
                val cells = SheetCodec.decodeStrings(row.cellsJson)
                val fitted = SheetGrid.fit(cells, columns.size)
                val reordered = SheetGrid.moved(fitted, from, to)
                val updated = row.copy(cellsJson = SheetCodec.encodeStrings(reordered))
                db.sheetRowDao().update(updated)
            }
            _rows.value = _rows.value.map { row ->
                val cells = SheetGrid.fit(SheetCodec.decodeStrings(row.cellsJson), columns.size)
                row.copy(cellsJson = SheetCodec.encodeStrings(SheetGrid.moved(cells, from, to)))
            }
        }
    }

    fun deleteRow(rowId: Long) {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return
        remember()
        _rows.value = _rows.value.filterNot { it.id == rowId }
        viewModelScope.launch { db.sheetRowDao().delete(row) }
    }

    fun deleteSheet(onDone: () -> Unit) {
        val sheet = _sheet.value ?: return
        viewModelScope.launch {
            db.sheetRowDao().deleteForSheet(sheet.id)
            db.sheetDao().delete(sheet)
            onDone()
        }
    }
}
