package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import java.time.LocalDate

data class ReviewTask(
    val id: Long,
    val title: String,
    val status: TaskStatus,
    val rolloverCount: Int = 0,
    val kind: TaskKind = TaskKind.TASK
)

data class DailyReviewSummary(
    val day: LocalDate,
    val done: List<ReviewTask>,
    val missed: List<ReviewTask>,
    val stillOpen: List<ReviewTask>,
    val rolled: List<ReviewTask>,
    val tomorrow: List<ReviewTask>
) {
    val doneCount: Int get() = done.size
    val missedCount: Int get() = missed.size
    val openCount: Int get() = stillOpen.size
    val rolledCount: Int get() = rolled.size
    val tomorrowCount: Int get() = tomorrow.size
    val hasAnything: Boolean get() = done.isNotEmpty() || missed.isNotEmpty() || stillOpen.isNotEmpty() || tomorrow.isNotEmpty()
}

/**
 * The evening view: what got done, what was missed, what is still open, what moved, and what
 * tomorrow already holds. Pure so the numbers can be tested without a screen.
 */
object DailyReviewBuilder {

    fun build(
        day: LocalDate,
        dayTasks: List<ReviewTask>,
        tomorrowTasks: List<ReviewTask>
    ): DailyReviewSummary = DailyReviewSummary(
        day = day,
        done = dayTasks.filter { it.status == TaskStatus.DONE },
        missed = dayTasks.filter { it.status == TaskStatus.SKIPPED },
        stillOpen = dayTasks.filter { it.status == TaskStatus.TODO },
        rolled = tomorrowTasks.filter { it.rolloverCount > 0 },
        tomorrow = tomorrowTasks.filter { it.rolloverCount == 0 }
    )
}
