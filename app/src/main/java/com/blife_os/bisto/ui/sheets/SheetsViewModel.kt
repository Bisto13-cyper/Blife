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

class SheetsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database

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
        viewModelScope.launch { _found.value = db.sheetDao().searchDeep(clean) }
    }

    /** The shapes he saved himself, oldest first, offered next to the three the app ships with. */
    val savedModels: StateFlow<List<SheetModel>> = db.sheetModelDao().observeAll()
        .map { rows -> rows.mapNotNull { toModel(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The three the app ships with, named with whatever the screen passes in for its language. */
    fun builtIns(
        subject: String,
        exam: String,
        score: String,
        max: String,
        percent: String,
        weight: String
    ): List<SheetModel> = SheetModels.builtIns(subject, exam, score, max, percent, weight)

    /**
     * Keeps the shape of a sheet he already made, so a new sheet can start from it. A shape with
     * the same name or the same content is refused with the reason, instead of quietly making a
     * second copy he did not ask for.
     */
    suspend fun saveAsModel(
        name: String,
        sheet: SheetEntity
    ): SheetModels.SaveResult {
        val existing = db.sheetModelDao().listAll().mapNotNull { toModel(it) }
        val trimmed = name.trim()
        when (val problem = SheetModels.nameProblem(trimmed, existing)) {
            ModelNameProblem.EMPTY -> return SheetModels.SaveResult.Refused(SheetModels.Refusal.EMPTY)
            ModelNameProblem.TOO_LONG -> return SheetModels.SaveResult.Refused(SheetModels.Refusal.TOO_LONG)
            ModelNameProblem.DUPLICATE -> return SheetModels.SaveResult.Refused(SheetModels.Refusal.DUPLICATE)
            null -> Unit
        }
        val columns = SheetCodec.decodeColumns(sheet.columnsJson)
        if (columns.isEmpty()) return SheetModels.SaveResult.Refused(SheetModels.Refusal.EMPTY_SHEET)
        val candidate = SheetModel(
            key = "saved",
            name = trimmed,
            type = sheet.type,
            columns = columns,
            bands = SheetCodec.decodeBands(sheet.bandsJson),
            restrictScores = sheet.restrictScores
        )
        if (existing.any { SheetModels.sameShape(it, candidate) }) {
            return SheetModels.SaveResult.Refused(SheetModels.Refusal.SAME_SHAPE)
        }
        db.sheetModelDao().insert(
            SheetModelEntity(
                name = trimmed,
                type = sheet.type,
                columnsJson = sheet.columnsJson,
                bandsJson = sheet.bandsJson,
                restrictScores = sheet.restrictScores
            )
        )
        return SheetModels.SaveResult.Saved(trimmed)
    }

    /** What an import turned out to be, so the screen can say it plainly. */
    sealed interface ImportOutcome {
        data class SheetMade(val title: String) : ImportOutcome
        data class ModelSaved(val name: String) : ImportOutcome
        data class Refused(val message: String) : ImportOutcome
    }

    /**
     * Reads a file he picked: a plain CSV becomes a simple sheet, our own BCSV becomes whatever it
     * says it is - a sheet, or a shape for the model list. A shape is refused when the name is
     * taken or when an identical shape is already saved, so the same thing cannot sit there twice.
     */
    suspend fun importText(text: String, fileName: String): ImportOutcome {
        val trimmed = text.trimStart()
        return if (trimmed.startsWith(SheetExchange.MAGIC)) importBcsv(trimmed, fileName)
        else importCsv(text, fileName)
    }

    private suspend fun importCsv(text: String, fileName: String): ImportOutcome {
        return when (val read = SheetExchange.fromCsv(text)) {
            is SheetExchange.Result.Refused -> ImportOutcome.Refused(read.problem.name)
            is SheetExchange.Result.Ok -> {
                val payload = read.payload
                val title = payload.title.ifBlank { fileName.substringBeforeLast('.') }.ifBlank { "Imported" }
                makeSheet(title, payload.type, payload.columns, payload.bands, payload.rows)
                ImportOutcome.SheetMade(title)
            }
        }
    }

    private suspend fun importBcsv(text: String, fileName: String): ImportOutcome {
        val read = SheetExchange.fromBcsv(text)
        if (read is SheetExchange.Result.Refused) {
            return ImportOutcome.Refused(
                when (read.problem) {
                    SheetExchange.Problem.UNSUPPORTED_VERSION -> "version ${read.version ?: 0}"
                    else -> read.problem.name
                }
            )
        }
        val payload = (read as SheetExchange.Result.Ok).payload
        if (payload.kind == SheetExchange.KIND_MODEL) {
            val existing = db.sheetModelDao().listAll().mapNotNull { toModel(it) }
            val name = payload.title.trim().ifBlank { fileName.substringBeforeLast('.').ifBlank { "Model" } }
            val candidate = SheetModel(
                key = "candidate",
                name = name,
                type = payload.type,
                columns = payload.columns,
                bands = payload.bands,
                restrictScores = payload.restrictScores
            )
            if (existing.any { it.name.equals(name, ignoreCase = true) }) {
                return ImportOutcome.Refused("DUPLICATE_NAME")
            }
            if (existing.any { SheetModels.sameShape(it, candidate) }) {
                return ImportOutcome.Refused("SAME_SHAPE")
            }
            db.sheetModelDao().insert(
                SheetModelEntity(
                    name = name,
                    type = payload.type,
                    columnsJson = SheetCodec.encodeColumns(payload.columns),
                    bandsJson = SheetCodec.encodeBands(payload.bands),
                    restrictScores = payload.restrictScores
                )
            )
            return ImportOutcome.ModelSaved(name)
        }
        val title = payload.title.ifBlank { fileName.substringBeforeLast('.') }.ifBlank { "Imported" }
        makeSheet(title, payload.type, payload.columns, payload.bands, payload.rows)
        return ImportOutcome.SheetMade(title)
    }

    private suspend fun makeSheet(
        title: String,
        type: SheetType,
        columns: List<SheetColumn>,
        bands: List<com.blife_os.bisto.core.ColorBand>,
        rows: List<List<String>>
    ) {
        val id = db.sheetDao().insert(
            SheetEntity(
                title = title,
                type = type,
                columnsJson = SheetCodec.encodeColumns(columns),
                bandsJson = SheetCodec.encodeBands(bands)
            )
        )
        val filled = rows.ifEmpty { List(SheetGrid.DEFAULT_ROWS) { emptyList() } }
        filled.forEachIndexed { index, cells ->
            db.sheetRowDao().insert(
                SheetRowEntity(
                    sheetId = id,
                    position = index,
                    cellsJson = SheetCodec.encodeStrings(SheetGrid.fit(cells, columns.size))
                )
            )
        }
    }

    fun deleteModel(model: SheetModel) {
        if (model.builtIn || model.id == 0L) return
        viewModelScope.launch {
            db.sheetModelDao().listAll().firstOrNull { it.id == model.id }?.let { db.sheetModelDao().delete(it) }
        }
    }

    private fun toModel(entity: SheetModelEntity): SheetModel? {
        val columns = SheetCodec.decodeColumns(entity.columnsJson)
        if (columns.isEmpty()) return null
        return SheetModel(
            key = "saved-${entity.id}",
            name = entity.name,
            type = entity.type,
            columns = columns,
            bands = SheetCodec.decodeBands(entity.bandsJson),
            restrictScores = entity.restrictScores,
            builtIn = false,
            id = entity.id
        )
    }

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

    val groups: StateFlow<List<SheetGroupEntity>> = db.sheetGroupDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Makes a group, or says why it cannot: a blank name or one already in use. */
    suspend fun createGroup(name: String): SheetGroups.NameResult {
        val existing = db.sheetGroupDao().listAll().map { it.id to it.name }
        when (SheetGroups.nameProblem(name, existing)) {
            GroupNameProblem.EMPTY -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.EMPTY)
            GroupNameProblem.TOO_LONG -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.TOO_LONG)
            GroupNameProblem.DUPLICATE -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.DUPLICATE)
            null -> Unit
        }
        db.sheetGroupDao().insert(SheetGroupEntity(name = name.trim(), position = existing.size))
        return SheetGroups.NameResult.Made(name.trim())
    }

    suspend fun renameGroup(group: SheetGroupEntity, name: String): SheetGroups.NameResult {
        val existing = db.sheetGroupDao().listAll().map { it.id to it.name }
        when (SheetGroups.nameProblem(name, existing, selfId = group.id)) {
            GroupNameProblem.EMPTY -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.EMPTY)
            GroupNameProblem.TOO_LONG -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.TOO_LONG)
            GroupNameProblem.DUPLICATE -> return SheetGroups.NameResult.Refused(SheetGroups.Refusal.DUPLICATE)
            null -> Unit
        }
        db.sheetGroupDao().update(group.copy(name = name.trim()))
        return SheetGroups.NameResult.Made(name.trim())
    }

    /** Removing a group never removes the sheets in it: they go back to the ungrouped shelf. */
    fun deleteGroup(group: SheetGroupEntity) {
        viewModelScope.launch {
            db.sheetGroupDao().ungroup(group.id)
            db.sheetGroupDao().delete(group)
        }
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

    fun moveToGroup(sheet: SheetEntity, groupId: Long) {
        viewModelScope.launch {
            db.sheetDao().update(sheet.copy(groupId = groupId, updatedAt = System.currentTimeMillis()))
        }
    }

    fun delete(sheet: SheetEntity) {
        viewModelScope.launch {
            db.sheetRowDao().deleteForSheet(sheet.id)
            db.sheetDao().delete(sheet)
        }
    }
}
