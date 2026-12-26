package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The statistics must count the roadmap's real rows, and say nothing where there is nothing. */
class RoadmapStatsTest {

    private fun snap(
        title: String,
        kind: ItemKind,
        done: Boolean = false,
        weight: Double = 1.0,
        target: Double = 0.0,
        current: Double = 0.0,
        result: Double? = null,
        doneAt: Long? = null,
        level: String = "Step 1"
    ) = ItemSnapshot(title, level, kind, done, weight, target, current, result, doneAt)

    @Test
    fun `an empty roadmap has no percentage`() {
        val stats = RoadmapStatsMath.compute(emptyList(), emptyList())
        assertNull(stats.overallPercent)
        assertNull(stats.requiredFraction)
        assertEquals(0, stats.levelsTotal)
        assertEquals(0, stats.tasksTotal)
    }

    @Test
    fun `a level is done only when every line is`() {
        val blocks = listOf(
            Triple(1L, "A", listOf(Triple(ItemKind.TODO, true, null as Double?))),
            Triple(2L, "B", listOf(Triple(ItemKind.TODO, false, null as Double?)))
        )
        val items = listOf(
            snap("a", ItemKind.TODO, done = true, level = "A"),
            snap("b", ItemKind.TODO, done = false, level = "B")
        )
        val stats = RoadmapStatsMath.compute(blocks, items)
        assertEquals(1, stats.levelsDone)
        assertEquals(1, stats.levelsLeft)
        assertEquals(1, stats.tasksDone)
        assertEquals(1, stats.tasksLeft)
    }

    @Test
    fun `required counts what was reached, capped at its target`() {
        val items = listOf(
            snap("r1", ItemKind.REQUIRED, target = 10.0, current = 4.0),
            snap("r2", ItemKind.REQUIRED, target = 5.0, current = 9.0)
        )
        val stats = RoadmapStatsMath.compute(emptyList(), items)
        assertEquals(15.0, stats.requiredTarget, 0.001)
        // 4 reached on the first, and only 5 on the second however far the counter ran.
        assertEquals(9.0, stats.requiredDone, 0.001)
        assertEquals(0.6, stats.requiredFraction!!, 0.001)
    }

    @Test
    fun `a required line with no target does not pull the ratio down`() {
        val items = listOf(snap("r", ItemKind.REQUIRED, target = 0.0, current = 3.0))
        val stats = RoadmapStatsMath.compute(emptyList(), items)
        assertNull(stats.requiredFraction)
    }

    @Test
    fun `only recorded results count`() {
        val items = listOf(
            snap("x", ItemKind.REQUIRED_RESULT, done = true, result = 7.0),
            snap("y", ItemKind.REQUIRED_RESULT, done = false, result = null)
        )
        assertEquals(1, RoadmapStatsMath.compute(emptyList(), items).resultsRecorded)
    }

    @Test
    fun `a container is not a task of its own`() {
        val items = listOf(
            snap("box", ItemKind.CONTAINER),
            snap("inside", ItemKind.TODO, done = true)
        )
        val stats = RoadmapStatsMath.compute(emptyList(), items)
        assertEquals(1, stats.tasksTotal)
        assertEquals(1, stats.tasksDone)
    }

    @Test
    fun `history holds finished lines that carry a time, newest first`() {
        val items = listOf(
            snap("old", ItemKind.TODO, done = true, doneAt = 1_000L),
            snap("new", ItemKind.TODO, done = true, doneAt = 9_000L),
            snap("untimed", ItemKind.TODO, done = true, doneAt = null)
        )
        val history = RoadmapStatsMath.compute(emptyList(), items).history
        assertEquals(2, history.size)
        assertEquals("new", history[0].title)
        assertEquals("old", history[1].title)
        assertTrue(history.none { it.title == "untimed" })
    }
}
