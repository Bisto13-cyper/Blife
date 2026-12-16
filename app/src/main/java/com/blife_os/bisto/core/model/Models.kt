package com.blife_os.bisto.core.model

import java.time.DayOfWeek
import java.time.LocalDate

/** Which block a task row belongs to. */
enum class TaskKind { TASK, HABIT, CYCLE }

enum class TaskStatus { TODO, DONE, SKIPPED, CANCELED }

enum class Priority { LOW, NORMAL, HIGH, URGENT }

enum class RecurrenceType { NONE, DAILY, WEEKLY, CYCLE, ROTATING_TEMPLATE }

/**
 * What happens to a habit or cycle task that was not completed by the end of its day.
 * A normal task always rolls over; a habit or a cycle day may instead be marked as missed,
 * because pushing "leg day" to tomorrow is not always what a person means.
 */
enum class MissedPolicy { ROLLOVER, MARK_MISSED }

object RolloverRules {
    /** After this many rollovers the app asks "why not today?". */
    const val ASK_AFTER = 3
}

data class RecurrenceSpec(
    val type: RecurrenceType = RecurrenceType.NONE,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val steps: List<String> = emptyList(),
    val anchorDate: LocalDate? = null,
    val missedPolicy: MissedPolicy = MissedPolicy.ROLLOVER,
    val askWhyNotTodayAfter: Int = RolloverRules.ASK_AFTER
) {
    val isRecurring: Boolean get() = type != RecurrenceType.NONE
    val isCycle: Boolean get() = type == RecurrenceType.CYCLE || type == RecurrenceType.ROTATING_TEMPLATE
}

data class CycleState(
    val currentStepIndex: Int = 0,
    val startedAt: LocalDate? = null
)

data class CycleStep(val index: Int, val label: String, val isRest: Boolean)

/** The slice of a task the rollover and recurrence logic needs. Deliberately free of Room and Compose. */
data class TaskLike(
    val id: Long,
    val title: String,
    val date: LocalDate,
    val status: TaskStatus,
    val kind: TaskKind,
    val rolloverCount: Int = 0,
    val pinned: Boolean = false,
    val recurrence: RecurrenceSpec = RecurrenceSpec()
)

fun defaultMissedPolicy(kind: TaskKind): MissedPolicy = when (kind) {
    TaskKind.TASK -> MissedPolicy.ROLLOVER
    TaskKind.HABIT, TaskKind.CYCLE -> MissedPolicy.MARK_MISSED
}

fun newRecurrenceSpec(
    kind: TaskKind,
    type: RecurrenceType = RecurrenceType.NONE,
    weekdays: Set<DayOfWeek> = emptySet(),
    steps: List<String> = emptyList(),
    anchorDate: LocalDate? = null
): RecurrenceSpec = RecurrenceSpec(
    type = type,
    weekdays = weekdays,
    steps = steps,
    anchorDate = anchorDate,
    missedPolicy = defaultMissedPolicy(kind)
)
