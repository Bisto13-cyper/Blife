package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Arrows as real edges: fanning out, dependencies, and a loop that must never hang. */
class RoadmapEdgesTest {

    @Test
    fun `one level can point at several, and several at one`() {
        val edges = listOf(
            RoadEdge(1, 2), RoadEdge(1, 3), RoadEdge(2, 4), RoadEdge(3, 4)
        )
        assertEquals(listOf(1L), Edges.fans(edges))
        assertEquals(2, Edges.fanOut(edges)[1L])
        assertEquals(2, Edges.incoming(edges, 4L).size)
        assertEquals(listOf(1L), Edges.roots(edges, listOf(1L, 2L, 3L, 4L)))
    }

    @Test
    fun `AND waits for every arrow, OR for any one of them`() {
        val and = listOf(RoadEdge(1, 3, dependency = Dependency.AND), RoadEdge(2, 3, dependency = Dependency.AND))
        assertFalse(Edges.unlocked(and, setOf(1L), 3L))
        assertTrue(Edges.unlocked(and, setOf(1L, 2L), 3L))

        val or = listOf(RoadEdge(1, 3, dependency = Dependency.OR), RoadEdge(2, 3, dependency = Dependency.OR))
        assertTrue(Edges.unlocked(or, setOf(1L), 3L))
        assertFalse(Edges.unlocked(or, emptySet(), 3L))
    }

    @Test
    fun `a stage nothing points at is open`() {
        assertTrue(Edges.unlocked(emptyList(), emptySet(), 9L))
    }

    @Test
    fun `a loop is found instead of hanging the map`() {
        val loop = listOf(RoadEdge(1, 2), RoadEdge(2, 3), RoadEdge(3, 1))
        val found = Edges.cycle(loop)
        assertTrue(found != null && found.size >= 3)
        assertNull(Edges.cycle(listOf(RoadEdge(1, 2), RoadEdge(2, 3), RoadEdge(1, 3))))
    }

    @Test
    fun `a straight chain has no loop`() {
        assertNull(Edges.cycle(listOf(RoadEdge(1, 2), RoadEdge(2, 3), RoadEdge(3, 4))))
    }
}
