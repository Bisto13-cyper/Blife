package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class TimeMathTest {

    private val minute = 60_000L

    @Test
    fun minutes_between_counts_whole_minutes() {
        assertEquals(45, TimeMath.minutesBetween(0L, 45 * minute))
        assertEquals(0, TimeMath.minutesBetween(100L, 100L))
        assertEquals(0, TimeMath.minutesBetween(200L, 100L))
    }

    @Test
    fun format_duration_reads_naturally() {
        assertEquals("0m", TimeMath.formatDuration(0))
        assertEquals("45m", TimeMath.formatDuration(45))
        assertEquals("1h", TimeMath.formatDuration(60))
        assertEquals("1h 25m", TimeMath.formatDuration(85))
        assertEquals("10h 5m", TimeMath.formatDuration(605))
    }

    @Test
    fun total_adds_sessions() {
        assertEquals(90, TimeMath.totalMinutes(listOf(0L to 30 * minute, 0L to 60 * minute)))
        assertEquals(0, TimeMath.totalMinutes(emptyList()))
    }

    @Test
    fun overlap_only_counts_the_shared_part() {
        assertEquals(30, TimeMath.overlapMinutes(0L, 60 * minute, 30 * minute, 90 * minute))
        assertEquals(0, TimeMath.overlapMinutes(0L, 10 * minute, 20 * minute, 30 * minute))
    }

    @Test
    fun a_session_across_midnight_splits_by_day() {
        val zone = ZoneId.of("Africa/Cairo")
        val start = java.time.LocalDate.of(2026, 6, 1).atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        val end = java.time.LocalDate.of(2026, 6, 2).atTime(0, 30).atZone(zone).toInstant().toEpochMilli()
        val split = TimeMath.splitByDay(start, end, zone)
        assertEquals(2, split.size)
        assertEquals(listOf(30, 30), split.values.toList())
    }
}
