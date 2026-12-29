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

/**
 * Nested toggles (spec §8): quote depth is the hierarchy, closing a toggle hides every
 * descendant, and reopening restores each nested toggle's own state.
 */
class NestedTogglesTest {

    private val nested = "> [!toggle]+ Physics\n" +
        "> speed\n" +
        "> > [!toggle]- Mechanics\n" +
        "> > velocity\n" +
        "> > > [!toggle]+ Deep\n" +
        "> > > buried\n" +
        "> waves\n" +
        "\n" +
        "> [!toggle]+ Maths\n" +
        "> algebra"

    @Test
    fun nested_headers_read_their_depth_title_and_state() {
        val blocks = Toggles.blocks(nested)
        assertEquals(4, blocks.size)
        assertEquals(1, blocks[0].depth)
        assertEquals(2, blocks[1].depth)
        assertEquals("Mechanics", blocks[1].title)
        assertTrue(blocks[1].collapsed)
        assertEquals(3, blocks[2].depth)
        // The parent's range covers its whole subtree; the sibling starts after the blank.
        assertEquals(6, blocks[0].endLine)
        assertEquals(8, blocks[3].startLine)
    }

    @Test
    fun adjacent_sibling_toggles_are_not_merged() {
        val text = "> [!toggle]- A\n> a\n> [!toggle]+ B\n> b"
        val blocks = Toggles.blocks(text)
        assertEquals(2, blocks.size)
        assertEquals(1, blocks[0].endLine)
        assertEquals(3, blocks[1].endLine)
    }

    @Test
    fun the_caret_finds_the_deepest_toggle_it_is_inside() {
        val inDeep = nested.indexOf("buried")
        assertEquals("Deep", Toggles.blockAt(nested, inDeep)?.title)
        val inParentBody = nested.indexOf("waves")
        assertEquals("Physics", Toggles.blockAt(nested, inParentBody)?.title)
    }

    @Test
    fun closing_a_parent_hides_all_descendants_and_reopening_restores_them() {
        val closed = Toggles.setCollapsed(nested, 0, true)!!.text
        val renderedClosed = RichText.render(closed)
        assertTrue(renderedClosed.text.contains("Physics"))
        assertFalse(renderedClosed.text.contains("speed"))
        assertFalse(renderedClosed.text.contains("Mechanics"))
        assertFalse(renderedClosed.text.contains("velocity"))
        assertFalse(renderedClosed.text.contains("Deep"))
        assertFalse(renderedClosed.text.contains("waves"))
        // The sibling toggle after the blank line is untouched.
        assertTrue(renderedClosed.text.contains("Maths"))
        assertTrue(renderedClosed.text.contains("algebra"))
        // Only the parent's marker character changed; every other character survives.
        assertEquals(nested.replaceFirst("[!toggle]+", "[!toggle]-"), closed)

        val reopened = Toggles.setCollapsed(closed, 0, false)!!.text
        assertEquals(nested, reopened)
        val rendered = RichText.render(reopened)
        assertTrue(rendered.text.contains("Mechanics"))
        // Mechanics kept its own closed state through the parent's close/reopen.
        assertFalse(rendered.text.contains("velocity"))
        assertFalse(rendered.text.contains("Deep"))
        assertTrue(rendered.text.contains("waves"))
    }

    @Test
    fun a_nested_toggle_opens_and_closes_by_its_own_marker() {
        // Mechanics is the depth-2 header on line 2, closed in the fixture.
        val opened = Toggles.setCollapsed(nested, 2, false)!!.text
        assertEquals(nested.replaceFirst("> > [!toggle]-", "> > [!toggle]+"), opened)
        assertTrue(RichText.render(opened).text.contains("velocity"))
        // And it closes again, byte for byte.
        assertEquals(nested, Toggles.setCollapsed(opened, 2, true)!!.text)
    }

    @Test
    fun indent_grows_level_by_level_and_is_capped() {
        val states = Toggles.lineStates(nested)
        assertEquals(0, states[0].indentLevel) // Physics header
        assertEquals(1, states[1].indentLevel) // its body, under the title
        assertEquals(1, states[2].indentLevel) // Mechanics header
        assertEquals(2, states[3].indentLevel) // Mechanics body
        assertEquals(2, states[4].indentLevel) // Deep header
        assertEquals(1, states[6].indentLevel) // parent body resumes

        val deep = (1..9).joinToString("\n") { depth ->
            "> ".repeat(depth) + "[!toggle]+ L$depth"
        }
        val rendered = RichText.render(deep)
        val markers = rendered.toggleMarkers
        assertEquals(9, markers.size)
        // Marker offsets step right, then stop at the cap instead of marching off-page.
        val indents = markers.map { it.visibleOffset - rendered.text.lastIndexOf('\n', it.visibleOffset - 1) - 1 }
        assertEquals(listOf(0, 3, 6, 9, 12, 15, 18, 18, 18), indents)
    }

    @Test
    fun markers_carry_their_line_and_state_for_the_tap_target() {
        val rendered = RichText.render(nested)
        // Deep's marker is hidden with Mechanics closed, so only three markers draw.
        assertEquals(listOf(0, 2, 8), rendered.toggleMarkers.map { it.startLine })
        assertEquals(listOf(false, true, false), rendered.toggleMarkers.map { it.collapsed })
        assertEquals(listOf(0, 1, 0), rendered.toggleMarkers.map { it.level })
        for (marker in rendered.toggleMarkers) {
            assertTrue(rendered.text[marker.visibleOffset] in "▸▾")
        }
        assertTrue(
            rendered.spans.any { it.kind == SpanKind.TOGGLE_MARKER }
        )
    }

    @Test
    fun offset_maps_stay_monotonic_through_nesting_and_hiding() {
        for (sample in listOf(nested, Toggles.setCollapsed(nested, 0, true)!!.text)) {
            val rendered = RichText.render(sample)
            assertEquals(sample.length + 1, rendered.origToVisible.size)
            assertEquals(rendered.text.length + 1, rendered.visibleToOrig.size)
            for (i in 1..sample.length) {
                assertTrue(rendered.origToVisible[i] >= rendered.origToVisible[i - 1])
                assertTrue(rendered.origToVisible[i] in 0..rendered.text.length)
            }
            for (i in 1 until rendered.visibleToOrig.size) {
                assertTrue(rendered.visibleToOrig[i] >= rendered.visibleToOrig[i - 1])
                assertTrue(rendered.visibleToOrig[i] in 0..sample.length)
            }
            assertEquals(rendered.text.length, rendered.origToVisible[sample.length])
        }
    }

    @Test
    fun nested_body_lines_lose_every_quote_marker_but_keep_formatting() {
        val text = "> [!toggle]+ A\n> > [!toggle]+ B\n> > **bold** body"
        val rendered = RichText.render(text)
        assertFalse(rendered.text.contains(">"))
        assertTrue(rendered.text.contains("bold body"))
        assertTrue(rendered.spans.any { it.kind == SpanKind.BOLD })
    }
}
