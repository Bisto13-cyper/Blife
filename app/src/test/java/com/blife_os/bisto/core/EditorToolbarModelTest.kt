package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The strip under the page is his to arrange. These tests hold the two promises that make that
 * safe: what he picks is what is drawn, and the strip can never lose the page controls or end up
 * empty, which would leave a page with no tools at all.
 */
class EditorToolbarModelTest {

    @Test
    fun the_default_strip_has_every_button_in_canonical_order() {
        assertEquals(EditorToolbarModel.notesDefault, EditorToolbarModel.ordered(EditorToolbarModel.notesDefault))
        assertTrue(EditorToolbarModel.notesDefault.contains(EditorAction.BOLD))
        assertTrue(EditorToolbarModel.notesDefault.contains(EditorAction.PREV))
    }

    @Test
    fun a_saved_selection_round_trips() {
        val chosen = listOf(EditorAction.BOLD, EditorAction.ITALIC, EditorAction.PREV)
        val encoded = EditorToolbarModel.encode(chosen)
        assertEquals(EditorToolbarModel.ordered(chosen), EditorToolbarModel.decode(encoded, EditorToolbarModel.notesDefault))
    }

    @Test
    fun a_saved_selection_is_drawn_in_canonical_order_whatever_the_order_it_was_saved_in() {
        val stored = "redo,bold,colour"
        val decoded = EditorToolbarModel.decode(stored, EditorToolbarModel.notesDefault)
        assertEquals(listOf(EditorAction.COLOUR, EditorAction.BOLD, EditorAction.REDO), decoded)
    }

    @Test
    fun junk_in_the_store_falls_back_to_the_full_strip() {
        assertEquals(EditorToolbarModel.ordered(EditorToolbarModel.notesDefault), EditorToolbarModel.decode("", EditorToolbarModel.notesDefault))
        assertEquals(EditorToolbarModel.ordered(EditorToolbarModel.notesDefault), EditorToolbarModel.decode(null, EditorToolbarModel.notesDefault))
        assertEquals(EditorToolbarModel.ordered(EditorToolbarModel.notesDefault), EditorToolbarModel.decode("nonsense,,,", EditorToolbarModel.notesDefault))
    }

    @Test
    fun unknown_keys_are_dropped_and_the_known_ones_kept() {
        assertEquals(listOf(EditorAction.BOLD), EditorToolbarModel.decode("bold,wat", EditorToolbarModel.notesDefault))
    }

    @Test
    fun toggling_adds_and_removes() {
        val start = listOf(EditorAction.BOLD, EditorAction.PREV)
        val added = EditorToolbarModel.toggle(start, EditorAction.UNDO)
        assertTrue(added.contains(EditorAction.UNDO))
        val removed = EditorToolbarModel.toggle(added, EditorAction.UNDO)
        assertFalse(removed.contains(EditorAction.UNDO))
        assertEquals(start, removed)
    }

    @Test
    fun the_page_controls_cannot_be_removed() {
        EditorToolbarModel.alwaysOn.forEach { action ->
            val start = listOf(EditorAction.BOLD, action)
            assertTrue("$action was removable", EditorToolbarModel.toggle(start, action).contains(action))
        }
    }

    @Test
    fun the_last_button_cannot_be_removed() {
        val only = listOf(EditorAction.BOLD)
        assertEquals(only, EditorToolbarModel.toggle(only, EditorAction.BOLD))
    }

    @Test
    fun every_action_has_a_mark_to_show_in_the_settings_list() {
        EditorAction.values().forEach { action ->
            assertTrue("${action.key} has no mark", EditorToolbarModel.shortcutText(action).isNotEmpty())
        }
    }

    @Test
    fun a_page_can_be_found_by_its_number_and_out_of_range_clamps() {
        val text = "one\n" + NotePages.MARKER + "\ntwo\n" + NotePages.MARKER + "\nthree"
        assertEquals(3, NotePages.count(text))
        val first = NotePages.startOf(text, 0)
        val last = NotePages.startOf(text, 2)
        assertTrue(first < last)
        assertEquals(first, NotePages.startOf(text, -5))
        assertEquals(last, NotePages.startOf(text, 99))
    }

    @Test
    fun underlineIsARealButtonInTheDefaultStrip() {
        assertTrue(EditorToolbarModel.notesDefault.contains(EditorAction.UNDERLINE))
        assertEquals(EditorAction.UNDERLINE, EditorToolbarModel.byKey("underline"))
        val decoded = EditorToolbarModel.decode(
            EditorToolbarModel.encode(listOf(EditorAction.UNDERLINE, EditorAction.BOLD)),
            EditorToolbarModel.notesDefault
        )
        assertEquals(listOf(EditorAction.BOLD, EditorAction.UNDERLINE), decoded)
        assertTrue(EditorToolbarModel.shortcutText(EditorAction.UNDERLINE).isNotEmpty())
    }
}
