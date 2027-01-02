package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 4 contextual editing: the selection contract (long-press
 * selects by stable block id, a normal tap never opens the toolbar,
 * tap outside / scroll / edit dismiss per settings, the accessible
 * alternative always works), the supported action lists, the
 * interactions settings codec, divider tap-selection/deletion, and
 * deleted-object data matching for undo.
 */
class ObjectEditingTest {

    private val on = InteractionSettings()
    private val table = ObjectSelectionState()
        .onLongPress("table-1", ObjectKind.TABLE, on)

    @Test
    fun long_press_selects_by_stable_block_id() {
        assertEquals(ObjectSelection("table-1", ObjectKind.TABLE), table.selected)
        assertTrue(table.isSelected("table-1"))
        assertFalse(table.isSelected("table-2"))
    }

    @Test
    fun long_press_another_object_transfers_selection() {
        val moved = table.onLongPress("image-9", ObjectKind.IMAGE, on)
        assertEquals(ObjectSelection("image-9", ObjectKind.IMAGE), moved.selected)
    }

    @Test
    fun normal_tap_never_selects() {
        // Tapping an unselected table/image (cell editing, image tap)
        // opens nothing.
        assertNull(ObjectSelectionState().onTap("table-1").selected)
        assertNull(ObjectSelectionState().onTap(null).selected)
    }

    @Test
    fun tap_outside_dismisses_and_tap_on_selected_keeps() {
        assertNull(table.onTap(null).selected)
        assertNull(table.onTap("some-text-block").selected)
        // Tapping another object dismisses; it does not select it.
        assertNull(table.onTap("image-9").selected)
        // Tapping the selected object (its cells, its toolbar) keeps it.
        assertEquals(table.selected, table.onTap("table-1").selected)
    }

    @Test
    fun scroll_and_edit_dismiss_only_when_settings_say_so() {
        assertNull(table.onScroll(on).selected)
        assertNull(table.onTextEdit(on).selected)
        val keep = InteractionSettings(dismissOnScroll = false, dismissOnEdit = false)
        assertEquals(table.selected, table.onScroll(keep).selected)
        assertEquals(table.selected, table.onTextEdit(keep).selected)
    }

    @Test
    fun long_press_disabled_still_has_the_accessible_alternative() {
        val off = InteractionSettings(longPressEnabled = false)
        assertNull(
            ObjectSelectionState().onLongPress("table-1", ObjectKind.TABLE, off).selected
        )
        // TalkBack custom action / menu button selects regardless.
        assertEquals(
            ObjectSelection("table-1", ObjectKind.TABLE),
            ObjectSelectionState().onAccessibleSelect("table-1", ObjectKind.TABLE).selected
        )
    }

    @Test
    fun selection_clears_when_the_block_leaves_the_page() {
        assertEquals(
            table.selected,
            table.retainOnly(setOf("table-1", "other")).selected
        )
        assertNull(table.retainOnly(setOf("other")).selected)
        assertNull(table.dismiss().selected)
    }

    @Test
    fun only_supported_actions_are_offered() {
        // Merge and crop are real now (spans/crop window in block data).
        assertEquals(
            listOf(
                ObjectAction.ADD_ROW, ObjectAction.ADD_COLUMN,
                ObjectAction.REMOVE_ROW, ObjectAction.REMOVE_COLUMN,
                ObjectAction.ALIGN_COLUMN, ObjectAction.TABLE_COLORS,
                ObjectAction.MERGE_RIGHT, ObjectAction.MERGE_DOWN,
                ObjectAction.UNMERGE,
                ObjectAction.MOVE_UP, ObjectAction.MOVE_DOWN,
                ObjectAction.DELETE
            ),
            ObjectActions.forKind(ObjectKind.TABLE)
        )
        assertEquals(
            listOf(
                ObjectAction.REPLACE_IMAGE,
                ObjectAction.RESIZE_NARROWER, ObjectAction.RESIZE_WIDER,
                ObjectAction.ALIGN_START, ObjectAction.ALIGN_CENTER,
                ObjectAction.ALIGN_END, ObjectAction.EDIT_DESCRIPTION,
                ObjectAction.CROP_IMAGE,
                ObjectAction.MOVE_UP, ObjectAction.MOVE_DOWN,
                ObjectAction.DELETE
            ),
            ObjectActions.forKind(ObjectKind.IMAGE)
        )
    }

