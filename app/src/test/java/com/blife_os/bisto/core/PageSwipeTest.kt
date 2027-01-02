package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The full-page swipe decision. The gesture code fires this at most once
 * per drag and must always call the *current* page callbacks: in 0.48.0
 * the pointerInput block captured the first composition's onNext/
 * onPrevious (its keys never changed between short pages), so the second
 * swipe in a row re-ran the first turn and the page never advanced again.
 */
class PageSwipeTest {

    private val threshold = 72f

    private fun turn(
        vertical: Boolean = false,
        atTop: Boolean = true,
        atBottom: Boolean = false,
        totalX: Float = 0f,
        totalY: Float = 0f
    ) = PageSwipe.turn(vertical, atTop, atBottom, totalX, totalY, threshold)

    @Test
    fun horizontal_left_is_next_and_right_is_previous() {
        assertEquals(1, turn(totalX = -100f))
        assertEquals(-1, turn(totalX = 100f))
    }

    @Test
    fun horizontal_needs_more_than_the_threshold() {
        assertEquals(0, turn(totalX = -threshold))
        assertEquals(0, turn(totalX = threshold))
        assertEquals(1, turn(totalX = -threshold - 1f))
    }

    @Test
    fun horizontal_must_be_clearly_sideways() {
        // A mostly-vertical drag is a scroll, never a page turn.
        assertEquals(0, turn(totalX = -100f, totalY = 100f))
        assertEquals(0, turn(totalX = -100f, totalY = -80f))
        assertEquals(1, turn(totalX = -100f, totalY = 60f))
    }

    @Test
    fun vertical_turns_only_at_the_scrolled_edge() {
        assertEquals(1, turn(vertical = true, atBottom = true, totalY = -100f))
        assertEquals(0, turn(vertical = true, atBottom = false, totalY = -100f))
        assertEquals(-1, turn(vertical = true, atTop = true, totalY = 100f))
        assertEquals(0, turn(vertical = true, atTop = false, totalY = 100f))
    }

    @Test
    fun vertical_must_be_clearly_up_or_down() {
        assertEquals(0, turn(vertical = true, atBottom = true, totalX = 100f, totalY = -100f))
        assertEquals(1, turn(vertical = true, atBottom = true, totalX = 40f, totalY = -100f))
    }

    @Test
    fun the_same_swipe_decides_the_same_way_on_every_page() {
        // Two identical swipes in a row must both be turns; the UI half of
        // the 0.48.0 bug was calling the previous page's callback for the
        // second one, which this decision alone cannot express.
        repeat(3) { assertEquals(1, turn(totalX = -120f)) }
        repeat(3) { assertEquals(-1, turn(totalX = 120f)) }
    }
}
