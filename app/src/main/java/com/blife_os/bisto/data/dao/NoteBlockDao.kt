package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.NoteBlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteBlockDao {

    @Query("SELECT * FROM note_blocks WHERE pageId = :pageId ORDER BY position ASC, id ASC")
    fun observeFor(pageId: Long): Flow<List<NoteBlockEntity>>

    @Query("SELECT * FROM note_blocks WHERE pageId = :pageId ORDER BY position ASC, id ASC")
    suspend fun forPage(pageId: Long): List<NoteBlockEntity>

    @Query("SELECT * FROM note_blocks WHERE id = :id")
    suspend fun byId(id: String): NoteBlockEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM note_blocks WHERE pageId = :pageId")
    suspend fun lastPosition(pageId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(block: NoteBlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(blocks: List<NoteBlockEntity>)

    @Update
    suspend fun update(block: NoteBlockEntity)

    @Delete
    suspend fun delete(block: NoteBlockEntity)

    @Query("UPDATE note_blocks SET content = :content WHERE id = :id")
    suspend fun setContent(id: String, content: String)

    @Query("UPDATE note_blocks SET data = :data WHERE id = :id")
    suspend fun setData(id: String, data: String)

    @Query("UPDATE note_blocks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("DELETE FROM note_blocks WHERE pageId = :pageId")
    suspend fun deleteForPage(pageId: Long)

    @Query("SELECT * FROM note_blocks WHERE pageId IN (:pageIds) ORDER BY pageId ASC, position ASC, id ASC")
    suspend fun forPages(pageIds: List<Long>): List<NoteBlockEntity>

    @Query("DELETE FROM note_blocks WHERE pageId IN (:pageIds)")
    suspend fun deleteForPages(pageIds: List<Long>)

    @Query("DELETE FROM note_blocks WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Kind follows content: a paragraph turned into a heading/image must render as one. */
    @Query("UPDATE note_blocks SET content = :content, kind = :kind WHERE id = :id")
    suspend fun setContentAndKind(id: String, content: String, kind: String)
}
