package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.blife_os.bisto.data.entity.RoadmapPersonEntity
import kotlinx.coroutines.flow.Flow

/** Which people are linked to which roadmap. */
@Dao
interface RoadmapPersonDao {

    @Query("SELECT * FROM roadmap_people ORDER BY addedAt ASC")
    fun observeAll(): Flow<List<RoadmapPersonEntity>>

    @Query("SELECT * FROM roadmap_people WHERE roadmapId = :roadmapId ORDER BY addedAt ASC")
    fun observeForRoadmap(roadmapId: Long): Flow<List<RoadmapPersonEntity>>

    @Query("SELECT * FROM roadmap_people WHERE personId = :personId ORDER BY addedAt ASC")
    fun observeForPerson(personId: Long): Flow<List<RoadmapPersonEntity>>

    @Query("SELECT roadmapId FROM roadmap_people WHERE personId = :personId")
    suspend fun roadmapIdsOf(personId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(link: RoadmapPersonEntity)

    @Query("DELETE FROM roadmap_people WHERE roadmapId = :roadmapId AND personId = :personId")
    suspend fun remove(roadmapId: Long, personId: Long)

    @Query("DELETE FROM roadmap_people WHERE roadmapId = :roadmapId")
    suspend fun clearForRoadmap(roadmapId: Long)
}
