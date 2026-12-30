package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Undo and redo cover structural work too: a table, a new block and a closed toggle all come back
 * exactly as they were, and a fresh edit after an undo throws the redo branch away.
 */
class StructuralUndoTest {

    private fun value(text: String, caret: Int) = UndoStack.Snapshot(text, caret, caret)

    @Test
    fun inserting_a_table_is_one_undo_step_that_restores_the_text_and_the_caret() {
        val stack = UndoStack()
        val before = value("hello", 5)
        stack.record(before, now = 1_000, force = true)
        val edit = Tables.create(before.text, 5, rows = 2, columns = 2)
        val after = value(edit.text, edit.selectionStart)

        val back = stack.undo(after)
        assertNotNull(back)
        assertEquals("hello", back!!.text)
        assertEquals(5, back.start)
    }

    @Test
    fun closing_a_toggle_comes_back_open_and_redo_closes_it_again() {
        val stack = UndoStack()
        val open = value("> [!toggle]+ Physics\n> speed", 3)
        stack.record(open, now = 2_000, force = true)
        val edit = Toggles.setCollapsed(open.text, 0, collapsed = true)
        assertNotNull(edit)
        val closed = value(edit!!.text, edit.selectionStart)
        assertTrue(closed.text.contains("[!toggle]-"))

        val back = stack.undo(closed)
        assertNotNull(back)
        assertTrue(back!!.text.contains("[!toggle]+"))

        val forward = stack.redo(value(back.text, back.start))
        assertNotNull(forward)
        assertTrue(forward!!.text.contains("[!toggle]-"))
    }

    @Test
    fun a_new_block_is_its_own_step_even_when_it_follows_a_keystroke() {
        val stack = UndoStack()
        stack.record(value("one", 3), now = 3_000)
        val edit = Blocks.insertAt("one", 3)
        stack.record(value(edit.text, edit.selectionStart), now = 3_010, force = true)
        assertEquals(2, stack.undoDepth)
    }

    @Test
    fun a_fresh_edit_after_an_undo_throws_the_redo_branch_away() {
        val stack = UndoStack()
        stack.record(value("a", 1), now = 4_000, force = true)
        stack.record(value("ab", 2), now = 4_010, force = true)
        assertTrue(stack.canUndo)
        stack.undo(value("abc", 3))
        assertTrue(stack.canRedo)
        stack.record(value("ab", 2), now = 4_020, force = true)
        assertFalse(stack.canRedo)
    }

    @Test
    fun a_table_cell_change_can_be_taken_back_one_step_at_a_time() {
        val stack = UndoStack()
        val page = "| a | b |\n| --- | --- |\n| c | d |"
        val table = Tables.tables(page).single()
        stack.record(value(page, 0), now = 5_000, force = true)
        val first = Tables.setCell(page, table, 0, 0, "x")
        assertNotNull(first)
        val afterFirst = value(first!!.text, first.selectionStart)
        val second = Tables.setCell(afterFirst.text, Tables.tables(afterFirst.text).single(), 1, 1, "y")
        assertNotNull(second)
        stack.record(afterFirst, now = 5_010, force = true)
        val afterSecond = value(second!!.text, second.selectionStart)

        val backOne = stack.undo(afterSecond)
        assertNotNull(backOne)
        assertEquals("x", Tables.tables(backOne!!.text).single().cell(0, 0))
        assertEquals("d", Tables.tables(backOne.text).single().cell(1, 1))
    }

    @Test
    fun data_only_style_change_is_one_undo_step() {
        // A table colour / merge / image crop change records the same
        // text with the block data from before; undo returns that
        // data, redo returns the new data, text untouched throughout.
        val stack = UndoStack()
        val text = "| a | b |"
        val before = UndoStack.Snapshot(
            text, 0, 0, mapOf("t1" to "tableBg=#111111")
        )
        stack.record(before, now = 1_000, force = true)
        val after = UndoStack.Snapshot(
            text, 0, 0,
            mapOf("t1" to "tableBg=#222222,tableMerge=0.0.1.2")
        )
        val back = stack.undo(after)
        assertEquals(text, back!!.text)
        assertEquals(mapOf("t1" to "tableBg=#111111"), back.blockData)
        val forward = stack.redo(back)
        assertEquals(text, forward!!.text)
        assertEquals(after.blockData, forward.blockData)
    }

    @Test
    fun style_and_text_steps_undo_in_the_order_they_happened() {
        val stack = UndoStack()
        val plain = UndoStack.Snapshot("hello", 5, 5, mapOf("i1" to "scale=1"))
        stack.record(plain, now = 1_000, force = true)
        // Crop the image (data only), then type.
        val cropped = plain.copy(blockData = mapOf("i1" to "scale=1,crop=100-0-900-1000"))
        stack.record(cropped, now = 2_000, force = true)
        val typed = cropped.copy(text = "hello!", start = 6, end = 6)
        val untyped = stack.undo(typed)!!
        assertEquals("hello", untyped.text)
        assertEquals(cropped.blockData, untyped.blockData)
        val uncropped = stack.undo(untyped)!!
        assertEquals("hello", uncropped.text)
        assertEquals(mapOf("i1" to "scale=1"), uncropped.blockData)
    }

    @Test
    fun snapshot_without_block_data_means_unrecorded_not_cleared() {
        val stack = UndoStack()
        stack.record(value("hello", 5), now = 1_000, force = true)
        val back = stack.undo(
            UndoStack.Snapshot("hello!", 6, 6, mapOf("t1" to "tableBg=#111111"))
        )!!
        assertTrue(back.blockData.isEmpty())
    }
}
