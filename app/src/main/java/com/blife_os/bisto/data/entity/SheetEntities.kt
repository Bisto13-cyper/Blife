package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.blife_os.bisto.core.SheetType

/**
 * A sheet is a small table the writer owns: a title, an optional cover picture, and a type that
 * decides what the app works out on its own.
 */
@Entity(tableName = "sheets")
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
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sheet_rows", indices = [Index("sheetId")])
data class SheetRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sheetId: Long,
    val position: Int = 0,
    /** One JSON array of cell strings, so a sheet can grow a column without a migration. */
    val cellsJson: String = "[]"
)

/**
 * A shape he saved and can make a new sheet from: the columns with their kinds, the colour bands,
 * and whether marks are held to their maximum. The three shapes the app ships with are not rows
 * here - they are always offered - so only what he made himself can be renamed or removed.
 */
@Entity(tableName = "sheet_models")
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
    val themeJson: String = ""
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
