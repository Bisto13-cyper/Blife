package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitStreakTest {

    private val today = LocalDate.of(2026, 6, 15)
    private val daily = RecurrenceSpec(type = RecurrenceType.DAILY)

    @Test
    fun a_clean_daily_run_counts_every_day() {
        val done = setOf(today, today.minusDays(1), today.minusDays(2))
        val result = HabitStreak.compute(done, daily, today)
        assertEquals(3, result.current)
        assertEquals(3, result.best)
        assertEquals(3, result.completed)
        assertEquals(30, result.scheduled)
    }

    @Test
    fun today_still_open_does_not_break_the_streak() {
        val done = setOf(today.minusDays(1), today.minusDays(2))
        assertEquals(2, HabitStreak.compute(done, daily, today).current)
    }

    @Test
    fun a_missed_day_breaks_the_streak_but_keeps_the_best() {
        val done = setOf(
            today.minusDays(1),
            today.minusDays(2),
            today.minusDays(4),
            today.minusDays(5),
            today.minusDays(6)
        )
        val result = HabitStreak.compute(done, daily, today)
        assertEquals(2, result.current)
        assertEquals(3, result.best)
    }

    @Test
    fun unscheduled_days_are_skipped_not_missed() {
        val monday = LocalDate.of(2026, 6, 1)
        val wednesday = monday.plusDays(2)
        val spec = RecurrenceSpec(
            type = RecurrenceType.WEEKLY,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        )
        val done = setOf(monday, wednesday)
        val result = HabitStreak.compute(done, spec, wednesday.plusDays(1))
        assertEquals(2, result.current)
        assertEquals(2, result.best)
        assertEquals(2, result.completed)
    }

    @Test
    fun adherence_is_completed_over_scheduled_in_the_window() {
        val done = setOf(today, today.minusDays(2))
        val result = HabitStreak.compute(done, daily, today, windowDays = 10)
        assertEquals(10, result.scheduled)
        assertEquals(2, result.completed)
        assertEquals(20, result.adherencePercent)
    }

    @Test
    fun nothing_done_is_a_zero_streak_and_zero_adherence() {
        val result = HabitStreak.compute(emptySet(), daily, today)
        assertEquals(0, result.current)
        assertEquals(0, result.best)
        assertEquals(0, result.adherencePercent)
    }
}
