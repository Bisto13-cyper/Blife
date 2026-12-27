package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import kotlinx.coroutines.flow.Flow

/**
 * Note groups and idea groups share this table; every query that lists groups is scoped by
 * `ownerKind` so a note group can never surface in the Ideas tab or the other way round.
 * Tree rules (cycle-safe moves, delete-moves-children-up) live in DocumentGroupRepository.
 */
@Dao
interface DocumentGroupDao {

    @Query(
        "SELECT * FROM document_groups WHERE ownerKind = :ownerKind " +
            "ORDER BY parentId ASC, position ASC, id ASC"
    )
    fun observeByOwner(ownerKind: String): Flow<List<DocumentGroupEntity>>

    @Query("SELECT * FROM document_groups ORDER BY ownerKind ASC, parentId ASC, position ASC, id ASC")
    fun observeAll(): Flow<List<DocumentGroupEntity>>

    @Query(
        "SELECT * FROM document_groups WHERE ownerKind = :ownerKind " +
            "ORDER BY parentId ASC, position ASC, id ASC"
    )
    suspend fun listByOwner(ownerKind: String): List<DocumentGroupEntity>

    @Query("SELECT * FROM document_groups ORDER BY id ASC")
    suspend fun listAll(): List<DocumentGroupEntity>

    @Query("SELECT * FROM document_groups WHERE id = :id")
    suspend fun byId(id: Long): DocumentGroupEntity?

    /** The subgroups sitting directly inside one group (parentId 0 = the shelf itself). */
    @Query(
        "SELECT * FROM document_groups WHERE ownerKind = :ownerKind AND parentId = :parentId " +
            "ORDER BY position ASC, id ASC"
    )
    suspend fun children(ownerKind: String, parentId: Long): List<DocumentGroupEntity>

    @Query(
        "SELECT * FROM document_groups WHERE ownerKind = :ownerKind AND parentId = :parentId " +
            "ORDER BY position ASC, id ASC"
    )
    fun observeChildren(ownerKind: String, parentId: Long): Flow<List<DocumentGroupEntity>>

    /** Highest sibling position under a parent, or null when the parent has no subgroups yet. */
    @Query(
        "SELECT MAX(position) FROM document_groups WHERE ownerKind = :ownerKind AND parentId = :parentId"
    )
    suspend fun maxPosition(ownerKind: String, parentId: Long): Int?

    @Insert
    suspend fun insert(group: DocumentGroupEntity): Long

    @Update
    suspend fun update(group: DocumentGroupEntity)

    @Delete
    suspend fun delete(group: DocumentGroupEntity)

    @Query("DELETE FROM document_groups WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE document_groups SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE document_groups SET icon = :icon, colour = :colour WHERE id = :id")
    suspend fun setAppearance(id: Long, icon: String, colour: String)

    @Query("UPDATE document_groups SET parentId = :parentId, position = :position WHERE id = :id")
    suspend fun setParent(id: Long, parentId: Long, position: Int)

    @Query("UPDATE document_groups SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    /** Moves the subgroups of one group up to another parent, used when a group is removed. */
    @Query("UPDATE document_groups SET parentId = :to WHERE parentId = :from")
    suspend fun moveChildren(from: Long, to: Long)
}
