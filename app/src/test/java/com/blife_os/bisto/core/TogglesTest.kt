package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Collapsible blocks: they are plain text, their open/closed state lives in the text so it
 * survives a reload, and their body is reachable both from the screen and for export.
 */
class TogglesTest {

    private val open = "> [!toggle]+ Physics\n> speed\n> acceleration\n> done"
    private val closed = "> [!toggle]- Physics\n> speed\n> acceleration\n> done"

    @Test
    fun a_toggle_is_found_with_its_title_and_state() {
        val block = Toggles.blocks(open).first()
        assertEquals("Physics", block.title)
        assertFalse(block.collapsed)
        assertEquals(0, block.startLine)
        assertEquals(3, block.endLine)
    }

    @Test
    fun a_closed_toggle_reads_as_closed() {
        assertTrue(Toggles.blocks(closed).first().collapsed)
    }

    @Test
    fun closing_a_toggle_rewrites_its_marker_and_leaves_every_other_character_alone() {
        val edit = Toggles.setCollapsed(open, 0, true)!!
        assertEquals(closed, edit.text)
        assertEquals(open, Toggles.setCollapsed(closed, 0, false)!!.text)
    }

    @Test
    fun text_that_is_not_a_toggle_is_left_alone() {
        assertNull(Toggles.setCollapsed("just words", 0, true))
        assertNull(Toggles.setCollapsed(open, 9, true))
        assertTrue(Toggles.blocks("plain note\nwith lines").isEmpty())
    }

    @Test
    fun two_toggles_are_told_apart_by_their_own_lines() {
        val text = open + "\n\n" + closed
        val blocks = Toggles.blocks(text)
        assertEquals(2, blocks.size)
        assertFalse(blocks[0].collapsed)
        assertTrue(blocks[1].collapsed)
    }

    @Test
    fun the_caret_finds_the_toggle_it_is_inside() {
        assertNotNull(Toggles.blockAt(open, 5))
        assertNull(Toggles.blockAt("plain text", 3))
    }

    @Test
    fun a_new_toggle_is_written_at_the_caret_and_left_open_with_the_caret_in_its_body() {
        val edit = Toggles.insert("hello", 5, "Ideas")
        assertTrue(edit.text.contains("> [!toggle]+ Ideas"))
        assertEquals(edit.text.length, edit.selectionStart)
    }

    @Test
    fun the_body_of_a_toggle_can_be_read_for_export() {
        val block = Toggles.blocks(open).first()
        assertEquals(listOf("speed", "acceleration", "done"), Toggles.bodyLines(open, block))
    }

    @Test
    fun line_arithmetic_agrees_with_the_text() {
        assertEquals(0, Toggles.lineOfOffset("a\nb\nc", 0))
        assertEquals(1, Toggles.lineOfOffset("a\nb\nc", 2))
        assertEquals(2, Toggles.lineOfOffset("a\nb\nc", 4))
        assertEquals(0, Toggles.offsetOfLineStart("a\nb\nc", 0))
        assertEquals(2, Toggles.offsetOfLineStart("a\nb\nc", 1))
    }
}

/**
 * How a toggle reads on screen: a chevron and a title, and nothing from a body that is closed.
 */
class ToggleRenderingTest {

    private val openText = "> [!toggle]+ Physics\n> speed\n> acceleration"
    private val closedText = "> [!toggle]- Physics\n> speed\n> acceleration"

    @Test
    fun an_open_toggle_shows_its_title_and_its_body() {
        val rendered = RichText.render(openText)
        assertTrue(rendered.text.contains("Physics"))
        assertTrue(rendered.text.contains("speed"))
    }

    @Test
    fun a_closed_toggle_shows_its_title_and_hides_its_body() {
        val rendered = RichText.render(closedText)
        assertTrue(rendered.text.contains("Physics"))
        assertFalse(rendered.text.contains("speed"))
    }

    @Test
    fun the_marker_itself_is_never_drawn() {
        assertFalse(RichText.render(openText).text.contains("[!toggle]"))
    }

    @Test
    fun the_caret_still_maps_into_a_hidden_body() {
        val rendered = RichText.render(closedText)
        val insideBody = closedText.indexOf("speed") + 2
        val mapped = rendered.origToVisible[insideBody]
        assertTrue(mapped in 0..rendered.text.length)
    }
}
