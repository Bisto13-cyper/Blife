package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.entity.ChecklistItemEntity
import com.blife_os.bisto.data.entity.CycleStateEntity
import com.blife_os.bisto.data.entity.CycleStepTaskEntity
import com.blife_os.bisto.data.entity.HabitEntity
import com.blife_os.bisto.data.entity.RecurrenceRuleEntity
import com.blife_os.bisto.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** A day and how many tasks were completed on it, for the heatmap. */
data class DayCountRow(val date: LocalDate, val total: Int)

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE date = :date ORDER BY sortOrder ASC, id ASC")
    fun observeForDate(date: LocalDate): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE date < :today AND status = :status ORDER BY date ASC, id ASC")
    fun observeOverdue(today: LocalDate, status: TaskStatus): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE date = :date AND kind = :kind ORDER BY sortOrder ASC, id ASC")
    fun observeByKindAndDate(date: LocalDate, kind: TaskKind): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeById(id: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun byId(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE date <= :day AND status = :status ORDER BY date ASC, id ASC")
    suspend fun unfinishedUpTo(day: LocalDate, status: TaskStatus): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE ruleId = :ruleId AND date = :date ORDER BY sortOrder ASC, id ASC")
    suspend fun forRuleOnDate(ruleId: Long, date: LocalDate): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE date = :date ORDER BY sortOrder ASC, id ASC")
    suspend fun listForDate(date: LocalDate): List<TaskEntity>

    @Query("SELECT * FROM tasks ORDER BY date ASC, id ASC")
    suspend fun listAll(): List<TaskEntity>

    @Query("SELECT date AS date, COUNT(*) AS total FROM tasks WHERE status = :status AND date >= :from GROUP BY date ORDER BY date ASC")
    suspend fun countsPerDay(status: TaskStatus, from: LocalDate): List<DayCountRow>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = :status AND rolloverCount > 0 AND date BETWEEN :from AND :to")
    suspend fun rolledBetween(status: TaskStatus, from: LocalDate, to: LocalDate): Int

    @Query("SELECT DISTINCT date FROM tasks WHERE ruleId = :ruleId AND status = :status ORDER BY date ASC")
    suspend fun completedDatesForRule(ruleId: Long, status: TaskStatus): List<LocalDate>

    @Query("SELECT * FROM tasks WHERE projectId = :projectId ORDER BY date DESC")
    fun observeForProject(projectId: Long): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' " +
            "ORDER BY date DESC, id DESC LIMIT 50"
    )
    suspend fun search(query: String): List<TaskEntity>

    @Query(
        "SELECT * FROM tasks WHERE reminderAt IS NOT NULL AND reminderFired = 0 AND status = :status " +
            "AND reminderAt BETWEEN :from AND :to ORDER BY reminderAt ASC"
    )
    suspend fun dueReminders(from: Long, to: Long, status: TaskStatus): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE status = :status AND rolloverCount >= :threshold ORDER BY rolloverCount DESC, date ASC")
    fun observeWhyNotToday(status: TaskStatus, threshold: Int): Flow<List<TaskEntity>>

    @Query("SELECT COUNT(*) FROM tasks WHERE projectId = :projectId AND status = :status")
    fun observeDoneCount(projectId: Long, status: TaskStatus): Flow<Int>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: Long, status: TaskStatus, now: Long)

    @Query("UPDATE tasks SET date = :date, rolloverCount = :count, updatedAt = :now WHERE id = :id")
    suspend fun moveTo(id: Long, date: LocalDate, count: Int, now: Long)

    @Query("UPDATE tasks SET status = :status, rolloverCount = :count, updatedAt = :now WHERE id = :id")
    suspend fun markMissed(id: Long, status: TaskStatus, count: Int, now: Long)

    @Query("UPDATE tasks SET pinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    @Query("UPDATE tasks SET reminderFired = 1 WHERE id = :id")
    suspend fun markReminderFired(id: Long)
}

@Dao
interface ChecklistItemDao {

    @Query("SELECT * FROM checklist_items WHERE taskId = :taskId ORDER BY position ASC, id ASC")
    fun observeForTask(taskId: Long): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_items WHERE taskId = :taskId ORDER BY position ASC, id ASC")
    suspend fun forTask(taskId: Long): List<ChecklistItemEntity>

    @Insert
    suspend fun insert(item: ChecklistItemEntity): Long

    @Update
    suspend fun update(item: ChecklistItemEntity)

    @Delete
    suspend fun delete(item: ChecklistItemEntity)

    @Query("DELETE FROM checklist_items WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: Long)
}

@Dao
interface HabitDao {

    @Query("SELECT * FROM habits WHERE active = 1 ORDER BY title ASC")
    fun observeActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun byId(id: Long): HabitEntity?

    @Query("SELECT * FROM habits WHERE active = 1 ORDER BY title ASC")
    suspend fun activeHabits(): List<HabitEntity>

    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Delete
    suspend fun delete(habit: HabitEntity)
}

@Dao
interface RecurrenceRuleDao {

    @Query("SELECT * FROM recurrence_rules ORDER BY title ASC")
    fun observeAll(): Flow<List<RecurrenceRuleEntity>>

    @Query("SELECT * FROM recurrence_rules WHERE active = 1")
    suspend fun activeRules(): List<RecurrenceRuleEntity>

    @Query("SELECT * FROM recurrence_rules")
    suspend fun allRules(): List<RecurrenceRuleEntity>

    @Query("SELECT * FROM recurrence_rules WHERE id = :id")
    suspend fun byId(id: Long): RecurrenceRuleEntity?

    @Insert
    suspend fun insert(rule: RecurrenceRuleEntity): Long

    @Update
    suspend fun update(rule: RecurrenceRuleEntity)

    @Delete
    suspend fun delete(rule: RecurrenceRuleEntity)
}

@Dao
interface CycleStepTaskDao {

    @Query("SELECT * FROM cycle_step_tasks WHERE ruleId = :ruleId ORDER BY stepIndex ASC, position ASC")
    suspend fun forRule(ruleId: Long): List<CycleStepTaskEntity>

    @Insert
    suspend fun insert(item: CycleStepTaskEntity): Long

    @Query("DELETE FROM cycle_step_tasks WHERE ruleId = :ruleId")
    suspend fun deleteForRule(ruleId: Long)
}

@Dao
interface CycleStateDao {

    @Query("SELECT * FROM cycle_states WHERE ruleId = :ruleId")
    suspend fun byRule(ruleId: Long): CycleStateEntity?

    @Upsert
    suspend fun upsert(state: CycleStateEntity)

    @Query("DELETE FROM cycle_states WHERE ruleId = :ruleId")
    suspend fun deleteForRule(ruleId: Long)
}
