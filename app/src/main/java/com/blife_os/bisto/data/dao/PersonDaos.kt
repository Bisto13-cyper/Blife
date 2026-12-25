package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.PersonTagEntity
import com.blife_os.bisto.data.entity.PersonTagRow
import com.blife_os.bisto.data.entity.RelationTagEntity
import kotlinx.coroutines.flow.Flow

/** The relationship tags he keeps, and which people carry them. */
@Dao
interface RelationTagDao {

    @Query("SELECT * FROM relation_tags ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<RelationTagEntity>>

    @Query("SELECT * FROM relation_tags ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun listAll(): List<RelationTagEntity>

    @Query("SELECT COUNT(*) FROM relation_tags")
    suspend fun count(): Int

    @Insert
    suspend fun insert(tag: RelationTagEntity): Long

    @Update
    suspend fun update(tag: RelationTagEntity)

    @Delete
    suspend fun delete(tag: RelationTagEntity)

    @Query("DELETE FROM relation_tags WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PersonTagDao {

    /** Every pair, with the tag's name and colour, so a list of people draws its tags in one pass. */
    @Query(
        "SELECT p.personId AS personId, t.id AS tagId, t.name AS name, t.colour AS colour, " +
            "t.sortOrder AS sortOrder FROM person_tags p " +
            "INNER JOIN relation_tags t ON t.id = p.tagId " +
            "ORDER BY t.sortOrder ASC, t.name COLLATE NOCASE ASC"
    )
    fun observeAll(): Flow<List<PersonTagRow>>

    @Query(
        "SELECT p.personId AS personId, t.id AS tagId, t.name AS name, t.colour AS colour, " +
            "t.sortOrder AS sortOrder FROM person_tags p " +
            "INNER JOIN relation_tags t ON t.id = p.tagId " +
            "WHERE p.personId = :personId ORDER BY t.sortOrder ASC, t.name COLLATE NOCASE ASC"
    )
    fun observeForPerson(personId: Long): Flow<List<PersonTagRow>>

    @Query(
        "SELECT t.* FROM relation_tags t INNER JOIN person_tags p ON p.tagId = t.id " +
            "WHERE p.personId = :personId ORDER BY t.sortOrder ASC, t.name COLLATE NOCASE ASC"
    )
    suspend fun tagsOf(personId: Long): List<RelationTagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(link: PersonTagEntity)

    @Query("DELETE FROM person_tags WHERE personId = :personId AND tagId = :tagId")
    suspend fun remove(personId: Long, tagId: Long)

    @Query("DELETE FROM person_tags WHERE personId = :personId")
    suspend fun clearForPerson(personId: Long)

    @Query("DELETE FROM person_tags WHERE tagId = :tagId")
    suspend fun clearForTag(tagId: Long)

    @Query("SELECT COUNT(*) FROM person_tags WHERE tagId = :tagId")
    suspend fun countForTag(tagId: Long): Int
}
