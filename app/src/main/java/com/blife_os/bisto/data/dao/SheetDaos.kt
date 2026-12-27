package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetGroupEntity
import com.blife_os.bisto.data.entity.SheetModelEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.data.entity.SheetViewEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SheetDao {

    @Query("SELECT * FROM sheets ORDER BY position ASC, updatedAt DESC")
    fun observeAll(): Flow<List<SheetEntity>>

    @Query("SELECT * FROM sheets WHERE id = :id")
    fun observeById(id: Long): Flow<SheetEntity?>

    @Query("SELECT * FROM sheets WHERE id = :id")
    suspend fun byId(id: Long): SheetEntity?

    @Query("SELECT * FROM sheets WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): SheetEntity?

    @Query("SELECT * FROM sheets WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<SheetEntity?>

    @Query("SELECT * FROM sheets ORDER BY id ASC")
    suspend fun listAll(): List<SheetEntity>

    @Query("SELECT * FROM sheets WHERE title LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<SheetEntity>

    /**
     * Everything a sheet holds, not only its title: the note, the column names and every cell, so
     * a search for a mark or a word finds the sheet it is in.
     */
    @Query(
        "SELECT DISTINCT s.* FROM sheets s LEFT JOIN sheet_rows r ON r.sheetId = s.id " +
            "WHERE s.title LIKE '%' || :query || '%' OR s.note LIKE '%' || :query || '%' " +
            "OR s.columnsJson LIKE '%' || :query || '%' OR r.cellsJson LIKE '%' || :query || '%' " +
            "ORDER BY s.position ASC, s.updatedAt DESC LIMIT 60"
    )
    suspend fun searchDeep(query: String): List<SheetEntity>

    @Insert
    suspend fun insert(sheet: SheetEntity): Long

    @Update
    suspend fun update(sheet: SheetEntity)

    @Delete
    suspend fun delete(sheet: SheetEntity)
}

@Dao
interface SheetRowDao {

    @Query("SELECT * FROM sheet_rows WHERE sheetId = :sheetId ORDER BY position ASC, id ASC")
    fun observeForSheet(sheetId: Long): Flow<List<SheetRowEntity>>

    @Query("SELECT * FROM sheet_rows WHERE sheetId = :sheetId ORDER BY position ASC, id ASC")
    suspend fun forSheet(sheetId: Long): List<SheetRowEntity>

    @Query("SELECT * FROM sheet_rows ORDER BY id ASC")
    suspend fun listAll(): List<SheetRowEntity>

    @Query("SELECT * FROM sheet_rows WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): SheetRowEntity?

    @Query("SELECT * FROM sheet_rows WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<SheetRowEntity?>

    @Insert
    suspend fun insert(row: SheetRowEntity): Long

    @Insert
    suspend fun insertAll(rows: List<SheetRowEntity>)

    @Update
    suspend fun updateAll(rows: List<SheetRowEntity>)

    @Query("DELETE FROM sheet_rows WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Puts rows back as they were, whether they still exist or were deleted. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restore(rows: List<SheetRowEntity>)

    @Update
    suspend fun update(row: SheetRowEntity)

    @Delete
    suspend fun delete(row: SheetRowEntity)

    @Query("DELETE FROM sheet_rows WHERE sheetId = :sheetId")
    suspend fun deleteForSheet(sheetId: Long)
}

@Dao
interface SheetModelDao {

    @Query("SELECT * FROM sheet_models ORDER BY createdAt ASC, id ASC")
    fun observeAll(): Flow<List<SheetModelEntity>>

    @Query("SELECT * FROM sheet_models ORDER BY createdAt ASC, id ASC")
    suspend fun listAll(): List<SheetModelEntity>

    @Query("SELECT * FROM sheet_models WHERE name = :name LIMIT 1")
    suspend fun byName(name: String): SheetModelEntity?

    @Query("SELECT * FROM sheet_models WHERE id = :id")
    suspend fun byId(id: Long): SheetModelEntity?

    @Query("SELECT * FROM sheet_models WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): SheetModelEntity?

    @Query("SELECT * FROM sheet_models WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<SheetModelEntity?>

    @Insert
    suspend fun insert(model: SheetModelEntity): Long

    @Update
    suspend fun update(model: SheetModelEntity)

    @Delete
    suspend fun delete(model: SheetModelEntity)
}

@Dao
interface SheetGroupDao {

    @Query("SELECT * FROM sheet_groups ORDER BY position ASC, id ASC")
    fun observeAll(): Flow<List<SheetGroupEntity>>

    @Query("SELECT * FROM sheet_groups ORDER BY position ASC, id ASC")
    suspend fun listAll(): List<SheetGroupEntity>

    @Insert
    suspend fun insert(group: SheetGroupEntity): Long

    @Update
    suspend fun update(group: SheetGroupEntity)

    @Delete
    suspend fun delete(group: SheetGroupEntity)

    @Query("UPDATE sheets SET groupId = 0 WHERE groupId = :groupId")
    suspend fun ungroup(groupId: Long)

    /** Moves the sheets of one group into another, used when a group is removed. */
    @Query("UPDATE sheets SET groupId = :to WHERE groupId = :from")
    suspend fun moveSheets(from: Long, to: Long)

    /** Moves the groups that sit inside one group up to another, so no branch is lost. */
    @Query("UPDATE sheet_groups SET parentId = :to WHERE parentId = :from")
    suspend fun moveChildren(from: Long, to: Long)
}


@Dao
interface SheetViewDao {

    @Query("SELECT * FROM sheet_views WHERE sheetId = :sheetId ORDER BY position ASC, id ASC")
    fun observeForSheet(sheetId: Long): Flow<List<SheetViewEntity>>

    @Query("SELECT * FROM sheet_views WHERE sheetId = :sheetId ORDER BY position ASC, id ASC")
    suspend fun forSheet(sheetId: Long): List<SheetViewEntity>

    @Query("SELECT * FROM sheet_views ORDER BY id ASC")
    suspend fun listAll(): List<SheetViewEntity>

    @Insert
    suspend fun insert(view: SheetViewEntity): Long

    @Insert
    suspend fun insertAll(views: List<SheetViewEntity>)

    @Update
    suspend fun update(view: SheetViewEntity)

    @Delete
    suspend fun delete(view: SheetViewEntity)

    @Query("DELETE FROM sheet_views WHERE sheetId = :sheetId")
    suspend fun deleteForSheet(sheetId: Long)
}
