package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SleepAndBudgetTest {

    private val zone = ZoneId.of("Africa/Cairo")
    private val today = LocalDate.of(2026, 6, 15)

    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun a_night_belongs_to_the_day_you_woke_up() {
        val sleepAt = at(today.minusDays(1), 23, 30)
        val wakeAt = at(today, 7, 0)
        val night = SleepStats.nightFor(sleepAt, wakeAt, zone)
        assertEquals(today, night.date)
        assertEquals(450, night.minutes)
    }

    @Test
    fun an_open_night_has_no_length_yet_but_can_be_measured_so_far() {
        val sleepAt = at(today, 1, 0)
        val night = SleepStats.nightFor(sleepAt, null, zone)
        assertEquals(0, night.minutes)
        assertEquals(120, SleepStats.runningMinutes(sleepAt, at(today, 3, 0)))
    }

    @Test
    fun the_average_ignores_nights_that_are_not_finished() {
        val nights = listOf(
            SleepNight(today, at(today.minusDays(1), 23), at(today, 7)),
            SleepNight(today.minusDays(1), at(today.minusDays(1), 0), at(today.minusDays(1), 6)),
            SleepNight(today.minusDays(2), at(today.minusDays(2), 23), null)
        )
        // 480 and 360 minutes finished
        assertEquals(420, SleepStats.averageMinutes(nights))
    }

    @Test
    fun the_chart_window_is_oldest_first_and_padded_with_zeros() {
        val nights = listOf(SleepNight(today, at(today.minusDays(1), 23), at(today, 7)))
        val week = SleepStats.lastDays(nights, today, 7)
        assertEquals(7, week.size)
        assertEquals(today.minusDays(6), week.first().first)
        assertEquals(480, week.last().second)
        assertEquals(0, week[0].second)
    }

    @Test
    fun allocation_never_loses_a_piastre() {
        val pots = listOf(1L to 30.0, 2L to 10.0, 3L to 20.0, 4L to 15.0, 5L to 10.0, 6L to 15.0)
        val allocated = BudgetMath.allocate(10_001L, pots)
        assertEquals(10_001L, allocated.values.sum())
        assertEquals(6, allocated.size)
    }

    @Test
    fun allocation_follows_the_percentages() {
        val allocated = BudgetMath.allocate(1_000_00L, listOf(1L to 30.0, 2L to 70.0))
        assertEquals(30_000L, allocated[1L])
        assertEquals(70_000L, allocated[2L])
    }

    @Test
    fun percentages_that_do_not_add_to_a_hundred_are_normalised() {
        val allocated = BudgetMath.allocate(1_000L, listOf(1L to 1.0, 2L to 1.0))
        assertEquals(500L, allocated[1L])
        assertEquals(500L, allocated[2L])
    }

    @Test
    fun a_pot_line_knows_what_is_left_and_whether_it_is_overspent() {
        val lines = BudgetMath.lines(
            totalMinor = 10_000L,
            pots = listOf(Triple(1L, "Food", 50.0), Triple(2L, "Fun", 50.0)),
            spentByPot = mapOf(1L to 6_000L, 2L to 4_000L)
        )
        assertEquals(5_000L, lines[0].allocatedMinor)
        assertEquals(-1_000L, lines[0].remainingMinor)
        assertTrue(lines[0].overspent)
        assertFalse(lines[1].overspent)
        assertEquals(80, lines[1].usedPercent)
    }

    @Test
    fun the_actual_breakdown_is_ordered_and_shares_add_up() {
        val rows = BudgetMath.breakdown(mapOf("Food" to 600L, "Transport" to 200L, "Fun" to 200L))
        assertEquals("Food", rows.first().first)
        assertEquals(60, rows.first().third)
    }

    @Test
    fun money_is_shown_with_two_decimals() {
        assertEquals("12.50 EGP", BudgetMath.formatMoney(1_250L))
        assertEquals("0.05 EGP", BudgetMath.formatMoney(5L))
        assertEquals("-3.00 EGP", BudgetMath.formatMoney(-300L))
    }
}
