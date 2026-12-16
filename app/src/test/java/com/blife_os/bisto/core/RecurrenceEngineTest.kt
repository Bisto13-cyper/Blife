package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.core.model.MissedPolicy
import com.blife_os.bisto.core.model.RecurrenceCodec
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RecurrenceEngineTest {

    /** A real date in 2026 that falls on [day], so the tests never hardcode a weekday guess. */
    private fun day(day: DayOfWeek): LocalDate {
        val base = LocalDate.of(2026, 1, 1)
        return (0L..6L).map { base.plusDays(it) }.first { it.dayOfWeek == day }
    }

    @Test
    fun daily_occurs_every_day() {
        val spec = RecurrenceSpec(type = RecurrenceType.DAILY)
        val start = LocalDate.of(2026, 3, 1)
        (0L..30L).forEach { offset ->
            assertTrue("day $offset", RecurrenceEngine.occursOn(spec, start.plusDays(offset)))
        }
    }

    @Test
    fun none_never_occurs() {
        val spec = RecurrenceSpec(type = RecurrenceType.NONE)
        assertFalse(RecurrenceEngine.occursOn(spec, LocalDate.of(2026, 3, 1)))
        assertNull(RecurrenceEngine.nextOccurrence(spec, LocalDate.of(2026, 3, 1)))
    }

    @Test
    fun weekly_only_selected_days() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.WEEKLY,
            weekdays = setOf(DayOfWeek.SATURDAY, DayOfWeek.TUESDAY)
        )
        assertTrue(RecurrenceEngine.occursOn(spec, day(DayOfWeek.SATURDAY)))
        assertTrue(RecurrenceEngine.occursOn(spec, day(DayOfWeek.TUESDAY)))
        assertFalse(RecurrenceEngine.occursOn(spec, day(DayOfWeek.MONDAY)))
        assertFalse(RecurrenceEngine.occursOn(spec, day(DayOfWeek.FRIDAY)))
    }

    @Test
    fun weekly_next_occurrence_skips_to_selected_day() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.WEEKLY,
            weekdays = setOf(DayOfWeek.WEDNESDAY)
        )
        val from = day(DayOfWeek.WEDNESDAY)
        val next = RecurrenceEngine.nextOccurrence(spec, from)
        assertEquals(from.plusDays(7), next)
    }

    @Test
    fun cycle_rotates_one_step_per_day() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.CYCLE,
            steps = listOf("Workout A", "Workout B", "Workout C", "Rest")
        )
        val start = LocalDate.of(2026, 2, 1)
        val state = CycleState(currentStepIndex = 0, startedAt = start)

        assertEquals("Workout A", RecurrenceEngine.cycleStepFor(spec, state, start)?.label)
        assertEquals("Workout B", RecurrenceEngine.cycleStepFor(spec, state, start.plusDays(1))?.label)
        assertEquals("Workout C", RecurrenceEngine.cycleStepFor(spec, state, start.plusDays(2))?.label)
    }

    @Test
    fun cycle_wraps_after_last_step() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.CYCLE,
            steps = listOf("Workout A", "Workout B", "Workout C", "Rest")
        )
        val start = LocalDate.of(2026, 2, 1)
        val state = CycleState(currentStepIndex = 0, startedAt = start)

        val rest = RecurrenceEngine.cycleStepFor(spec, state, start.plusDays(3))
        assertTrue("day four is the rest day", rest!!.isRest)
        assertEquals(3, rest.index)

        val wrapped = RecurrenceEngine.cycleStepFor(spec, state, start.plusDays(4))
        assertEquals(0, wrapped!!.index)
        assertEquals("Workout A", wrapped.label)
    }

    @Test
    fun cycle_respects_current_step_index() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.CYCLE,
            steps = listOf("Push", "Pull", "Legs")
        )
        val start = LocalDate.of(2026, 2, 1)
        val state = CycleState(currentStepIndex = 2, startedAt = start)
        assertEquals("Legs", RecurrenceEngine.cycleStepFor(spec, state, start)?.label)
        assertEquals("Push", RecurrenceEngine.cycleStepFor(spec, state, start.plusDays(1))?.label)
    }

    @Test
    fun cycle_handles_dates_before_the_anchor() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.CYCLE,
            steps = listOf("A", "B", "C")
        )
        val start = LocalDate.of(2026, 2, 10)
        val state = CycleState(currentStepIndex = 0, startedAt = start)
        val before = RecurrenceEngine.cycleStepFor(spec, state, start.minusDays(1))
        assertEquals(2, before!!.index)
        assertEquals("C", before.label)
    }

    @Test
    fun rotating_template_rotates_in_order() {
        val spec = RecurrenceSpec(
            type = RecurrenceType.ROTATING_TEMPLATE,
            steps = listOf("Push", "Pull", "Legs")
        )
        val start = LocalDate.of(2026, 5, 1)
        val state = CycleState(startedAt = start)
        val labels = (0L..5L).map { RecurrenceEngine.cycleStepFor(spec, state, start.plusDays(it))!!.label }
        assertEquals(listOf("Push", "Pull", "Legs", "Push", "Pull", "Legs"), labels)
    }

    @Test
    fun cycle_step_is_null_for_non_cycle_rules() {
        val spec = RecurrenceSpec(type = RecurrenceType.DAILY)
        assertNull(RecurrenceEngine.cycleStepFor(spec, CycleState(), LocalDate.of(2026, 2, 1)))
        val emptyCycle = RecurrenceSpec(type = RecurrenceType.CYCLE, steps = emptyList())
        assertNull(RecurrenceEngine.cycleStepFor(emptyCycle, CycleState(), LocalDate.of(2026, 2, 1)))
    }

    @Test
    fun advance_keeps_anchor_and_moves_index() {
        val spec = RecurrenceSpec(type = RecurrenceType.CYCLE, steps = listOf("A", "B", "C", "Rest"))
        val start = LocalDate.of(2026, 2, 1)
        val state = CycleState(startedAt = start)
        val advanced = RecurrenceEngine.advance(state, spec, start.plusDays(3))
        assertEquals(3, advanced.currentStepIndex)
        assertEquals(start, advanced.startedAt)
        assertEquals(0, RecurrenceEngine.advance(state, spec, start.plusDays(4)).currentStepIndex)
    }

    @Test
    fun days_until_rest_finds_the_next_rest_day() {
        val spec = RecurrenceSpec(type = RecurrenceType.CYCLE, steps = listOf("A", "B", "C", "Rest"))
        val start = LocalDate.of(2026, 2, 1)
        val state = CycleState(startedAt = start)
        assertEquals(3, RecurrenceEngine.daysUntilRest(spec, state, start))
        assertEquals(0, RecurrenceEngine.daysUntilRest(spec, state, start.plusDays(3)))
        val noRest = RecurrenceSpec(type = RecurrenceType.CYCLE, steps = listOf("A", "B"))
        assertNull(RecurrenceEngine.daysUntilRest(noRest, CycleState(startedAt = start), start))
    }

    @Test
    fun rest_label_accepts_english_and_arabic() {
        assertTrue(RecurrenceEngine.isRestLabel("Rest"))
        assertTrue(RecurrenceEngine.isRestLabel(" rest day "))
        assertTrue(RecurrenceEngine.isRestLabel("راحة"))
        assertFalse(RecurrenceEngine.isRestLabel("Workout A"))
    }

    @Test
    fun codec_round_trips_weekdays_and_steps() {
        val weekdays = setOf(DayOfWeek.SATURDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)
        val encoded = RecurrenceCodec.encodeWeekdays(weekdays)
        assertEquals(weekdays, RecurrenceCodec.decodeWeekdays(encoded))

        val steps = listOf("Push day", "Pull day", "Legs", "Rest")
        assertEquals(steps, RecurrenceCodec.decodeSteps(RecurrenceCodec.encodeSteps(steps)))
        assertEquals(emptyList<String>(), RecurrenceCodec.decodeSteps(""))
        assertEquals(setOf(DayOfWeek.MONDAY), RecurrenceCodec.decodeWeekdays("1,9,x"))
    }

    @Test
    fun missed_policy_defaults_follow_the_task_kind() {
        val habit = com.blife_os.bisto.core.model.newRecurrenceSpec(
            com.blife_os.bisto.core.model.TaskKind.HABIT,
            RecurrenceType.DAILY
        )
        assertEquals(MissedPolicy.MARK_MISSED, habit.missedPolicy)
        val task = com.blife_os.bisto.core.model.newRecurrenceSpec(
            com.blife_os.bisto.core.model.TaskKind.TASK,
            RecurrenceType.DAILY
        )
        assertEquals(MissedPolicy.ROLLOVER, task.missedPolicy)
    }
}
