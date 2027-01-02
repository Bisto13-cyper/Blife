package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.blife_os.bisto.core.model.MissedPolicy
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import java.time.LocalDate

@Entity(
    tableName = "tasks",
    indices = [Index("date"), Index("status"), Index("ruleId"), Index("projectId")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val date: LocalDate,
    val priority: Priority = Priority.NORMAL,
    val status: TaskStatus = TaskStatus.TODO,
    val kind: TaskKind = TaskKind.TASK,
    val rolloverCount: Int = 0,
    val pinned: Boolean = false,
    val projectId: Long? = null,
    val ruleId: Long? = null,
    val reminderAt: Long? = null,
    val reminderFired: Boolean = false,
    val sortOrder: Int = 0,
    /** A picture of the work itself, for a job on a project. */
    val photoUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "checklist_items", indices = [Index("taskId")])
data class ChecklistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long,
    val text: String,
    val done: Boolean = false,
    val position: Int = 0
)

@Entity(tableName = "habits", indices = [Index("ruleId")])
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val ruleId: Long? = null,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastCompletedDate: LocalDate? = null,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * One rule can drive many days: daily, weekly, a cycle of steps (3 workouts then rest),
 * or a rotating template that walks a list in order.
 */
@Entity(tableName = "recurrence_rules")
data class RecurrenceRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val kind: TaskKind = TaskKind.TASK,
    val priority: Priority = Priority.NORMAL,
    val type: RecurrenceType = RecurrenceType.NONE,
    /** Comma separated ISO day numbers (1 = Monday ... 7 = Sunday) for WEEKLY. */
    val weekdays: String = "",
    /** Pipe separated step labels for CYCLE and ROTATING_TEMPLATE. */
    val steps: String = "",
    val anchorDate: LocalDate? = null,
    val missedPolicy: MissedPolicy = MissedPolicy.ROLLOVER,
    val askWhyNotTodayAfter: Int = 3,
    val projectId: Long? = null,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cycle_states")
data class CycleStateEntity(
    @PrimaryKey val ruleId: Long,
    val currentStepIndex: Int = 0,
    val startedAt: LocalDate? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/** The task list that belongs to one step of a cycle rule, e.g. Push day: bench, ohp, dips. */
@Entity(tableName = "cycle_step_tasks", indices = [Index("ruleId")])
data class CycleStepTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ruleId: Long,
    val stepIndex: Int,
    val title: String,
    val position: Int = 0
)
