package com.blife_os.bisto.ui.sheets

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.ColorBand
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SheetEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database

    private val _sheet = MutableStateFlow<SheetEntity?>(null)
    val sheet: StateFlow<SheetEntity?> = _sheet.asStateFlow()

    private val _rows = MutableStateFlow<List<SheetRowEntity>>(emptyList())
    val rows: StateFlow<List<SheetRowEntity>> = _rows.asStateFlow()

    private var loadedId: Long = 0L

    fun load(sheetId: Long) {
        if (loadedId == sheetId) return
        loadedId = sheetId
        viewModelScope.launch {
            _sheet.value = db.sheetDao().byId(sheetId)
            _rows.value = db.sheetRowDao().forSheet(sheetId)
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

    fun setColumns(columns: List<String>) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(columnsJson = SheetCodec.encodeStrings(columns)))
    }

    fun setBands(bands: List<ColorBand>) {
        val sheet = _sheet.value ?: return
        save(sheet.copy(bandsJson = SheetCodec.encodeBands(bands)))
    }

    fun addRow() {
        val sheet = _sheet.value ?: return
        val width = SheetCodec.decodeStrings(sheet.columnsJson).size
        viewModelScope.launch {
            val row = SheetRowEntity(
                sheetId = sheet.id,
                position = _rows.value.size,
                cellsJson = SheetCodec.encodeStrings(List(width) { "" })
            )
            val id = db.sheetRowDao().insert(row)
            _rows.value = _rows.value + row.copy(id = id)
        }
    }

    fun setCell(rowId: Long, index: Int, value: String) {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return
        val cells = SheetCodec.decodeStrings(row.cellsJson).toMutableList()
        while (cells.size <= index) cells.add("")
        cells[index] = value
        val updated = row.copy(cellsJson = SheetCodec.encodeStrings(cells))
        _rows.value = _rows.value.map { if (it.id == rowId) updated else it }
        viewModelScope.launch { db.sheetRowDao().update(updated) }
    }

    fun deleteRow(rowId: Long) {
        val row = _rows.value.firstOrNull { it.id == rowId } ?: return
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
