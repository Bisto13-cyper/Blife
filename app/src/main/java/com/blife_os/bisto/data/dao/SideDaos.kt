package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.DebtEntity
import com.blife_os.bisto.data.entity.ImportantCardEntity
import com.blife_os.bisto.data.entity.MemCardEntity
import com.blife_os.bisto.data.entity.MemGroupEntity
import com.blife_os.bisto.data.entity.RankGroupEntity
import com.blife_os.bisto.data.entity.RankRowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemGroupDao {
    @Query("SELECT * FROM mem_groups ORDER BY position ASC, createdAt ASC")
    fun observeAll(): Flow<List<MemGroupEntity>>

    @Query("SELECT * FROM mem_groups ORDER BY id ASC")
    suspend fun listAll(): List<MemGroupEntity>

    @Insert
    suspend fun insert(group: MemGroupEntity): Long

    @Update
    suspend fun update(group: MemGroupEntity)

    @Delete
    suspend fun delete(group: MemGroupEntity)
}

@Dao
interface MemCardDao {
    @Query("SELECT * FROM mem_cards ORDER BY groupId ASC, position ASC, id ASC")
    fun observeAll(): Flow<List<MemCardEntity>>

    @Query("SELECT * FROM mem_cards ORDER BY id ASC")
    suspend fun listAll(): List<MemCardEntity>

    @Query("SELECT * FROM mem_cards WHERE groupId = :groupId ORDER BY position ASC, id ASC")
    suspend fun forGroup(groupId: Long): List<MemCardEntity>

    @Insert
    suspend fun insert(card: MemCardEntity): Long

    @Update
    suspend fun update(card: MemCardEntity)

    @Delete
    suspend fun delete(card: MemCardEntity)

    @Query("DELETE FROM mem_cards WHERE groupId = :groupId")
    suspend fun deleteForGroup(groupId: Long)
}

@Dao
interface RankGroupDao {
    @Query("SELECT * FROM rank_groups ORDER BY position ASC, createdAt ASC")
    fun observeAll(): Flow<List<RankGroupEntity>>

    @Query("SELECT * FROM rank_groups ORDER BY id ASC")
    suspend fun listAll(): List<RankGroupEntity>

    @Insert
    suspend fun insert(group: RankGroupEntity): Long

    @Update
    suspend fun update(group: RankGroupEntity)

    @Delete
    suspend fun delete(group: RankGroupEntity)
}

@Dao
interface RankRowDao {
    @Query("SELECT * FROM rank_rows ORDER BY groupId ASC, position ASC, id ASC")
    fun observeAll(): Flow<List<RankRowEntity>>

    @Query("SELECT * FROM rank_rows ORDER BY id ASC")
    suspend fun listAll(): List<RankRowEntity>

    @Query("SELECT * FROM rank_rows WHERE groupId = :groupId ORDER BY position ASC, id ASC")
    suspend fun forGroup(groupId: Long): List<RankRowEntity>

    @Insert
    suspend fun insert(row: RankRowEntity): Long

    @Update
    suspend fun update(row: RankRowEntity)

    @Delete
    suspend fun delete(row: RankRowEntity)

    @Query("DELETE FROM rank_rows WHERE groupId = :groupId")
    suspend fun deleteForGroup(groupId: Long)
}

@Dao
interface ImportantCardDao {
    @Query("SELECT * FROM important_cards ORDER BY weight DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ImportantCardEntity>>

    @Query("SELECT * FROM important_cards ORDER BY id ASC")
    suspend fun listAll(): List<ImportantCardEntity>

    @Insert
    suspend fun insert(card: ImportantCardEntity): Long

    @Update
    suspend fun update(card: ImportantCardEntity)

    @Delete
    suspend fun delete(card: ImportantCardEntity)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY settled ASC, date DESC, id DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun listAll(): List<DebtEntity>

    @Insert
    suspend fun insert(debt: DebtEntity): Long

    @Update
    suspend fun update(debt: DebtEntity)

    @Delete
    suspend fun delete(debt: DebtEntity)
}
