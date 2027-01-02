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

    @Query("SELECT * FROM note_pages WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): NotePageEntity?

    @Query("SELECT * FROM note_pages WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<NotePageEntity?>

    @Query("SELECT * FROM note_pages ORDER BY id ASC")
    suspend fun listAll(): List<NotePageEntity>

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

    /** Derived-copy write only: appearance overrides on the row are never touched by a text sync. */
    @Query("UPDATE note_pages SET text = :text WHERE id = :id")
    suspend fun setText(id: Long, text: String)

    @Query("UPDATE note_pages SET paper = :paper WHERE id = :id")
    suspend fun setPaper(id: Long, paper: String?)

    @Query("UPDATE note_pages SET background = :background WHERE id = :id")
    suspend fun setBackground(id: Long, background: String?)

    @Query("UPDATE note_pages SET ink = :ink WHERE id = :id")
    suspend fun setInk(id: Long, ink: String?)

    @Query("UPDATE note_pages SET fontSp = :fontSp WHERE id = :id")
    suspend fun setFontSp(id: Long, fontSp: Float?)

    @Query("UPDATE note_pages SET font = :font WHERE id = :id")
    suspend fun setFont(id: Long, font: String?)

    @Query("UPDATE note_pages SET marginColor = :marginColor WHERE id = :id")
    suspend fun setMarginColor(id: Long, marginColor: String?)

    @Query("UPDATE note_pages SET backgroundImage = :backgroundImage WHERE id = :id")
    suspend fun setBackgroundImage(id: Long, backgroundImage: String?)

    @Query("UPDATE note_pages SET alignment = :alignment WHERE id = :id")
    suspend fun setAlignment(id: Long, alignment: String?)

    @Query("UPDATE note_pages SET lineSpacing = :lineSpacing WHERE id = :id")
    suspend fun setLineSpacing(id: Long, lineSpacing: Float?)

    @Query("UPDATE note_pages SET headingScale = :headingScale WHERE id = :id")
    suspend fun setHeadingScale(id: Long, headingScale: Float?)

    @Query("UPDATE note_pages SET accentColor = :accentColor WHERE id = :id")
    suspend fun setAccentColor(id: Long, accentColor: String?)

    /** Every page of one owner kind, for the Storage category's real numbers. */
    @Query("SELECT COUNT(*) FROM note_pages WHERE ownerKind = :kind")
    suspend fun countForKind(kind: String): Int

    @Query("SELECT COALESCE(SUM(LENGTH(text)), 0) FROM note_pages WHERE ownerKind = :kind")
    suspend fun textBytesForKind(kind: String): Long

    /** Rename only: identity, position, content and appearance are never touched. */
    @Query("UPDATE note_pages SET title = :title WHERE id = :id")
    suspend fun setTitle(id: Long, title: String)

    /** Every other page's text, for deciding whether an image file is still referenced. */
    @Query("SELECT text FROM note_pages WHERE NOT (ownerId = :ownerId AND ownerKind = :kind)")
    suspend fun textsExceptOwner(ownerId: Long, kind: String): List<String>

    @Query("SELECT text FROM note_pages WHERE id != :pageId")
    suspend fun textsExceptPage(pageId: Long): List<String>
}