    @Test
    fun interaction_settings_round_trip_and_tolerate_garbage() {
        val settings = InteractionSettings(
            longPressEnabled = false, dismissOnScroll = true, dismissOnEdit = false
        )
        assertEquals(settings, InteractionSettings.decode(settings.encode()))
        assertEquals(InteractionSettings(), InteractionSettings.decode(null))
        assertEquals(InteractionSettings(), InteractionSettings.decode(""))
        assertEquals(InteractionSettings(), InteractionSettings.decode("junk"))
        // A partial value keeps defaults for the missing fields.
        assertEquals(
            InteractionSettings(longPressEnabled = false),
            InteractionSettings.decode("0")
        )
        assertEquals(InteractionSettings(), settings.restored())
    }

    // ---------- divider object ----------

    private val divider = ListFormat.DIVIDER.repeat(26)
    private val text = "above\n$divider\nbelow"

    @Test
    fun tap_on_a_divider_selects_the_whole_object() {
        // Anywhere on the stored line, the selection is exactly it.
        assertEquals(6 until 32, DividerObject.selectionAt(text, 6))
        assertEquals(6 until 32, DividerObject.selectionAt(text, 20))
        assertEquals(6 until 32, DividerObject.selectionAt(text, 32))
        // Taps on the words around it select no divider.
        assertNull(DividerObject.selectionAt(text, 2))
        assertNull(DividerObject.selectionAt(text, 35))
        assertNull(DividerObject.selectionAt("plain words", 3))
    }

    @Test
    fun tap_selection_excludes_indent_and_adjacent_lines() {
        val indented = "above\n  $divider\nbelow"
        assertEquals(8 until 34, DividerObject.selectionAt(indented, 20))
        assertEquals(divider, indented.substring(8, 34))
    }

    @Test
    fun whole_selection_is_exact() {
        assertTrue(DividerObject.isWholeSelected(text, 6, 32))
        assertFalse(DividerObject.isWholeSelected(text, 6, 31))
        assertFalse(DividerObject.isWholeSelected(text, 5, 32))
        assertFalse(DividerObject.isWholeSelected(text, 6, 6))
        assertFalse(DividerObject.isWholeSelected(text, 0, text.length))
    }

    @Test
    fun delete_at_a_divider_removes_it_whole_and_closes_up() {
        val edit = DividerObject.deleteAt(text, 20)!!
        assertEquals("above\nbelow", edit.text)
        assertEquals(6, edit.selectionStart)
        // A lone divider block deletes to empty; neighbours never merge
        // into its stored row.
        assertEquals("", DividerObject.deleteAt(divider, 3)!!.text)
        assertEquals(
            "below",
            DividerObject.deleteAt("$divider\nbelow", 3)!!.text
        )
        assertEquals(
            "above",
            DividerObject.deleteAt("above\n$divider", 10)!!.text
        )
        assertNull(DividerObject.deleteAt(text, 2))
    }

    @Test
    fun adjacent_dividers_delete_one_at_a_time() {
        val pair = "above\n$divider\n$divider\nbelow"
        assertEquals(
            "above\n$divider\nbelow",
            DividerObject.deleteAt(pair, 10)!!.text
        )
        assertEquals(
            "above\n$divider\nbelow",
            DividerObject.deleteAt(pair, 40)!!.text
        )
    }

    // ---------- deleted-object data restore (undo) ----------

