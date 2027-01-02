package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page read as blocks, so a new block can be put between two existing ones instead of only
 * at the very end.
 */
class BlocksTest {

    @Test
    fun paragraphs_separated_by_a_blank_line_are_separate_blocks() {
        val blocks = Blocks.blocks("one\ntwo\n\nthree")
        assertEquals(2, blocks.size)
        assertEquals(Blocks.Kind.TEXT, blocks[0].kind)
        assertEquals(0, blocks[0].startLine)
        assertEquals(1, blocks[0].endLine)
        assertEquals(3, blocks[1].startLine)
    }

    @Test
    fun a_table_is_one_block_however_many_rows_it_has() {
        val text = "intro\n\n| a | b |\n| --- | --- |\n| c | d |\n\noutro"
        val table = Blocks.blocks(text).firstOrNull { it.kind == Blocks.Kind.TABLE }
        assertNotNull(table)
        assertEquals(2, table!!.startLine)
        assertEquals(4, table.endLine)
    }

    @Test
    fun a_toggle_keeps_its_body_in_the_same_block() {
        val text = "> [!toggle]+ Physics\n> speed\n> acceleration\n\nafter"
        val toggle = Blocks.blocks(text).first()
        assertEquals(Blocks.Kind.TOGGLE, toggle.kind)
        assertEquals(0, toggle.startLine)
        assertEquals(2, toggle.endLine)
    }

    @Test
    fun a_block_can_be_put_between_two_existing_blocks() {
        val text = "one\ntwo"
        val edit = Blocks.insertAt(text, text.indexOf("two"))
        assertEquals("one\n\ntwo", edit.text)
        assertEquals("", edit.text.split("\n")[1])
        assertEquals(2, Blocks.blocks(edit.text).size)
    }

    @Test
    fun the_caret_lands_on_the_new_empty_line() {
        val text = "one\n\ntwo"
        val edit = Blocks.insertAt(text, text.indexOf("two"))
        val line = Toggles.lineOfOffset(edit.text, edit.selectionStart)
        assertEquals("", edit.text.split("\n")[line])
    }

    @Test
    fun a_caret_inside_a_paragraph_splits_it_in_two() {
        val text = "hello world"
        val edit = Blocks.insertAt(text, 5)
        assertEquals(3, edit.text.split("\n").size)
        assertTrue(edit.text.startsWith("hello\n"))
    }

    @Test
    fun an_empty_line_that_is_already_there_is_used_instead_of_adding_another() {
        val text = "one\n\n\ntwo"
        val edit = Blocks.insertAt(text, text.indexOf("two"))
        assertEquals(text, edit.text)
        assertEquals(5, edit.selectionStart)
    }

    @Test
    fun the_block_under_the_caret_is_found() {
        val text = "one\n\n| a | b |\n| --- | --- |\n| c | d |\n\noutro"
        val block = Blocks.blockAt(text, text.indexOf("c |"))
        assertEquals(Blocks.Kind.TABLE, block?.kind)
    }
}
