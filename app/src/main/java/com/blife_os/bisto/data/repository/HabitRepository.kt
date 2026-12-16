package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.DailyReviewBuilder
import com.blife_os.bisto.core.DailyReviewSummary
import com.blife_os.bisto.core.HabitStreak
import com.blife_os.bisto.core.ReviewTask
import com.blife_os.bisto.core.StreakResult
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.HabitEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.data.specToRule
import com.blife_os.bisto.data.toSpec
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class HabitView(
    val habit: HabitEntity,
    val streak: StreakResult,
    val doneToday: Boolean
)

/**
 * Habits are their own row (for the settings) and they also produce tasks through their rule, so the
 * Today screen and the habits screen never disagree: both read the same task rows.
 */
class HabitRepository(private val db: BlifeDatabase) {

    private val habits = db.habitDao()
    private val rules = db.recurrenceRuleDao()
    private val tasks = db.taskDao()

    fun observeHabits(): Flow<List<HabitEntity>> = habits.observeActive()

    suspend fun create(title: String, spec: RecurrenceSpec): Long = db.withTransaction {
        val ruleId = rules.insert(
            specToRule(spec = spec, title = title.trim(), kind = TaskKind.HABIT, active = true)
        )
        habits.insert(HabitEntity(title = title.trim(), ruleId = ruleId))
    }

    suspend fun delete(habit: HabitEntity) = db.withTransaction {
        habit.ruleId?.let { id -> rules.byId(id)?.let { rules.update(it.copy(active = false)) } }
        habits.delete(habit)
    }

    suspend fun views(today: LocalDate): List<HabitView> {
        val all = habits.activeHabits()
        return all.map { habit ->
            val spec = habit.ruleId?.let { id -> rules.byId(id)?.toSpec() }
                ?: RecurrenceSpec(type = RecurrenceType.NONE)
            val completed = habit.ruleId?.let { id ->
                tasks.completedDatesForRule(id, TaskStatus.DONE).toSet()
            } ?: emptySet()
            val doneToday = habit.ruleId?.let { id ->
                tasks.forRuleOnDate(id, today).any { it.status == TaskStatus.DONE }
            } ?: false
            HabitView(
                habit = habit,
                streak = HabitStreak.compute(completed, spec, today),
                doneToday = doneToday
            )
        }
    }

    /** Ticking a habit today either completes the existing task or creates it, then refreshes the streak. */
    suspend fun toggleToday(habit: HabitEntity, today: LocalDate) = db.withTransaction {
        val ruleId = habit.ruleId ?: return@withTransaction
        val existing = tasks.forRuleOnDate(ruleId, today)
        if (existing.isEmpty()) {
            val rule = rules.byId(ruleId) ?: return@withTransaction
            tasks.insert(
                TaskEntity(
                    title = rule.title,
                    notes = rule.notes,
                    date = today,
                    priority = rule.priority,
                    status = TaskStatus.DONE,
                    kind = TaskKind.HABIT,
                    ruleId = ruleId,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            val target = existing.first()
            val next = if (target.status == TaskStatus.DONE) TaskStatus.TODO else TaskStatus.DONE
            existing.forEach { tasks.setStatus(it.id, next, System.currentTimeMillis()) }
        }

        val spec = rules.byId(ruleId)?.toSpec() ?: RecurrenceSpec(type = RecurrenceType.DAILY)
        val completed = tasks.completedDatesForRule(ruleId, TaskStatus.DONE).toSet()
        val streak = HabitStreak.compute(completed, spec, today)
        habits.update(
            habit.copy(
                streak = streak.current,
                bestStreak = maxOf(habit.bestStreak, streak.best),
                lastCompletedDate = completed.maxOrNull()
            )
        )
    }

    suspend fun reviewFor(day: LocalDate): DailyReviewSummary {
        val dayTasks = tasks.listForDate(day).map { it.toReviewTask() }
        val tomorrow = tasks.listForDate(day.plusDays(1)).map { it.toReviewTask() }
        return DailyReviewBuilder.build(day, dayTasks, tomorrow)
    }
}

private fun TaskEntity.toReviewTask() = ReviewTask(
    id = id,
    title = title,
    status = status,
    rolloverCount = rolloverCount,
    kind = kind
)
