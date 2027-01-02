package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.MissedPolicy
import com.blife_os.bisto.core.model.TaskLike
import com.blife_os.bisto.core.model.TaskStatus
import java.time.LocalDate

sealed interface RolloverDecision {
    /** Leave the task exactly as it is. */
    data object Keep : RolloverDecision

    /** Move it forward and count the deferral. */
    data class RollOver(val newDate: LocalDate, val newCount: Int, val askWhyNotToday: Boolean) : RolloverDecision

    /** A habit or cycle day that passed: mark it missed instead of dragging it along. */
    data class MarkMissed(val newCount: Int, val askWhyNotToday: Boolean) : RolloverDecision
}

data class RolloverResult(val taskId: Long, val title: String, val decision: RolloverDecision) {
    val needsWhyNotToday: Boolean
        get() = when (decision) {
            is RolloverDecision.RollOver -> decision.askWhyNotToday
            is RolloverDecision.MarkMissed -> decision.askWhyNotToday
            RolloverDecision.Keep -> false
        }
}

enum class WhyNotTodayAction { CANCEL, SPLIT, PIN }

data class WhyNotTodayOutcome(
    val status: TaskStatus,
    val pinned: Boolean,
    val splitInto: TaskLike?
)

/**
 * The end-of-day decision, kept in one place so the UI never decides it.
 *
 * Rules:
 *  - only unfinished tasks dated on or before the closed day move at all;
 *  - a pinned task never moves;
 *  - a normal task always rolls over to the next day;
 *  - a habit or cycle task follows its own MissedPolicy (missed by default);
 *  - every deferral counts, and at the configured threshold the app asks why.
 */
object RolloverEngine {

    fun closeDay(day: LocalDate, tasks: List<TaskLike>): List<RolloverResult> =
        tasks.map { RolloverResult(taskId = it.id, title = it.title, decision = decide(it, day)) }

    fun decide(task: TaskLike, day: LocalDate): RolloverDecision {
        if (task.status != TaskStatus.TODO) return RolloverDecision.Keep
        if (task.date.isAfter(day)) return RolloverDecision.Keep
        if (task.pinned) return RolloverDecision.Keep

        val nextCount = task.rolloverCount + 1
        val ask = nextCount >= task.recurrence.askWhyNotTodayAfter

        return when (task.recurrence.missedPolicy) {
            MissedPolicy.ROLLOVER -> RolloverDecision.RollOver(
                newDate = maxOf(task.date.plusDays(1), day.plusDays(1)),
                newCount = nextCount,
                askWhyNotToday = ask
            )
            MissedPolicy.MARK_MISSED -> RolloverDecision.MarkMissed(
                newCount = nextCount,
                askWhyNotToday = ask
            )
        }
    }

    fun applyWhyNotToday(
        task: TaskLike,
        action: WhyNotTodayAction,
        today: LocalDate,
        splitTitle: String? = null
    ): WhyNotTodayOutcome = when (action) {
        WhyNotTodayAction.CANCEL -> WhyNotTodayOutcome(
            status = TaskStatus.CANCELED,
            pinned = task.pinned,
            splitInto = null
        )
        WhyNotTodayAction.PIN -> WhyNotTodayOutcome(
            status = task.status,
            pinned = true,
            splitInto = null
        )
        WhyNotTodayAction.SPLIT -> WhyNotTodayOutcome(
            status = task.status,
            pinned = task.pinned,
            splitInto = task.copy(
                id = 0L,
                title = (splitTitle ?: task.title).trim().ifEmpty { task.title },
                date = today.plusDays(1),
                status = TaskStatus.TODO,
                rolloverCount = 0,
                pinned = false
            )
        )
    }
}
