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
    fun go_to_page_accepts_only_a_real_page_number() {
        assertEquals(0, PageOrder.goToIndex("1", 3))
        assertEquals(2, PageOrder.goToIndex("3", 3))
        assertEquals(1, PageOrder.goToIndex(" 2 ", 3))
        assertEquals(0, PageOrder.goToIndex("01", 3))
        // Arabic-Indic digits are page numbers too.
        assertEquals(1, PageOrder.goToIndex("٢", 3))
        assertEquals(2, PageOrder.goToIndex("۳", 3))
    }

    @Test
    fun go_to_page_refuses_anything_that_names_no_page() {
        // Null = stay put: never clamped onto a neighbouring page, never a crash.
        listOf("", " ", "0", "-1", "4", "99", "two", "2.0", "2a", "+2", "99999999999999999999")
            .forEach { input ->
                assertNull("input '$input'", PageOrder.goToIndex(input, 3))
            }
        assertNull(PageOrder.goToIndex("1", 0))
    }

    @Test
    fun a_duplicate_is_titled_original_copy() {
        assertEquals(
            "Shopping (Copy)",
            PageOrder.copyTitle("Shopping", "Untitled Page", "(Copy)")
        )
        assertEquals(
            "Untitled Page (Copy)",
            PageOrder.copyTitle("", "Untitled Page", "(Copy)")
        )
        assertEquals(
            "Untitled Page (Copy)",
            PageOrder.copyTitle("   ", "Untitled Page", "(Copy)")
        )
        // A copy of a copy says so instead of impersonating the original.
        assertEquals(
            "Shopping (Copy) (Copy)",
            PageOrder.copyTitle("Shopping (Copy)", "Untitled Page", "(Copy)")
        )
        assertEquals("صفحة بدون عنوان (نسخة)", PageOrder.copyTitle("", "صفحة بدون عنوان", "(نسخة)"))
    }

    @Test
    fun titles_are_stored_trimmed_and_blank_means_untitled() {
        assertEquals("Shopping", PageOrder.cleanTitle("  Shopping  "))
        assertEquals("", PageOrder.cleanTitle("   "))
        assertEquals("one line", PageOrder.cleanTitle("one\nline"))
        assertEquals("Untitled Page", PageOrder.displayTitle("", "Untitled Page"))
        assertEquals("Shopping", PageOrder.displayTitle(" Shopping ", "Untitled Page"))
    }

    @Test
    fun deleting_the_current_page_lands_on_an_adjacent_valid_page() {
        // Middle: the next page slides into its place.
        assertEquals(1, PageOrder.indexAfterDelete(countBefore = 3, deletedIndex = 1, currentIndex = 1))
        // Last: step back to the new last page.
        assertEquals(1, PageOrder.indexAfterDelete(countBefore = 3, deletedIndex = 2, currentIndex = 2))
        // First: the old second page is now first.
        assertEquals(0, PageOrder.indexAfterDelete(countBefore = 3, deletedIndex = 0, currentIndex = 0))
        // Only page: its fresh empty replacement sits at 0.
        assertEquals(0, PageOrder.indexAfterDelete(countBefore = 1, deletedIndex = 0, currentIndex = 0))
    }

    @Test
    fun deleting_another_page_keeps_the_same_page_current() {
        // Deleted before the current page: same page, index shifts down.
        assertEquals(1, PageOrder.indexAfterDelete(countBefore = 4, deletedIndex = 0, currentIndex = 2))
        // Deleted after the current page: nothing moves.
        assertEquals(1, PageOrder.indexAfterDelete(countBefore = 4, deletedIndex = 3, currentIndex = 1))
    }

    @Test
    fun reordering_keeps_the_same_page_current_and_only_changes_order() {
        // The moved page itself is current: it stays current at its new index.
        assertEquals(2, PageOrder.indexAfterMove(count = 4, currentIndex = 0, from = 0, to = 2))
        assertEquals(0, PageOrder.indexAfterMove(count = 4, currentIndex = 2, from = 2, to = 0))
        // Another page crosses the current one: index follows, identity does not change.
        assertEquals(1, PageOrder.indexAfterMove(count = 4, currentIndex = 2, from = 0, to = 3))
        assertEquals(2, PageOrder.indexAfterMove(count = 4, currentIndex = 1, from = 3, to = 0))
        // A move that does not cross the current page leaves it exactly where it was.
        assertEquals(3, PageOrder.indexAfterMove(count = 4, currentIndex = 3, from = 0, to = 1))
        // Out-of-range moves change nothing.
        assertEquals(1, PageOrder.indexAfterMove(count = 4, currentIndex = 1, from = 9, to = 0))
        assertEquals(1, PageOrder.indexAfterMove(count = 4, currentIndex = 1, from = 1, to = 1))
        // Order itself: every page survives, only positions change.
        assertEquals(listOf("b", "c", "a"), PageOrder.moved(pages, 0, 2))
        assertEquals(pages.toSet(), PageOrder.moved(pages, 2, 0).toSet())
    }

    @Test
    fun move_up_and_down_stop_at_the_ends() {
        assertNull(PageOrder.moveTarget(count = 3, index = 0, delta = -1))
        assertEquals(0, PageOrder.moveTarget(count = 3, index = 1, delta = -1))
        assertEquals(2, PageOrder.moveTarget(count = 3, index = 1, delta = +1))
        assertNull(PageOrder.moveTarget(count = 3, index = 2, delta = +1))
        assertNull(PageOrder.moveTarget(count = 1, index = 0, delta = +1))
    }

    @Test
    fun automatic_page_names_come_from_position_and_custom_names_stay() {
        assertTrue(PageOrder.isAutoTitle(""))
        assertTrue(PageOrder.isAutoTitle("  "))
        assertTrue(PageOrder.isAutoTitle("Page 3"))
        assertTrue(PageOrder.isAutoTitle("صفحة 2"))
        assertTrue(PageOrder.isAutoTitle("Untitled Page"))
        assertEquals(false, PageOrder.isAutoTitle("Shopping"))
        assertEquals(false, PageOrder.isAutoTitle("Page 3 notes"))
        assertEquals(false, PageOrder.isAutoTitle("Shopping (Copy)"))
        // Renumbering on reorder is just deriving the name from the new index.
        assertEquals("Page 1", PageOrder.displayTitle("", 0, "Page 1"))
        assertEquals("Page 3", PageOrder.displayTitle("", 2, "Page 3"))
        assertEquals("Page 3", PageOrder.displayTitle("Page 1", 2, "Page 3"))
        assertEquals("Shopping", PageOrder.displayTitle("Shopping", 2, "Page 3"))
    }

    @Test
    fun deleting_several_pages_lands_on_a_valid_surviving_page() {
        // Current survives: same page, index shifts past deleted pages before it.
        assertEquals(1, PageOrder.indexAfterDeleteMany(5, setOf(0, 1), currentIndex = 3))
        // Current deleted: the next survivor slides into view.
        assertEquals(1, PageOrder.indexAfterDeleteMany(5, setOf(1, 2), currentIndex = 2))
        // Current and everything after it deleted: previous survivor.
        assertEquals(1, PageOrder.indexAfterDeleteMany(5, setOf(2, 3, 4), currentIndex = 4))
        // Everything deleted: the fresh empty replacement at 0.
        assertEquals(0, PageOrder.indexAfterDeleteMany(3, setOf(0, 1, 2), currentIndex = 1))
        // Nothing (valid) deleted: unchanged.
        assertEquals(2, PageOrder.indexAfterDeleteMany(4, emptySet(), currentIndex = 2))
        assertEquals(2, PageOrder.indexAfterDeleteMany(4, setOf(9), currentIndex = 2))
        // Unselected pages are the survivors, in order.
        assertEquals(0, PageOrder.indexAfterDeleteMany(4, setOf(1, 2, 3), currentIndex = 0))
    }

    @Test
    fun a_list_drag_can_take_the_bottom_page_straight_to_the_top() {
        val row = 72f
        assertEquals(0, PageOrder.dragTargetIndex(from = 4, dragOffsetPx = -4 * row, row, count = 5))
        assertEquals(4, PageOrder.dragTargetIndex(from = 0, dragOffsetPx = 4 * row, row, count = 5))
        // Half a row is the tipping point; less than that stays.
        assertEquals(2, PageOrder.dragTargetIndex(from = 2, dragOffsetPx = row * 0.4f, row, count = 5))
        assertEquals(3, PageOrder.dragTargetIndex(from = 2, dragOffsetPx = row * 0.6f, row, count = 5))
        // Clamped to the list, never past either end.
        assertEquals(0, PageOrder.dragTargetIndex(from = 1, dragOffsetPx = -99 * row, row, count = 5))
        assertEquals(4, PageOrder.dragTargetIndex(from = 3, dragOffsetPx = 99 * row, row, count = 5))
        assertEquals(1, PageOrder.dragTargetIndex(from = 1, dragOffsetPx = 50f, 0f, count = 5))
    }

    @Test
    fun the_page_counter_never_reads_zero_or_more_than_the_total() {
        assertEquals("1 / 1", PageOrder.label(0, 0))
        assertEquals("1 / 3", PageOrder.label(-2, 3))
        assertEquals("3 / 3", PageOrder.label(7, 3))
        assertEquals("2 / 3", PageOrder.label(1, 3))
    }
}