    @Test
    fun deleted_data_returns_to_the_recreated_block_at_its_position() {
        val remembered = DeletedObjectData.Remembered(
            kind = "TABLE", content = "| a |\n\n", data = "colors", index = 1
        )
        val candidates = listOf(
            DeletedObjectData.Candidate("x", "TEXT", "words\n\n", ""),
            DeletedObjectData.Candidate("new-id", "TABLE", "| a |\n\n", ""),
            DeletedObjectData.Candidate("dup", "TABLE", "| a |\n\n", "")
        )
        assertEquals("new-id", DeletedObjectData.match(remembered, candidates)?.id)
    }

    @Test
    fun deleted_data_falls_back_to_first_exact_match() {
        val remembered = DeletedObjectData.Remembered(
            kind = "IMAGE", content = "![a](x.png)\n\n", data = "meta", index = 5
        )
        val candidates = listOf(
            DeletedObjectData.Candidate("img", "IMAGE", "![a](x.png)\n\n", ""),
            DeletedObjectData.Candidate("other", "IMAGE", "![b](y.png)\n\n", "")
        )
        assertEquals("img", DeletedObjectData.match(remembered, candidates)?.id)
    }

    @Test
    fun deleted_data_never_overwrites_or_invents() {
        val remembered = DeletedObjectData.Remembered(
            kind = "TABLE", content = "| a |\n\n", data = "colors", index = 0
        )
        // A block that already has data keeps it.
        assertNull(
            DeletedObjectData.match(
                remembered,
                listOf(DeletedObjectData.Candidate("t", "TABLE", "| a |\n\n", "own"))
            )
        )
        // Different content/kind: nothing restored.
        assertNull(
            DeletedObjectData.match(
                remembered,
                listOf(DeletedObjectData.Candidate("t", "TEXT", "| a |\n\n", ""))
            )
        )
        // Nothing remembered, nothing restored.
        assertNull(
            DeletedObjectData.match(
                remembered.copy(data = ""),
                listOf(DeletedObjectData.Candidate("t", "TABLE", "| a |\n\n", ""))
            )
        )
    }

    @Test
    fun merge_and_crop_are_offered_in_contextual_toolbars() {
        assertTrue(ObjectAction.MERGE_RIGHT in ObjectActions.table)
        assertTrue(ObjectAction.MERGE_DOWN in ObjectActions.table)
        assertTrue(ObjectAction.UNMERGE in ObjectActions.table)
        assertTrue(ObjectAction.CROP_IMAGE in ObjectActions.image)
        assertFalse(ObjectAction.CROP_IMAGE in ObjectActions.table)
        assertFalse(ObjectAction.MERGE_RIGHT in ObjectActions.image)
    }

    @Test
    fun long_press_duration_defaults_to_system_and_round_trips() {
        // Default and pre-duration stored values: system timeout.
        assertEquals(
            InteractionSettings.SYSTEM_DURATION,
            InteractionSettings().longPressDurationMs
        )
        assertNull(InteractionSettings().customLongPressMs)
        assertEquals(
            InteractionSettings.SYSTEM_DURATION,
            InteractionSettings.decode("1|0|1").longPressDurationMs
        )
        val custom = InteractionSettings(longPressDurationMs = 250)
        assertEquals(250L, custom.customLongPressMs)
        assertEquals(custom, InteractionSettings.decode(custom.encode()))
        // Nonsense durations fall back to system, flags still read.
        val decoded = InteractionSettings.decode("0|1|1|99999")
        assertFalse(decoded.longPressEnabled)
        assertEquals(
            InteractionSettings.SYSTEM_DURATION, decoded.longPressDurationMs
        )
        assertEquals(
            InteractionSettings.SYSTEM_DURATION,
            InteractionSettings.decode("1|1|1|abc").longPressDurationMs
        )
        // Restore returns to system.
        assertEquals(
            InteractionSettings.SYSTEM_DURATION,
            custom.restored().longPressDurationMs
        )
    }
}
