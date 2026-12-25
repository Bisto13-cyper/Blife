package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudsTest {

    @Test
    fun `clouds are one comma-separated list, Arabic comma included`() {
        assertEquals(listOf("\uD83D\uDE00", "\u2764\uFE0F"), Clouds.parse("\uD83D\uDE00\u060C \u2764\uFE0F"))
        assertEquals(listOf("\uD83D\uDE00"), Clouds.parse("\uD83D\uDE00, \uD83D\uDE00"))
        assertEquals(emptyList<String>(), Clouds.parse("  "))
    }

    @Test
    fun `adding stops at the limit and never repeats`() {
        var raw = ""
        repeat(Clouds.MAX) { raw = Clouds.add(raw, "\uD83D\uDE00".repeat(1) + if (it % 2 == 0) "" else "") }
        // all the same emoji, so only the first one is kept
        assertEquals(1, Clouds.parse(raw).size)
        var many = ""
        val pool = listOf("\uD83D\uDE00", "\uD83D\uDE02", "\uD83D\uDE0D", "\uD83D\uDE0E", "\uD83E\uDD14", "\uD83D\uDE22", "\uD83D\uDE21", "\uD83E\uDD73", "\uD83D\uDE34")
        pool.forEach { many = Clouds.add(many, it) }
        assertEquals(Clouds.MAX, Clouds.parse(many).size)
        assertTrue(Clouds.isFull(many))
    }

    @Test
    fun `removing one takes exactly that one`() {
        val raw = Clouds.format(listOf("\uD83D\uDE00", "\uD83D\uDE02", "\uD83D\uDE0D"))
        assertEquals(listOf("\uD83D\uDE00", "\uD83D\uDE0D"), Clouds.parse(Clouds.removeAt(raw, 1)))
        assertEquals(listOf("\uD83D\uDE00", "\uD83D\uDE02", "\uD83D\uDE0D"), Clouds.parse(Clouds.removeAt(raw, 9)))
    }

    @Test
    fun `an empty cloud list has no spots`() {
        assertTrue(Clouds.layout(0).isEmpty())
    }

    @Test
    fun `clouds sit across the picture and never off its edge`() {
        (1..Clouds.MAX).forEach { count ->
            val spots = Clouds.layout(count)
            assertEquals(count, spots.size)
            spots.forEach { spot ->
                assertTrue(spot.x in 0f..1f)
                assertTrue(spot.scale in 0.6f..1.2f)
                assertTrue(spot.y in -0.2f..0.2f)
            }
            // left to right, in order
            assertEquals(spots.map { it.x }.sorted(), spots.map { it.x })
        }
    }

    @Test
    fun `the first cloud is the biggest, so the group reads as coming out of the face`() {
        val spots = Clouds.layout(4)
        assertTrue(spots.first().scale > spots.last().scale)
        assertFalse(spots.first().scale > 1.2f)
    }
}
