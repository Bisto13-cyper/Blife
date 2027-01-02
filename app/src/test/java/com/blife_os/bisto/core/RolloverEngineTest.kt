package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.MissedPolicy
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskLike
import com.blife_os.bisto.core.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RolloverEngineTest {

    private val day: LocalDate = LocalDate.of(2026, 6, 10)
    private val tomorrow: LocalDate = day.plusDays(1)

    private fun task(
        id: Long = 1L,
        date: LocalDate = day,
        status: TaskStatus = TaskStatus.TODO,
        kind: TaskKind = TaskKind.TASK,
        rolloverCount: Int = 0,
        pinned: Boolean = false,
        policy: MissedPolicy = MissedPolicy.ROLLOVER
    ) = TaskLike(
        id = id,
        title = "task $id",
        date = date,
        status = status,
        kind = kind,
        rolloverCount = rolloverCount,
        pinned = pinned,
        recurrence = RecurrenceSpec(type = RecurrenceType.NONE, missedPolicy = policy)
    )

    @Test
    fun normal_task_rolls_to_tomorrow_and_counts_once() {
        val decision = RolloverEngine.decide(task(), day)
        assertTrue(decision is RolloverDecision.RollOver)
        decision as RolloverDecision.RollOver
        assertEquals(tomorrow, decision.newDate)
        assertEquals(1, decision.newCount)
        assertFalse(decision.askWhyNotToday)
    }

    @Test
    fun done_and_skipped_tasks_are_left_alone() {
        assertEquals(RolloverDecision.Keep, RolloverEngine.decide(task(status = TaskStatus.DONE), day))
        assertEquals(RolloverDecision.Keep, RolloverEngine.decide(task(status = TaskStatus.SKIPPED), day))
        assertEquals(RolloverDecision.Keep, RolloverEngine.decide(task(status = TaskStatus.CANCELED), day))
    }

    @Test
    fun a_task_dated_in_the_future_is_left_alone() {
        assertEquals(RolloverDecision.Keep, RolloverEngine.decide(task(date = tomorrow), day))
    }

    @Test
    fun a_pinned_task_is_left_alone() {
        assertEquals(RolloverDecision.Keep, RolloverEngine.decide(task(pinned = true), day))
    }

    @Test
    fun an_overdue_task_collapses_to_tomorrow() {
        val decision = RolloverEngine.decide(task(date = day.minusDays(4)), day) as RolloverDecision.RollOver
        assertEquals(tomorrow, decision.newDate)
    }

    @Test
    fun a_habit_is_marked_missed_by_default() {
        val decision = RolloverEngine.decide(
            task(kind = TaskKind.HABIT, policy = MissedPolicy.MARK_MISSED),
            day
        )
        assertTrue(decision is RolloverDecision.MarkMissed)
        assertEquals(1, (decision as RolloverDecision.MarkMissed).newCount)
    }

    @Test
    fun a_habit_can_be_configured_to_roll_over_instead() {
        val decision = RolloverEngine.decide(
            task(kind = TaskKind.HABIT, policy = MissedPolicy.ROLLOVER),
            day
        )
        assertTrue(decision is RolloverDecision.RollOver)
    }

    @Test
    fun the_third_rollover_asks_why_not_today() {
        val second = RolloverEngine.decide(task(rolloverCount = 1), day) as RolloverDecision.RollOver
        assertFalse(second.askWhyNotToday)

        val third = RolloverEngine.decide(task(rolloverCount = 2), day) as RolloverDecision.RollOver
        assertTrue(third.askWhyNotToday)
        assertEquals(3, third.newCount)
    }

    @Test
    fun close_day_returns_one_result_per_task_in_order() {
        val tasks = listOf(task(id = 1L), task(id = 2L, status = TaskStatus.DONE), task(id = 3L))
        val results = RolloverEngine.closeDay(day, tasks)
        assertEquals(3, results.size)
        assertEquals(listOf(1L, 2L, 3L), results.map { it.taskId })
        assertFalse(results[1].needsWhyNotToday)
        assertTrue(results[0].decision is RolloverDecision.RollOver)
    }

    @Test
    fun cancel_sets_the_status_and_creates_nothing() {
        val outcome = RolloverEngine.applyWhyNotToday(task(), WhyNotTodayAction.CANCEL, day)
        assertEquals(TaskStatus.CANCELED, outcome.status)
        assertNull(outcome.splitInto)
    }

    @Test
    fun pin_keeps_the_task_where_it_is() {
        val outcome = RolloverEngine.applyWhyNotToday(task(), WhyNotTodayAction.PIN, day)
        assertTrue(outcome.pinned)
        assertNull(outcome.splitInto)
        assertEquals(RolloverDecision.Keep, RolloverEngine.decide(task(pinned = outcome.pinned), day))
    }

    @Test
    fun split_creates_a_second_task_tomorrow_with_a_fresh_count() {
        val original = task(rolloverCount = 3)
        val outcome = RolloverEngine.applyWhyNotToday(original, WhyNotTodayAction.SPLIT, day, "write half")
        val created = outcome.splitInto!!
        assertEquals("write half", created.title)
        assertEquals(tomorrow, created.date)
        assertEquals(0, created.rolloverCount)
        assertEquals(TaskStatus.TODO, created.status)
        assertEquals(0L, created.id)
    }

    @Test
    fun split_without_a_title_falls_back_to_the_original() {
        val outcome = RolloverEngine.applyWhyNotToday(task(), WhyNotTodayAction.SPLIT, day, "   ")
        assertEquals("task 1", outcome.splitInto!!.title)
    }
}
