package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyReviewTest {

    private val day = LocalDate.of(2026, 6, 15)

    private fun task(id: Long, status: TaskStatus, rollover: Int = 0) =
        ReviewTask(id = id, title = "task $id", status = status, rolloverCount = rollover)

    @Test
    fun buckets_today_and_tomorrow_correctly() {
        val dayTasks = listOf(
            task(1, TaskStatus.DONE),
            task(2, TaskStatus.DONE),
            task(3, TaskStatus.SKIPPED),
            task(4, TaskStatus.TODO)
        )
        val tomorrow = listOf(
            task(4, TaskStatus.TODO, rollover = 1),
            task(5, TaskStatus.TODO)
        )
        val review = DailyReviewBuilder.build(day, dayTasks, tomorrow)
        assertEquals(2, review.doneCount)
        assertEquals(1, review.missedCount)
        assertEquals(1, review.openCount)
        assertEquals(1, review.rolledCount)
        assertEquals(1, review.tomorrowCount)
        assertTrue(review.hasAnything)
    }

    @Test
    fun an_empty_day_says_so() {
        val review = DailyReviewBuilder.build(day, emptyList(), emptyList())
        assertFalse(review.hasAnything)
        assertEquals(0, review.doneCount)
    }
}
