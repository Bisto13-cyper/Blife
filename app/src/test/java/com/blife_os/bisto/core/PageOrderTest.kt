package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Page order and the swipe that turns pages. The rules that matter: one gesture makes at most one
 * page, the last page cannot be deleted, and a page number on screen is always believable.
 */
class PageOrderTest {

    private val pages = listOf("a", "b", "c")

    @Test
    fun moving_a_page_keeps_every_page() {
        assertEquals(listOf("c", "a", "b"), PageOrder.moved(pages, 2, 0))
        assertEquals(pages, PageOrder.moved(pages, 1, 1))
        assertEquals(pages, PageOrder.moved(pages, 9, 0))
    }

    @Test
    fun a_duplicate_lands_right_after_the_page_it_copied() {
        assertEquals(listOf("a", "b", "b", "c"), PageOrder.duplicated(pages, 1))
        assertEquals(pages, PageOrder.duplicated(pages, 5))
    }

    @Test
    fun the_last_page_is_never_removed() {
        assertEquals(listOf("a"), PageOrder.removed(listOf("a"), 0))
        assertEquals(listOf("a", "c"), PageOrder.removed(pages, 1))
    }

    @Test
    fun a_swipe_forward_inside_the_notebook_turns_the_page_without_creating_one() {
        val swipe = PageOrder.swipe(count = 3, index = 0, forward = true, now = 1000, lastCreatedAt = 0)
        assertEquals(1, swipe!!.targetIndex)
        assertEquals(false, swipe.createPage)
    }

    @Test
    fun a_swipe_forward_past_the_last_page_asks_for_one_new_page() {
        val swipe = PageOrder.swipe(count = 3, index = 2, forward = true, now = 1000, lastCreatedAt = 0)
        assertTrue(swipe!!.createPage)
        assertEquals(3, swipe.targetIndex)
    }

    @Test
    fun a_second_swipe_inside_the_guard_window_creates_nothing() {
        val swipe = PageOrder.swipe(count = 3, index = 2, forward = true, now = 1000, lastCreatedAt = 800)
        assertNull(swipe)
    }

    @Test
    fun swiping_back_from_the_first_page_does_nothing_at_all() {
        assertNull(PageOrder.swipe(count = 3, index = 0, forward = false, now = 1000, lastCreatedAt = 0))
    }

    @Test
    fun swiping_back_inside_the_notebook_turns_back_without_creating() {
        val swipe = PageOrder.swipe(count = 3, index = 2, forward = false, now = 1000, lastCreatedAt = 0)
        assertEquals(1, swipe!!.targetIndex)
        assertEquals(false, swipe.createPage)
    }

    @Test
    fun the_page_counter_never_reads_zero_or_more_than_the_total() {
        assertEquals("1 / 1", PageOrder.label(0, 0))
        assertEquals("1 / 3", PageOrder.label(-2, 3))
        assertEquals("3 / 3", PageOrder.label(7, 3))
        assertEquals("2 / 3", PageOrder.label(1, 3))
    }
}
