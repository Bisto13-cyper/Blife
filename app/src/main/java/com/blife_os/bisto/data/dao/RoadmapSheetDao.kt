package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.RoadmapSheetEntity
import com.blife_os.bisto.data.entity.RoadmapSheetRowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoadmapSheetDao {

    @Insert
    suspend fun insertSheet(sheet: RoadmapSheetEntity): Long

    @Update
    suspend fun updateSheet(sheet: RoadmapSheetEntity)

    @Query("SELECT * FROM roadmap_sheets WHERE id = :id")
    suspend fun sheet(id: Long): RoadmapSheetEntity?

    @Query("SELECT * FROM roadmap_sheets WHERE id = :id")
    fun observeSheet(id: Long): Flow<RoadmapSheetEntity?>

    @Query("SELECT * FROM roadmap_sheets WHERE roadmapId = :roadmapId ORDER BY id ASC")
    suspend fun sheetsForRoadmap(roadmapId: Long): List<RoadmapSheetEntity>

    @Insert
    suspend fun insertRow(row: RoadmapSheetRowEntity): Long

    @Update
    suspend fun updateRow(row: RoadmapSheetRowEntity)

    @Query("DELETE FROM roadmap_sheet_rows WHERE id = :id")
    suspend fun deleteRow(id: Long)

    @Query("SELECT * FROM roadmap_sheet_rows WHERE sheetId = :sheetId ORDER BY position ASC, id ASC")
    fun observeRows(sheetId: Long): Flow<List<RoadmapSheetRowEntity>>

    @Query("SELECT * FROM roadmap_sheet_rows WHERE sheetId = :sheetId ORDER BY position ASC, id ASC")
    suspend fun rows(sheetId: Long): List<RoadmapSheetRowEntity>

    @Query("DELETE FROM roadmap_sheet_rows WHERE sheetId IN (SELECT id FROM roadmap_sheets WHERE roadmapId = :roadmapId)")
    suspend fun deleteRowsForRoadmap(roadmapId: Long)

    @Query("DELETE FROM roadmap_sheets WHERE roadmapId = :roadmapId")
    suspend fun deleteForRoadmap(roadmapId: Long)
}
