package com.blife_os.bisto.ui.sheets

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetGrid
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.data.entity.SheetEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SheetsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database

    val sheets: StateFlow<List<SheetEntity>> = db.sheetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(title: String, type: SheetType, columns: List<SheetColumn>, bandsJson: String) {
        val name = title.trim().ifBlank { return }
        viewModelScope.launch {
            val id = db.sheetDao().insert(
                SheetEntity(
                    title = name,
                    type = type,
                    columnsJson = SheetCodec.encodeColumns(columns),
                    bandsJson = bandsJson
                )
            )
            // A fresh sheet opens as a grid: ten rows, ready to type in.
            repeat(SheetGrid.DEFAULT_ROWS) { index ->
                db.sheetRowDao().insert(
                    SheetRowEntity(
                        sheetId = id,
                        position = index,
                        cellsJson = SheetCodec.encodeStrings(SheetGrid.emptyCells(columns.size))
                    )
                )
            }
        }
    }

    fun delete(sheet: SheetEntity) {
        viewModelScope.launch {
            db.sheetRowDao().deleteForSheet(sheet.id)
            db.sheetDao().delete(sheet)
        }
    }
}
