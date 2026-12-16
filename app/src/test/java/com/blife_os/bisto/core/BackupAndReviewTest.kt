package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupAndReviewTest {

    @Test
    fun json_round_trips_awkward_strings() {
        val value = MiniJson.obj(
            "title" to MiniJson.str("a \"quoted\" \\ value\nwith lines"),
            "arabic" to MiniJson.str("أفكار: مذاكرة"),
            "count" to MiniJson.num(42),
            "flag" to MiniJson.bool(true),
            "nothing" to JsonValue.Null,
            "list" to MiniJson.arr(listOf(MiniJson.str("one"), MiniJson.num(2)))
        )
        val text = MiniJson.write(value)
        assertEquals(value, MiniJson.parse(text))
    }

    @Test
    fun json_parses_nested_objects_and_escapes() {
        val parsed = MiniJson.parse("""{"a":{"b":[1,2,{"c":"\u0645"}]},"d":null}""")
        assertTrue(parsed is JsonValue.Obj)
        val a = (parsed as JsonValue.Obj).values["a"] as JsonValue.Obj
        val b = a.values["b"] as JsonValue.Arr
        assertEquals(3, b.values.size)
        assertEquals("م", ((b.values[2] as JsonValue.Obj).values["c"] as JsonValue.Str).value)
    }

    @Test
    fun a_broken_document_is_rejected() {
        try {
            MiniJson.parse("{\"a\": }")
            assertTrue("parsing should have failed", false)
        } catch (expected: Exception) {
            assertTrue(true)
        }
    }

    @Test
    fun the_week_runs_monday_to_sunday() {
        val today = LocalDate.of(2026, 6, 17) // a Wednesday
        val (start, end) = WeeklyReviewBuilder.weekOf(today)
        assertEquals(java.time.DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(java.time.DayOfWeek.SUNDAY, end.dayOfWeek)
        assertEquals(7, java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1)
    }

    @Test
    fun the_summary_only_counts_the_week() {
        val today = LocalDate.of(2026, 6, 17)
        val (start, _) = WeeklyReviewBuilder.weekOf(today)
        val days = listOf(
            DayCount(start, 3),
            DayCount(today, 2),
            DayCount(start.minusDays(1), 9)
        )
        val summary = WeeklyReviewBuilder.build(today, days, 1, 120, 400, 5_000, 2)
        assertEquals(5, summary.tasksDone)
        assertEquals(1, summary.tasksRolled)
        assertEquals(120, summary.minutesTracked)
        assertEquals(2, summary.achievements)
        assertTrue(summary.hasAnything)
    }

    @Test
    fun the_heatmap_is_weeks_of_seven_days_ending_this_week() {
        val today = LocalDate.of(2026, 6, 17)
        val grid = WeeklyReviewBuilder.heatmapGrid(listOf(DayCount(today, 4)), today, weeks = 4)
        assertEquals(4, grid.size)
        grid.forEach { assertEquals(7, it.size) }
        assertEquals(4, grid.last().first { it.date == today }.total)
        assertEquals(java.time.DayOfWeek.MONDAY, grid.last().first().date.dayOfWeek)
    }
}
