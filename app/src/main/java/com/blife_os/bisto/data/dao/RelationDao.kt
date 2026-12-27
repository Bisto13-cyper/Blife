package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.blife_os.bisto.data.entity.RelationEntity
import kotlinx.coroutines.flow.Flow

/**
 * The one relations table (Phase 7). Both directions are indexed, so related
 * items for an entity are two index lookups, never a scan; Room Flow
 * invalidation is scoped to this table, so link changes re-render only the
 * sections observing them.
 */
@Dao
interface RelationDao {

    @Query(
        "SELECT * FROM relations WHERE " +
            "(sourceKind = :kind AND sourceStableId = :stableId) OR " +
            "(targetKind = :kind AND targetStableId = :stableId) " +
            "ORDER BY createdAt ASC, id ASC"
    )
    fun observeFor(kind: String, stableId: String): Flow<List<RelationEntity>>

    @Query(
        "SELECT * FROM relations WHERE " +
            "(sourceKind = :kind AND sourceStableId = :stableId) OR " +
            "(targetKind = :kind AND targetStableId = :stableId) " +
            "ORDER BY createdAt ASC, id ASC"
    )
    suspend fun forEntity(kind: String, stableId: String): List<RelationEntity>

    @Query("SELECT * FROM relations ORDER BY id ASC")
    suspend fun listAll(): List<RelationEntity>

    @Query("SELECT * FROM relations ORDER BY createdAt ASC, id ASC")
    fun observeAll(): Flow<List<RelationEntity>>

    /** IGNORE: the unique constraint is the last line against a double link. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(relation: RelationEntity): Long

    /** Idea -> note MOVE: links follow the document to its new identity. */
    @Query(
        "UPDATE relations SET sourceKind = :toKind, sourceStableId = :toId " +
            "WHERE sourceKind = :fromKind AND sourceStableId = :fromId"
    )
    suspend fun repointSource(fromKind: String, fromId: String, toKind: String, toId: String)

    @Query(
        "UPDATE relations SET targetKind = :toKind, targetStableId = :toId " +
            "WHERE targetKind = :fromKind AND targetStableId = :fromId"
    )
    suspend fun repointTarget(fromKind: String, fromId: String, toKind: String, toId: String)

    @Query(
        "DELETE FROM relations WHERE relationType = :type AND (" +
            "(sourceKind = :aKind AND sourceStableId = :aId AND " +
            " targetKind = :bKind AND targetStableId = :bId) OR " +
            "(sourceKind = :bKind AND sourceStableId = :bId AND " +
            " targetKind = :aKind AND targetStableId = :aId))"
    )
    suspend fun deleteBetween(
        aKind: String, aId: String, bKind: String, bId: String, type: String
    )

    /** Owner default on entity delete: its links go with it, same transaction. */
    @Query(
        "DELETE FROM relations WHERE " +
            "(sourceKind = :kind AND sourceStableId = :stableId) OR " +
            "(targetKind = :kind AND targetStableId = :stableId)"
    )
    suspend fun deleteForEntity(kind: String, stableId: String)

    @Query("DELETE FROM relations")
    suspend fun deleteAll()
}
