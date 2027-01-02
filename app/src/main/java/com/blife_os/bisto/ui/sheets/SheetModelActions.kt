package com.blife_os.bisto.ui.sheets

import androidx.room.withTransaction
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetConfig
import com.blife_os.bisto.core.SheetModel
import com.blife_os.bisto.core.SheetModels
import com.blife_os.bisto.core.SheetThemes
import com.blife_os.bisto.core.SpecialRows
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetModelEntity

/** A saved model row as the domain model, or null only when the row itself is absent. */
internal fun SheetModelEntity.toSheetModel(): SheetModel = SheetModel(
    key = "saved-$id",
    name = name,
    type = type,
    columns = SheetCodec.decodeColumns(columnsJson),
    bands = SheetCodec.decodeBands(bandsJson),
    restrictScores = restrictScores,
    builtIn = false,
    id = id,
    description = description,
    specialRows = SpecialRows.decode(specialRowsJson),
    theme = SheetThemes.decode(themeJson),
    rules = com.blife_os.bisto.core.ConditionalRules.decode(rulesJson),
    createdAt = createdAt,
    updatedAt = updatedAt,
    stableId = stableId
)

/** The sheet's local configuration: everything a model carries, read off the sheet row. */
internal fun SheetEntity.localConfig(): SheetConfig = SheetConfig(
    type = type,
    columns = SheetCodec.decodeColumns(columnsJson),
    bands = SheetCodec.decodeBands(bandsJson),
    restrictScores = restrictScores,
    specialRows = SpecialRows.decode(specialRowsJson),
    theme = SheetThemes.decode(themeJson),
    description = note,
    rules = com.blife_os.bisto.core.ConditionalRules.decode(rulesJson)
)

internal fun SheetModel.toEntity(createdAt: Long, updatedAt: Long): SheetModelEntity =
    SheetModelEntity(
        id = id,
        name = name.trim(),
        type = type,
        columnsJson = SheetCodec.encodeColumns(columns),
        bandsJson = SheetCodec.encodeBands(bands),
        restrictScores = restrictScores,
        createdAt = createdAt,
        description = description,
        specialRowsJson = SpecialRows.encode(specialRows),
        themeJson = SheetThemes.encode(theme),
        updatedAt = updatedAt,
        rulesJson = com.blife_os.bisto.core.ConditionalRules.encode(rules),
        // An existing model keeps its identity; a candidate/duplicate mints one.
        stableId = stableId.ifBlank { com.blife_os.bisto.core.StableIds.newId() }
    )

/**
 * Every global-model write in one place, so the model editor, save-as from a sheet,
 * duplicate and import all validate and thread fields identically. [builtIns] are the
 * app's own shapes: their names are taken, and they can be duplicated but never
 * edited, overwritten or deleted.
 */
internal class SheetModelActions(
    private val db: BlifeDatabase,
    private val builtIns: () -> List<SheetModel>
) {
    suspend fun saved(): List<SheetModel> =
        db.sheetModelDao().listAll().map { it.toSheetModel() }

    private suspend fun existing(): List<SheetModel> = builtIns() + saved()

    /**
     * Writes a model from the editor: a new row, or the opened row keeping its id and
     * createdAt. Refusals come back as values so the screen can say why, in words.
     */
    suspend fun saveModel(model: SheetModel): SheetModels.SaveResult {
        val candidate = model.copy(name = model.name.trim())
        SheetModels.validate(candidate, existing())?.let {
            return SheetModels.SaveResult.Refused(it)
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (candidate.id == 0L) {
                db.sheetModelDao().insert(candidate.toEntity(createdAt = now, updatedAt = now))
            } else {
                val row = db.sheetModelDao().byId(candidate.id)
                db.sheetModelDao().update(
                    candidate.copy(stableId = candidate.stableId.ifBlank { row?.stableId.orEmpty() })
                        .toEntity(createdAt = row?.createdAt ?: now, updatedAt = now)
                )
            }
        }
        return SheetModels.SaveResult.Saved(candidate.name)
    }

    /** A copy under a fresh name — the way a built-in becomes editable. */
    suspend fun duplicate(model: SheetModel): SheetModels.SaveResult {
        val existing = existing()
        val copy = model.copy(
            key = "candidate",
            name = SheetModels.duplicateName(model.name, existing),
            builtIn = false,
            id = 0L,
            stableId = ""
        )
        SheetModels.validate(copy, existing)?.let {
            return SheetModels.SaveResult.Refused(it)
        }
        val now = System.currentTimeMillis()
        db.sheetModelDao().insert(copy.toEntity(createdAt = now, updatedAt = now))
        return SheetModels.SaveResult.Saved(copy.name)
    }

    /**
     * Keeps a sheet's local configuration as a global model, whole: columns, bands,
     * restrict, special rows, theme, and the sheet's note as the description.
     *
     * A name belonging to a saved model returns [SheetModels.SaveResult.NeedsOverwrite]
     * and writes nothing; only a second call with [overwriteId] set to that model
     * replaces it, keeping its id and createdAt. A built-in name is refused outright.
     */
    suspend fun saveAsModel(
        name: String,
        sheet: SheetEntity,
        overwriteId: Long? = null
    ): SheetModels.SaveResult {
        val config = sheet.localConfig()
        if (config.columns.isEmpty()) {
            return SheetModels.SaveResult.Refused(SheetModels.Refusal.EMPTY_SHEET)
        }
        val trimmed = name.trim()
        val existing = existing()
        val candidate = config.toModel(trimmed)
        val clash = existing.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (clash != null && clash.builtIn) {
            return SheetModels.SaveResult.Refused(SheetModels.Refusal.DUPLICATE)
        }
        if (clash != null && overwriteId != clash.id) {
            return SheetModels.SaveResult.NeedsOverwrite(clash.name, clash.id)
        }
        val toSave = if (clash != null) candidate.copy(id = clash.id, stableId = clash.stableId) else candidate
        SheetModels.validate(toSave, existing)?.let {
            return SheetModels.SaveResult.Refused(it)
        }
        if (clash == null && existing.any { SheetModels.sameShape(it, candidate) }) {
            return SheetModels.SaveResult.Refused(SheetModels.Refusal.SAME_SHAPE)
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (clash == null) {
                db.sheetModelDao().insert(toSave.toEntity(createdAt = now, updatedAt = now))
            } else {
                val row = db.sheetModelDao().byId(clash.id)
                db.sheetModelDao().update(
                    toSave.toEntity(createdAt = row?.createdAt ?: now, updatedAt = now)
                )
            }
        }
        return SheetModels.SaveResult.Saved(trimmed)
    }
}
