package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bottom editing toolbar is his to arrange. These tests hold the promises that make that
 * safe: what he picks is what is drawn, the strip can never end up empty, and page navigation /
 * the settings gear never come back into it (they are top-bar controls), even from a stored
 * selection saved before they moved.
 */
class EditorToolbarModelTest {

    @Test
    fun the_default_strip_has_every_button_in_its_default_order() {
        assertEquals(EditorToolbarModel.notesDefault, EditorToolbarModel.ordered(EditorToolbarModel.notesDefault))
        assertTrue(EditorToolbarModel.notesDefault.contains(EditorAction.BOLD))
        assertFalse(EditorToolbarModel.notesDefault.contains(EditorAction.PREV))
        assertFalse(EditorToolbarModel.notesDefault.contains(EditorAction.NEXT))
        assertFalse(EditorToolbarModel.notesDefault.contains(EditorAction.ADD))
        assertFalse(EditorToolbarModel.notesDefault.contains(EditorAction.STYLE))
    }

    @Test
    fun a_saved_selection_round_trips() {
        val chosen = listOf(EditorAction.BOLD, EditorAction.ITALIC, EditorAction.PREV)
        val encoded = EditorToolbarModel.encode(chosen)
        assertEquals(EditorToolbarModel.ordered(chosen), EditorToolbarModel.decode(encoded, EditorToolbarModel.notesDefault))
    }

    @Test
    fun a_saved_selection_is_drawn_in_the_order_he_arranged_it() {
        // Settings spec §2.4A: the toolbar list is reorderable, so the saved
        // order is the drawn order — never reshuffled back to canonical.
        val stored = "redo,bold,colour"
        val decoded = EditorToolbarModel.decode(stored, EditorToolbarModel.notesDefault)
        assertEquals(listOf(EditorAction.REDO, EditorAction.BOLD, EditorAction.COLOUR), decoded)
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
    fun page_controls_and_gear_are_never_drawn_in_the_bottom_toolbar() {
        // A selection stored before the move still decodes (data/backup preserved)...
        val stored = EditorToolbarModel.decode(
            "bold,prev,next,add,style,code,undo", EditorToolbarModel.notesDefault
        )
        assertTrue(stored.contains(EditorAction.PREV))
        assertTrue(stored.contains(EditorAction.CODE))
        // ...but only the editing tools are drawn in the bottom strip: no page controls,
        // no gear, no code tool. Alignment is always drawn, even though this selection
        // was saved before it existed.
        assertEquals(
            listOf(
                EditorAction.ALIGN, EditorAction.BOLD,
                EditorAction.INDENT, EditorAction.OUTDENT, EditorAction.UNDO
            ),
            EditorToolbarModel.editingOnly(stored)
        )
        assertFalse(EditorToolbarModel.notesDefault.contains(EditorAction.CODE))
        assertTrue(EditorToolbarModel.notesDefault.contains(EditorAction.ALIGN))
        assertEquals(
            EditorToolbarModel.notesDefault,
            EditorToolbarModel.editingOnly(EditorToolbarModel.notesDefault)
        )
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
        assertEquals(listOf(EditorAction.UNDERLINE, EditorAction.BOLD), decoded)
        assertTrue(EditorToolbarModel.shortcutText(EditorAction.UNDERLINE).isNotEmpty())
    }
}
