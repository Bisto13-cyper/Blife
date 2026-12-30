package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoadmapDao {

    @Query("SELECT * FROM roadmaps ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<RoadmapEntity>>

    @Query("SELECT * FROM roadmaps WHERE id = :id")
    suspend fun byId(id: Long): RoadmapEntity?

    @Query("SELECT * FROM roadmaps WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): RoadmapEntity?

    @Query("SELECT * FROM roadmaps WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<RoadmapEntity?>

    @Query("SELECT * FROM roadmaps ORDER BY id ASC")
    suspend fun listAll(): List<RoadmapEntity>

    @Insert
    suspend fun insert(roadmap: RoadmapEntity): Long

    @Update
    suspend fun update(roadmap: RoadmapEntity)

    @Delete
    suspend fun delete(roadmap: RoadmapEntity)
}

@Dao
interface RoadmapBlockDao {

    @Query("SELECT * FROM roadmap_blocks WHERE roadmapId = :roadmapId ORDER BY position ASC, id ASC")
    fun observeForRoadmap(roadmapId: Long): Flow<List<RoadmapBlockEntity>>

    @Query("SELECT * FROM roadmap_blocks ORDER BY roadmapId ASC, position ASC")
    fun observeAll(): Flow<List<RoadmapBlockEntity>>

    @Query("SELECT * FROM roadmap_blocks WHERE roadmapId = :roadmapId ORDER BY position ASC, id ASC")
    suspend fun forRoadmap(roadmapId: Long): List<RoadmapBlockEntity>

    @Query("SELECT * FROM roadmap_blocks ORDER BY id ASC")
    suspend fun listAll(): List<RoadmapBlockEntity>

    @Insert
    suspend fun insert(block: RoadmapBlockEntity): Long

    @Update
    suspend fun update(block: RoadmapBlockEntity)

    @Delete
    suspend fun delete(block: RoadmapBlockEntity)

    @Query("DELETE FROM roadmap_blocks WHERE roadmapId = :roadmapId")
    suspend fun deleteForRoadmap(roadmapId: Long)
}

@Dao
interface RoadmapItemDao {

    @Query("SELECT * FROM roadmap_items ORDER BY blockId ASC, position ASC, id ASC")
    fun observeAll(): Flow<List<RoadmapItemEntity>>

    @Query("SELECT * FROM roadmap_items WHERE blockId = :blockId ORDER BY position ASC, id ASC")
    fun observeForBlock(blockId: Long): Flow<List<RoadmapItemEntity>>

    @Query("SELECT * FROM roadmap_items WHERE blockId = :blockId ORDER BY position ASC, id ASC")
    suspend fun forBlock(blockId: Long): List<RoadmapItemEntity>

    @Query("SELECT * FROM roadmap_items ORDER BY id ASC")
    suspend fun listAll(): List<RoadmapItemEntity>

    @Query("SELECT * FROM roadmap_items WHERE id = :id")
    suspend fun byId(id: Long): RoadmapItemEntity?

    @Insert
    suspend fun insert(item: RoadmapItemEntity): Long

    @Update
    suspend fun update(item: RoadmapItemEntity)

    @Delete
    suspend fun delete(item: RoadmapItemEntity)

    @Query("DELETE FROM roadmap_items WHERE blockId = :blockId")
    suspend fun deleteForBlock(blockId: Long)
}
