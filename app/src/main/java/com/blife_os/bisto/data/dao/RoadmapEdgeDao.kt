package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.blife_os.bisto.data.entity.RoadmapEdgeEntity
import kotlinx.coroutines.flow.Flow

/** The arrows of every map. */
@Dao
interface RoadmapEdgeDao {

    @Query("SELECT * FROM roadmap_edges ORDER BY id ASC")
    fun observeAll(): Flow<List<RoadmapEdgeEntity>>

    @Query("SELECT * FROM roadmap_edges WHERE roadmapId = :roadmapId ORDER BY id ASC")
    fun observeForRoadmap(roadmapId: Long): Flow<List<RoadmapEdgeEntity>>

    @Query("SELECT * FROM roadmap_edges WHERE roadmapId = :roadmapId ORDER BY id ASC")
    suspend fun forRoadmap(roadmapId: Long): List<RoadmapEdgeEntity>

    @Insert
    suspend fun insert(edge: RoadmapEdgeEntity): Long

    @Query("UPDATE roadmap_edges SET shape = :shape, dependency = :dependency WHERE id = :id")
    suspend fun update(id: Long, shape: String, dependency: String)

    @Query("DELETE FROM roadmap_edges WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM roadmap_edges WHERE roadmapId = :roadmapId")
    suspend fun deleteForRoadmap(roadmapId: Long)

    @Query("DELETE FROM roadmap_edges WHERE fromId = :blockId OR toId = :blockId")
    suspend fun deleteForBlock(blockId: Long)
}
