package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TimeTrackingTest {

    private val zone = ZoneId.of("Africa/Cairo")
    private val day = LocalDate.of(2026, 6, 15)

    private fun at(hour: Int, minute: Int, on: LocalDate = day): Long =
        on.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun session(id: Long, fromHour: Int, toHour: Int, project: Long? = null) = TimeSession(
        id = id,
        startedAt = at(fromHour, 0),
        endedAt = at(toHour, 0),
        projectId = project
    )

    @Test
    fun a_finished_session_counts_its_minutes() {
        assertEquals(60, TimeAggregator.elapsedMinutes(session(1, 9, 10), nowMillis = at(12, 0)))
    }

    @Test
    fun a_running_session_counts_up_to_now() {
        val running = TimeSession(id = 1, startedAt = at(9, 0), endedAt = null)
        assertEquals(45, TimeAggregator.elapsedMinutes(running, nowMillis = at(9, 45)))
        assertEquals(0, TimeAggregator.elapsedMinutes(running, nowMillis = at(8, 0)))
    }

    @Test
    fun sessions_are_totalled_per_day() {
        val sessions = listOf(session(1, 9, 10), session(2, 11, 12, project = 7))
        assertEquals(120, TimeAggregator.minutesOn(sessions, day, zone))
        assertEquals(0, TimeAggregator.minutesOn(sessions, day.plusDays(1), zone))
    }

    @Test
    fun a_session_across_midnight_is_split_between_the_days() {
        val overnight = TimeSession(
            id = 1,
            startedAt = at(23, 30),
            endedAt = at(0, 30, day.plusDays(1))
        )
        assertEquals(30, TimeAggregator.minutesOn(listOf(overnight), day, zone))
        assertEquals(30, TimeAggregator.minutesOn(listOf(overnight), day.plusDays(1), zone))
    }

    @Test
    fun project_totals_are_ordered_by_time() {
        val sessions = listOf(
            session(1, 8, 9, project = 3),
            session(2, 9, 12, project = 5),
            session(3, 12, 13, project = 3)
        )
        val totals = TimeAggregator.perProject(sessions, nowMillis = at(23, 0))
        assertEquals(listOf(5L, 3L), totals.keys.toList())
        assertEquals(180, totals[5L])
        assertEquals(120, totals[3L])
    }

    @Test
    fun sessions_without_a_project_are_left_out_of_project_totals() {
        val totals = TimeAggregator.perProject(listOf(session(1, 8, 9)), nowMillis = at(23, 0))
        assertTrue(totals.isEmpty())
    }

    @Test
    fun the_last_seven_days_are_oldest_first() {
        val sessions = listOf(session(1, 9, 10), TimeSession(2, at(9, 0, day.minusDays(2)), at(10, 0, day.minusDays(2))))
        val days = TimeAggregator.lastDays(sessions, day, 7, zone)
        assertEquals(7, days.size)
        assertEquals(day.minusDays(6), days.first().first)
        assertEquals(day, days.last().first)
        assertEquals(60, days.last().second)
        assertEquals(60, days[4].second)
    }

    @Test
    fun the_cycle_view_knows_today_and_what_comes_next() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.CYCLE,
            steps = listOf("Push", "Pull", "Legs", "Rest")
        )
        val state = CycleState(startedAt = day)
        val today = CycleToday.describe(spec, state, day)!!
        assertEquals("Push", today.label)
        assertEquals("Pull", today.nextLabel)
        assertEquals(4, today.totalSteps)
        assertFalse(today.isRest)
        assertTrue(today.repeats)

        val restDay = CycleToday.describe(spec, state, day.plusDays(3))!!
        assertTrue(restDay.isRest)
    }

    @Test
    fun a_non_cycle_rule_has_no_cycle_day() {
        assertNull(CycleToday.describe(RecurrenceSpec(type = RecurrenceType.DAILY), CycleState(), day))
    }

    @Test
    fun durations_read_naturally() {
        assertEquals("1h 30m", TimeAggregator.formatTotal(90))
        assertEquals("0m", TimeAggregator.formatTotal(0))
    }
}
