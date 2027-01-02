package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CyclePlanTest {

    @Test
    fun parses_labels_with_task_lists() {
        val steps = CyclePlanParser.parse("Push: bench, ohp; Pull: rows, curls; Legs: squat, rdl; Rest")
        assertEquals(4, steps.size)
        assertEquals(listOf("Push", "Pull", "Legs", "Rest"), CyclePlanParser.labels(steps))
        assertEquals(listOf("bench", "ohp"), steps[0].tasks)
        assertEquals(listOf("squat", "rdl"), steps[2].tasks)
        assertTrue(steps[3].tasks.isEmpty())
    }

    @Test
    fun accepts_arabic_separators_and_plain_labels() {
        val steps = CyclePlanParser.parse("تمرين A: بنش، ضغط ; تمرين B: سكوات ; راحة")
        assertEquals(3, steps.size)
        assertEquals(listOf("بنش", "ضغط"), steps[0].tasks)
        assertEquals(listOf("سكوات"), steps[1].tasks)
        assertTrue(steps[2].tasks.isEmpty())
    }

    @Test
    fun round_trips_through_format() {
        val steps = listOf(
            CycleStepTemplate("Push", listOf("bench", "ohp")),
            CycleStepTemplate("Rest")
        )
        assertEquals(steps, CyclePlanParser.parse(CyclePlanParser.format(steps)))
    }

    @Test
    fun blank_input_is_no_steps() {
        assertTrue(CyclePlanParser.parse("   ").isEmpty())
        assertTrue(CyclePlanParser.parse("").isEmpty())
    }

    @Test
    fun a_rest_day_produces_nothing_and_a_listed_day_produces_its_tasks() {
        assertTrue(CyclePlanner.tasksFor(CycleStepTemplate("Rest", listOf("stretch"))).isEmpty())
        assertEquals(listOf("bench", "ohp"), CyclePlanner.tasksFor(CycleStepTemplate("Push", listOf("bench", "ohp"))))
        assertEquals(listOf("Run"), CyclePlanner.tasksFor(CycleStepTemplate("Run")))
        assertTrue(CyclePlanner.tasksFor(null).isEmpty())
    }
}
