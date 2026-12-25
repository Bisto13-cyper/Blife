package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The map's arithmetic: arrows, rows, what a line is worth, who did what, and work mode. */
class RoadmapMapTest {

    @Test
    fun `straight is a line and nothing else`() {
        val points = ArrowGeometry.points(ArrowShape.STRAIGHT)
        assertEquals(2, points.size)
        assertEquals(0f, ArrowGeometry.deviation(ArrowShape.STRAIGHT))
        assertEquals(0, ArrowGeometry.crossings(ArrowShape.STRAIGHT))
    }

    @Test
    fun `curved bends once and stays gentle`() {
        val deviation = ArrowGeometry.deviation(ArrowShape.CURVED)
        assertTrue("curved should bend at all", deviation > 0.02f)
        assertTrue("curved should stay gentle", deviation < 0.12f)
        assertEquals("a single bend never crosses back", 0, ArrowGeometry.crossings(ArrowShape.CURVED))
    }

    @Test
    fun `winding really waves, and is visibly not the curved one`() {
        val winding = ArrowGeometry.deviation(ArrowShape.WINDING)
        val curved = ArrowGeometry.deviation(ArrowShape.CURVED)
        assertTrue("very curved must stray much further", winding > curved * 2f)
        assertTrue("and it must cross its own middle line", ArrowGeometry.crossings(ArrowShape.WINDING) >= 4)
    }

    @Test
    fun `every arrow stays inside its own box`() {
        ArrowShape.entries.forEach { shape ->
            ArrowGeometry.points(shape).forEach { point ->
                assertTrue("$shape x", point.x in 0f..1f)
                assertTrue("$shape y", point.y in 0f..1f)
            }
        }
    }

    @Test
    fun `two small blocks share a row and a big one gets its own`() {
        val rows = MapRows.rows(
            listOf(
                MapStep(1, MapSize.BIG),
                MapStep(2, MapSize.SMALL),
                MapStep(3, MapSize.SMALL),
                MapStep(4, MapSize.SMALL),
                MapStep(5, MapSize.BIG)
            )
        )
        assertEquals(listOf(listOf(1L), listOf(2L, 3L), listOf(4L), listOf(5L)), rows)
        assertTrue(MapRows.isSecondOfPair(rows, 3L))
        assertFalse(MapRows.isSecondOfPair(rows, 2L))
    }

    @Test
    fun `a pinned note takes no row`() {
        val rows = MapRows.rows(
            listOf(
                MapStep(1, MapSize.SMALL),
                MapStep(9, MapSize.SMALL, pinned = true),
                MapStep(2, MapSize.SMALL)
            )
        )
        assertEquals(listOf(listOf(1L, 2L)), rows)
    }

    @Test
    fun `a to-do is done or not, a counter counts towards its weight, a percentage is his own`() {
        assertEquals(1.0, ItemProgress.fraction(ItemKind.TODO, true, null, 1.0), 0.001)
        assertEquals(0.0, ItemProgress.fraction(ItemKind.TODO, false, null, 1.0), 0.001)
        assertEquals(0.3, ItemProgress.fraction(ItemKind.COUNTER, false, 3.0, 10.0), 0.001)
        assertEquals(1.0, ItemProgress.fraction(ItemKind.COUNTER, false, 40.0, 10.0), 0.001)
        assertEquals(0.4, ItemProgress.fraction(ItemKind.PERCENT, false, 40.0, 1.0), 0.001)
        assertEquals(1.0, ItemProgress.fraction(ItemKind.PERCENT, false, 140.0, 1.0), 0.001)
    }

    @Test
    fun `a percentage line stops where he left it and does not have to reach a hundred`() {
        val percent = ItemProgress.blockPercent(
            lines = listOf(Triple(ItemKind.PERCENT, false, 40.0)),
            weights = listOf(1.0)
        )
        assertEquals(40.0, percent!!, 0.001)
    }

    @Test
    fun `a block adds its lines up by their weight`() {
        val percent = ItemProgress.blockPercent(
            lines = listOf(
                Triple(ItemKind.TODO, true, null),
                Triple(ItemKind.TODO, false, null),
                Triple(ItemKind.COUNTER, false, 0.5)
            ),
            weights = listOf(2.0, 2.0, 1.0)
        )
        // 2 of the 5 weight is done, plus half of the counter's single weight.
        assertEquals(50.0, percent!!, 0.001)
    }

    @Test
    fun `an empty block has no percentage at all`() {
        assertEquals(null, ItemProgress.blockPercent(emptyList(), emptyList()))
        assertEquals(null, ItemProgress.blockPercent(listOf(Triple(ItemKind.TODO, true, null)), emptyList()))
    }

    @Test
    fun `each person's share is counted, and the roadmap's own percentage ignores who did it`() {
        val blocks = listOf(
            BlockOwner(1, personId = null, done = true),
            BlockOwner(2, personId = null, done = true),
            BlockOwner(3, personId = 7L, done = false),
            BlockOwner(4, personId = 7L, done = false)
        )
        val shares = RoadmapPeople.shares(blocks)
        assertEquals(2, shares.size)
        val him = shares.first { it.personId == null }
        val other = shares.first { it.personId == 7L }
        assertEquals(50.0, him.percent, 0.001)
        assertEquals(0.0, other.percent, 0.001)
        assertEquals(2, him.done)
        assertEquals(2, other.total)
        // the roadmap is half done whoever did the half
        assertEquals(50.0, blocks.count { it.done }.toDouble() / blocks.size * 100.0, 0.001)
    }

    @Test
    fun `an unowned block means he did it`() {
        assertEquals(null, RoadmapPeople.owner(0L))
        assertEquals(null, RoadmapPeople.owner(null))
        assertEquals(5L, RoadmapPeople.owner(5L))
    }

    @Test
    fun `work mode locks everything except the work itself`() {
        assertFalse(WorkMode.canAdd(true))
        assertFalse(WorkMode.canChangeStructure(true))
        assertFalse(WorkMode.canEditText(true))
        assertTrue(WorkMode.canTick(true))
        assertTrue(WorkMode.canRaiseCounter(true))
        assertTrue(WorkMode.canTypePercent(true))
        assertTrue(WorkMode.canEditSheetCells(true))
        assertTrue(WorkMode.canAdd(false))
        assertTrue(WorkMode.canEditText(false))
    }
}
