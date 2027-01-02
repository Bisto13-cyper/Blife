package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.blife_os.bisto.data.entity.AchievementEntity
import com.blife_os.bisto.data.entity.BudgetEntity
import com.blife_os.bisto.data.entity.ExpenseEntity
import com.blife_os.bisto.data.entity.PotEntity
import com.blife_os.bisto.data.entity.SleepLogEntity
import com.blife_os.bisto.data.entity.TimeEntryEntity
import com.blife_os.bisto.data.entity.VaultEntryEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface SleepLogDao {

    @Query("SELECT * FROM sleep_logs WHERE date BETWEEN :start AND :end ORDER BY date DESC")
    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<SleepLogEntity>>

    @Query("SELECT * FROM sleep_logs ORDER BY date DESC LIMIT 1")
    suspend fun latest(): SleepLogEntity?

    @Query("SELECT * FROM sleep_logs WHERE date BETWEEN :start AND :end ORDER BY date DESC")
    suspend fun listBetween(start: LocalDate, end: LocalDate): List<SleepLogEntity>

    @Insert
    suspend fun insert(log: SleepLogEntity): Long

    @Update
    suspend fun update(log: SleepLogEntity)

    @Delete
    suspend fun delete(log: SleepLogEntity)
}

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses WHERE date BETWEEN :start AND :end ORDER BY date DESC, id DESC")
    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<ExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM expenses WHERE date BETWEEN :start AND :end")
    suspend fun totalBetween(start: LocalDate, end: LocalDate): Long

    @Query("SELECT * FROM expenses WHERE date BETWEEN :start AND :end ORDER BY date DESC, id DESC")
    suspend fun listBetween(start: LocalDate, end: LocalDate): List<ExpenseEntity>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM expenses WHERE potId = :potId AND date BETWEEN :start AND :end")
    suspend fun totalForPot(potId: Long, start: LocalDate, end: LocalDate): Long

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Delete
    suspend fun delete(expense: ExpenseEntity)
}

@Dao
interface PotDao {

    @Query("SELECT * FROM pots WHERE month = :month ORDER BY sortOrder ASC, id ASC")
    fun observeForMonth(month: String): Flow<List<PotEntity>>

    @Query("SELECT * FROM pots WHERE month = :month ORDER BY sortOrder ASC, id ASC")
    suspend fun listForMonth(month: String): List<PotEntity>

    @Insert
    suspend fun insert(pot: PotEntity): Long

    @Update
    suspend fun update(pot: PotEntity)

    @Delete
    suspend fun delete(pot: PotEntity)
}

@Dao
interface BudgetDao {

    @Query("SELECT * FROM budgets WHERE month = :month")
    fun observeMonth(month: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets WHERE month = :month")
    suspend fun byMonth(month: String): BudgetEntity?

    @Upsert
    suspend fun upsert(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE month = :month")
    suspend fun deleteMonth(month: String)
}

@Dao
interface TimeEntryDao {

    @Query("SELECT * FROM time_entries WHERE date BETWEEN :start AND :end ORDER BY startedAt DESC")
    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<TimeEntryEntity>>

    @Query("SELECT * FROM time_entries WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeRunning(): Flow<TimeEntryEntity?>

    @Query("SELECT * FROM time_entries WHERE projectId = :projectId ORDER BY startedAt DESC")
    fun observeForProject(projectId: Long): Flow<List<TimeEntryEntity>>

    @Query("SELECT * FROM time_entries WHERE date BETWEEN :from AND :to ORDER BY startedAt DESC")
    suspend fun listBetween(from: LocalDate, to: LocalDate): List<TimeEntryEntity>

    @Query("SELECT * FROM time_entries ORDER BY id ASC")
    suspend fun listAll(): List<TimeEntryEntity>

    @Query("SELECT * FROM time_entries WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun running(): TimeEntryEntity?

    @Insert
    suspend fun insert(entry: TimeEntryEntity): Long

    @Update
    suspend fun update(entry: TimeEntryEntity)

    @Query("UPDATE time_entries SET endedAt = :endedAt WHERE id = :id")
    suspend fun stop(id: Long, endedAt: Long)

    @Delete
    suspend fun delete(entry: TimeEntryEntity)
}

@Dao
interface AchievementDao {

    @Query("SELECT * FROM achievements ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE title LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<AchievementEntity>

    @Query("SELECT * FROM achievements ORDER BY date DESC, id DESC")
    suspend fun listAll(): List<AchievementEntity>

    @Insert
    suspend fun insert(achievement: AchievementEntity): Long

    @Update
    suspend fun update(achievement: AchievementEntity)

    @Delete
    suspend fun delete(achievement: AchievementEntity)
}

@Dao
interface VaultEntryDao {

    @Query("SELECT * FROM vault_entries ORDER BY title ASC")
    fun observeAll(): Flow<List<VaultEntryEntity>>

    @Query("SELECT * FROM vault_entries ORDER BY title ASC")
    suspend fun observeAllOnce(): List<VaultEntryEntity>

    @Query("SELECT * FROM vault_entries WHERE id = :id")
    suspend fun byId(id: Long): VaultEntryEntity?

    @Insert
    suspend fun insert(entry: VaultEntryEntity): Long

    @Update
    suspend fun update(entry: VaultEntryEntity)

    @Delete
    suspend fun delete(entry: VaultEntryEntity)
}
