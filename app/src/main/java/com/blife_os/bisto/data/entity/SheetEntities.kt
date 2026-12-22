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
