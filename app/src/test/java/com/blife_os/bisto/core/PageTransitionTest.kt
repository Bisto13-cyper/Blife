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
    fun `a slow drag settles by progress past the threshold`() {
        val width = 1000f
        // Dragged left past 35%: next. Short of it: back to the same page.
        assertEquals(1, PageTransition.settleDirection(-400f, width, 0f, true, true))
        assertEquals(0, PageTransition.settleDirection(-300f, width, 0f, true, true))
        assertEquals(-1, PageTransition.settleDirection(400f, width, 0f, true, true))
        assertEquals(0, PageTransition.settleDirection(300f, width, 0f, true, true))
        assertEquals(0, PageTransition.settleDirection(0f, width, 0f, true, true))
    }

    @Test
    fun `release velocity wins over drag distance`() {
        val width = 1000f
        // A short quick flick turns the page.
        assertEquals(1, PageTransition.settleDirection(-80f, width, -900f, true, true))
        assertEquals(-1, PageTransition.settleDirection(80f, width, 900f, true, true))
        // A quick flick back cancels a long drag.
        assertEquals(0, PageTransition.settleDirection(-600f, width, 900f, true, true))
        assertEquals(0, PageTransition.settleDirection(600f, width, -900f, true, true))
    }

    @Test
    fun `a drag towards a missing page always settles back`() {
        val width = 1000f
        assertEquals(0, PageTransition.settleDirection(600f, width, 2000f, false, true))
        assertEquals(0, PageTransition.settleDirection(-600f, width, -2000f, true, false))
        assertEquals(0, PageTransition.settleDirection(-600f, 0f, -2000f, true, true))
    }

    @Test
    fun `dragging towards a missing page rubber-bands instead of sliding away`() {
        val width = 1000f
        // First page dragged right: resisted and capped well under a canvas.
        val resisted = PageTransition.clampDragOffset(800f, width, hasPrevious = false, hasNext = true)
        assertEquals(250f, resisted)
        // Towards a real neighbour the page follows the finger, one canvas at most.
        assertEquals(-500f, PageTransition.clampDragOffset(-500f, width, true, true))
        assertEquals(-1000f, PageTransition.clampDragOffset(-1400f, width, true, true))
        assertEquals(0f, PageTransition.clampDragOffset(100f, 0f, true, true))
    }

    @Test
    fun `settle duration follows remaining distance and fling speed`() {
        val width = 1000f
        assertEquals(0, PageTransition.settleDurationMs(500f, width, 0f, baseMs = 0))
        // Half the canvas left at rest: half the ordinary slide.
        assertEquals(140, PageTransition.settleDurationMs(500f, width, 0f, baseMs = 280))
        // A fast fling completes sooner, but never as a flicker.
        assertEquals(160, PageTransition.settleDurationMs(900f, width, -2000f, baseMs = 280))
        assertEquals(90, PageTransition.settleDurationMs(10f, width, 0f, baseMs = 280))
        assertEquals(280, PageTransition.settleDurationMs(1000f, width, 0f, baseMs = 280))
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
