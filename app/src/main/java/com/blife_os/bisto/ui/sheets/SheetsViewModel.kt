package com.blife_os.bisto.ui.sheets

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SheetsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database

    val sheets: StateFlow<List<SheetEntity>> = db.sheetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(title: String, type: SheetType, columns: List<String>, bandsJson: String) {
        val name = title.trim().ifBlank { return }
        viewModelScope.launch {
            db.sheetDao().insert(
                SheetEntity(title = name, type = type, columnsJson = com.blife_os.bisto.core.SheetCodec.encodeStrings(columns), bandsJson = bandsJson)
            )
        }
    }

    fun delete(sheet: SheetEntity) {
        viewModelScope.launch {
            db.sheetRowDao().deleteForSheet(sheet.id)
            db.sheetDao().delete(sheet)
        }
    }
}
