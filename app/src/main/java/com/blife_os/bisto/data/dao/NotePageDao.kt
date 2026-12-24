package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.NotePageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotePageDao {

    @Query("SELECT * FROM note_pages WHERE ownerId = :ownerId AND ownerKind = :kind ORDER BY position ASC, id ASC")
    fun observeFor(ownerId: Long, kind: String): Flow<List<NotePageEntity>>

    @Query("SELECT * FROM note_pages WHERE ownerId = :ownerId AND ownerKind = :kind ORDER BY position ASC, id ASC")
    suspend fun forOwner(ownerId: Long, kind: String): List<NotePageEntity>

    @Query("SELECT * FROM note_pages WHERE id = :id")
    suspend fun byId(id: Long): NotePageEntity?

    @Insert
    suspend fun insert(page: NotePageEntity): Long

    @Insert
    suspend fun insertAll(pages: List<NotePageEntity>)

    @Update
    suspend fun update(page: NotePageEntity)

    @Delete
    suspend fun delete(page: NotePageEntity)

    @Query("DELETE FROM note_pages WHERE ownerId = :ownerId AND ownerKind = :kind")
    suspend fun deleteFor(ownerId: Long, kind: String)

    @Query("UPDATE note_pages SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)
}
