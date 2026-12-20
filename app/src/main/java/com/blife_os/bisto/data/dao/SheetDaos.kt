package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SheetDao {

    @Query("SELECT * FROM sheets ORDER BY position ASC, updatedAt DESC")
    fun observeAll(): Flow<List<SheetEntity>>

    @Query("SELECT * FROM sheets WHERE id = :id")
    fun observeById(id: Long): Flow<SheetEntity?>

    @Query("SELECT * FROM sheets WHERE id = :id")
    suspend fun byId(id: Long): SheetEntity?

    @Query("SELECT * FROM sheets ORDER BY id ASC")
    suspend fun listAll(): List<SheetEntity>

    @Query("SELECT * FROM sheets WHERE title LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<SheetEntity>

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

    @Insert
    suspend fun insert(row: SheetRowEntity): Long

    @Update
    suspend fun update(row: SheetRowEntity)

    @Delete
    suspend fun delete(row: SheetRowEntity)

    @Query("DELETE FROM sheet_rows WHERE sheetId = :sheetId")
    suspend fun deleteForSheet(sheetId: Long)
}
