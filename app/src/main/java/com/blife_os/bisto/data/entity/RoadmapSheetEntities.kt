package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A small table that belongs to one line of one roadmap.
 *
 * It is the roadmap's own sheet, not a sheet of the Sheets tab: it is created from the line, it is
 * saved with the roadmap, and deleting the roadmap takes it with it. [columnsJson] is the list of
 * column names; the rows live beside it.
 */
@Entity(tableName = "roadmap_sheets", indices = [Index("roadmapId")])
data class RoadmapSheetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val roadmapId: Long,
    val title: String = "",
    val columnsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** One row of a roadmap sheet: a JSON array of cell strings, one per column. */
@Entity(tableName = "roadmap_sheet_rows", indices = [Index("sheetId")])
data class RoadmapSheetRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sheetId: Long,
    val position: Int = 0,
    val cellsJson: String = "[]"
)
