package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PageTransitionTest {

    @Test
    fun `next page travels forward, previous travels backward`() {
        assertEquals(PageTransitionDirection.FORWARD, PageTransition.direction(0, 1))
        assertEquals(PageTransitionDirection.FORWARD, PageTransition.direction(2, 7))
        assertEquals(PageTransitionDirection.BACKWARD, PageTransition.direction(1, 0))
        assertEquals(PageTransitionDirection.BACKWARD, PageTransition.direction(7, 2))
    }

    @Test
    fun `a different page landing on the same index slides in from the front`() {
        // Deleting the current middle page, or the only page being replaced.
        assertEquals(PageTransitionDirection.FORWARD, PageTransition.direction(3, 3))
        assertEquals(PageTransitionDirection.FORWARD, PageTransition.direction(0, 0))
    }

    @Test
    fun `reordering the current page does not slide, however far it moved`() {
        assertEquals(
            PageTransitionDirection.NONE,
            PageTransition.direction(0, 4, samePage = true)
        )
        assertEquals(
            PageTransitionDirection.NONE,
            PageTransition.direction(4, 0, samePage = true)
        )
    }

    @Test
    fun `forward enters from one side and the old page leaves by the other`() {
        assertEquals(1, PageTransition.enterFrom(PageTransitionDirection.FORWARD))
        assertEquals(-1, PageTransition.exitTo(PageTransitionDirection.FORWARD))
        assertEquals(-1, PageTransition.enterFrom(PageTransitionDirection.BACKWARD))
        assertEquals(1, PageTransition.exitTo(PageTransitionDirection.BACKWARD))
        assertEquals(0, PageTransition.enterFrom(PageTransitionDirection.NONE))
        assertEquals(0, PageTransition.exitTo(PageTransitionDirection.NONE))
    }

    @Test
    fun `animations off means an instant page change`() {
        assertEquals(0, PageTransition.durationMs(0f))
        assertEquals(0, PageTransition.durationMs(-1f))
        assertEquals(0, PageTransition.durationMs(Float.NaN))
    }

    @Test
    fun `the system animator scale stretches and shrinks the slide within bounds`() {
        assertEquals(PageTransition.DURATION_MS, PageTransition.durationMs(1f))
        assertEquals(PageTransition.DURATION_MS / 2, PageTransition.durationMs(0.5f))
        assertEquals(PageTransition.DURATION_MS * 2, PageTransition.durationMs(2f))
        // Extreme developer settings are clamped, never a crawl or a flicker.
        assertEquals(PageTransition.DURATION_MS * 2, PageTransition.durationMs(10f))
        assertEquals(PageTransition.DURATION_MS / 4, PageTransition.durationMs(0.1f))
    }
}
