package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.MainGroupEntity
import com.blife_os.bisto.data.entity.MainLayoutHistoryEntity
import com.blife_os.bisto.data.entity.MainPlacementEntity
import com.blife_os.bisto.data.entity.MainWorkspaceEntity
import kotlinx.coroutines.flow.Flow

/** Main Workspace persistence (G5). Rules live in MainRepository. */
@Dao
interface MainDao {

    @Query("SELECT * FROM main_workspaces ORDER BY position ASC, createdAt ASC, id ASC")
    fun observeWorkspaces(): Flow<List<MainWorkspaceEntity>>

    @Query("SELECT * FROM main_workspaces ORDER BY position ASC, createdAt ASC, id ASC")
    suspend fun listWorkspaces(): List<MainWorkspaceEntity>

    @Query("SELECT * FROM main_workspaces WHERE id = :id")
    suspend fun workspaceById(id: String): MainWorkspaceEntity?

    @Query("SELECT COUNT(*) FROM main_workspaces")
    suspend fun workspaceCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspace(workspace: MainWorkspaceEntity)

    @Update
    suspend fun updateWorkspace(workspace: MainWorkspaceEntity)

    @Query("DELETE FROM main_workspaces WHERE id = :id")
    suspend fun deleteWorkspace(id: String)

    @Query(
        "SELECT * FROM main_groups WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC, id ASC"
    )
    fun observeGroups(workspaceId: String): Flow<List<MainGroupEntity>>

    @Query(
        "SELECT * FROM main_groups WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC, id ASC"
    )
    suspend fun listGroups(workspaceId: String): List<MainGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: MainGroupEntity)

    @Query("DELETE FROM main_groups WHERE id = :id")
    suspend fun deleteGroup(id: String)

    @Query("DELETE FROM main_groups WHERE workspaceId = :workspaceId")
    suspend fun deleteGroupsOf(workspaceId: String)

    @Query(
        "SELECT * FROM main_placements WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC, id ASC"
    )
    fun observePlacements(workspaceId: String): Flow<List<MainPlacementEntity>>

    @Query(
        "SELECT * FROM main_placements WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC, id ASC"
    )
    suspend fun listPlacements(workspaceId: String): List<MainPlacementEntity>

    @Query("SELECT * FROM main_placements WHERE id = :id")
    suspend fun placementById(id: String): MainPlacementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlacement(placement: MainPlacementEntity)

    /** Removing a slot only; the referenced original is never touched. */
    @Query("DELETE FROM main_placements WHERE id = :id")
    suspend fun deletePlacement(id: String)

    @Query("DELETE FROM main_placements WHERE workspaceId = :workspaceId")
    suspend fun deletePlacementsOf(workspaceId: String)

    @Query("UPDATE main_placements SET groupId = NULL WHERE groupId = :groupId")
    suspend fun ungroupPlacements(groupId: String)

    @Query(
        "SELECT * FROM main_layout_history WHERE workspaceId = :workspaceId " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun observeHistory(workspaceId: String): Flow<List<MainLayoutHistoryEntity>>

    @Query(
        "SELECT * FROM main_layout_history WHERE workspaceId = :workspaceId " +
            "ORDER BY createdAt DESC, id DESC"
    )
    suspend fun listHistory(workspaceId: String): List<MainLayoutHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: MainLayoutHistoryEntity)

    @Query("DELETE FROM main_layout_history WHERE id = :id")
    suspend fun deleteHistory(id: String)

    @Query("DELETE FROM main_layout_history WHERE workspaceId = :workspaceId")
    suspend fun deleteHistoryOf(workspaceId: String)
}
