package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.blife_os.bisto.core.SheetType

/**
 * Nine columns here (sheets.specialRowsJson/rulesJson, sheet_rows.createdAt/
 * updatedAt, sheet_models.updatedAt/rulesJson, sheet_views.kind/configJson/
 * position) deliberately declare NO @ColumnInfo defaultValue, even though
 * the 30->31 / 31->32 migrations added them WITH a DEFAULT. A database
 * fresh-created at schema v31-v37 was built from entities without those
 * defaults, so its tables have no DEFAULT clause; Room only checks a
 * column default when the entity declares one, so declaring one now would
 * make every such database fail TableInfo validation on open (crash-loop),
 * while declaring none accepts both shapes. The migration DEFAULTs stay
 * (they backfill existing rows); Kotlin defaults supply values on insert.
 * tools/schema_audit.py encodes this one-way rule - do not "fix" the drift.
 *
 * A sheet is a small table the writer owns: a title, an optional cover picture, and a type that
 * decides what the app works out on its own.
 */
@Entity(tableName = "sheets", indices = [Index(value = ["stableId"], unique = true)])
data class SheetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val type: SheetType = SheetType.SIMPLE,
    val coverUri: String? = null,
    val columnsJson: String = "",
    val bandsJson: String = "",
    /** Exams only: refuse a mark higher than the maximum it is out of. */
    val restrictScores: Boolean = false,
    /** What the table is printed on: auto, black, silver, gold, or his own colour as #RRGGBB. */
    val tint: String = "auto",
    /** Which group the sheet sits in, or 0 for no group. */
    val groupId: Long = 0L,
    /** The four colours this sheet is painted with, or empty to follow the Sheets default. */
    val themeJson: String = "",
    val note: String = "",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** The sheet's own special rows, copied from its model at creation and editable here. */
    val specialRowsJson: String = "",
    /**
     * The global model this sheet was made from, informational only: it names the source
     * for the explicit update action and never makes the sheet inherit later edits.
     */
    val sourceModelId: Long? = null,
    /** Conditional-formatting rules (core/ConditionalRules codec v2); empty = derive from bands. */
    val rulesJson: String = "",
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId()
)

@Entity(tableName = "sheet_rows", indices = [Index("sheetId"), Index(value = ["stableId"], unique = true)])
data class SheetRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sheetId: Long,
    val position: Int = 0,
    /** Codec v2 typed cells; plain strings inside remain valid text cells. */
    val cellsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId()
)

/**
 * A shape he saved and can make a new sheet from: the columns with their kinds, the colour bands,
 * and whether marks are held to their maximum. The three shapes the app ships with are not rows
 * here - they are always offered - so only what he made himself can be renamed or removed.
 */
@Entity(tableName = "sheet_models", indices = [Index(value = ["stableId"], unique = true)])
data class SheetModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: SheetType = SheetType.SIMPLE,
    val columnsJson: String = "",
    val bandsJson: String = "",
    val restrictScores: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** What the model is for, in his words. */
    val description: String = "",
    /** The special rows the model carries, worked out over the whole table. */
    val specialRowsJson: String = "",
    /** The four colours the model starts a table with. */
    val themeJson: String = "",
    /** Last edit; editing a model no longer resets createdAt and reorders the list. */
    val updatedAt: Long = System.currentTimeMillis(),
    /** Conditional rules the model carries into sheets made from it. */
    val rulesJson: String = "",
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId()
)

/**
 * A saved view of one sheet: grid/board/gallery/timeline over the same rows.
 * The config holds sort keys, filters, group-by and visible columns by stable
 * column id; a view never copies row data.
 */
@Entity(tableName = "sheet_views", indices = [Index("sheetId")])
data class SheetViewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sheetId: Long,
    val name: String,
    val kind: String = "GRID",
    val configJson: String = "",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * A folder of sheets inside the Sheets tab. It only groups them on screen: a sheet stays a sheet,
 * keeps its own settings, and moving it in or out of a group never touches its data.
 */
@Entity(tableName = "sheet_groups")
data class SheetGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /** The group this one sits inside, or 0 for a group on the shelf itself. */
    val parentId: Long = 0L,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
