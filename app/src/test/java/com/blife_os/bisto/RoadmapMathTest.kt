package com.blife_os.bisto

import com.blife_os.bisto.core.RoadmapMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoadmapMathTest {

    @Test
    fun `a block counts the lines that are done, weighted`() {
        assertEquals(50.0, RoadmapMath.blockPercent(listOf(true to 1.0, false to 1.0))!!, 0.001)
        assertEquals(75.0, RoadmapMath.blockPercent(listOf(true to 3.0, false to 1.0))!!, 0.001)
        assertEquals(100.0, RoadmapMath.blockPercent(listOf(true to 2.0, true to 1.0))!!, 0.001)
    }

    @Test
    fun `an empty block has no percentage to show`() {
        assertNull(RoadmapMath.blockPercent(emptyList()))
        assertNull(RoadmapMath.blockPercent(listOf(false to 0.0)))
    }

    @Test
    fun `the map is the average of its blocks, not the sum`() {
        assertEquals(50.0, RoadmapMath.mapPercent(listOf(100.0, 0.0))!!, 0.001)
        assertEquals(50.0, RoadmapMath.mapPercent(listOf(100.0, null, 0.0))!!, 0.001)
        assertNull(RoadmapMath.mapPercent(listOf(null, null)))
    }

    @Test
    fun `the fill of the box is the percentage as a fraction`() {
        assertEquals(0.5f, RoadmapMath.fillFraction(50.0), 0.001f)
        assertEquals(1f, RoadmapMath.fillFraction(140.0), 0.001f)
        assertEquals(0f, RoadmapMath.fillFraction(null), 0.001f)
    }

    @Test
    fun `percentages print without decimals`() {
        assertEquals("50%", RoadmapMath.format(50.0))
        assertEquals("—", RoadmapMath.format(null))
    }
}
