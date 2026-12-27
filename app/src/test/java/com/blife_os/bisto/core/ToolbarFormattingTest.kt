package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The focused editing actions of the bottom toolbar, at the pure level: colour scope,
 * heading levels, alignment storage, active-format detection, and paired-delimiter wraps.
 */
class ToolbarFormattingTest {

    // ---- text colour scope: selection only, never the block or page ----

    @Test
    fun paint_colours_exactly_the_selection_and_keeps_it_selected() {
        val edit = NoteInkMarkup.paint("one two three", 4, 7, NoteInk.RED)!!
        assertEquals("one [[r]]two[[/]] three", edit.text)
        assertEquals("two", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }

    @Test
    fun paint_with_no_selection_paints_nothing() {
        assertNull(NoteInkMarkup.paint("one two", 4, 4, NoteInk.RED))
    }

    @Test
    fun painting_the_same_colour_again_takes_it_off() {
        val painted = NoteInkMarkup.paint("one two three", 4, 7, NoteInk.RED)!!
        val again = NoteInkMarkup.paint(
            painted.text, painted.selectionStart, painted.selectionEnd, NoteInk.RED
        )!!
        assertEquals("one two three", again.text)
        assertEquals("two", again.text.substring(again.selectionStart, again.selectionEnd))
    }

    @Test
    fun painting_a_different_colour_recolours_instead_of_nesting() {
        val painted = NoteInkMarkup.paint("one two three", 4, 7, NoteInk.RED)!!
        val blue = NoteInkMarkup.paint(
            painted.text, painted.selectionStart, painted.selectionEnd, NoteInk.BLUE
        )!!
        assertEquals("one [[b]]two[[/]] three", blue.text)
        assertEquals(1, NoteInkMarkup.runs(blue.text).size)
    }

    @Test
    fun colour_at_the_caret_waits_for_what_is_typed_next() {
        val edit = NoteInkMarkup.paintCaret("one  three", 4, NoteInk.GREEN)
        assertEquals("one [[g]][[/]] three", edit.text)
        // The caret sits between the halves, so typing lands inside the colour.
        val typed = edit.text.substring(0, edit.selectionStart) + "two" +
            edit.text.substring(edit.selectionStart)
        assertEquals("one [[g]]two[[/]] three", typed)
        assertEquals(NoteInk.GREEN, NoteInkMarkup.runs(typed).single().ink)
    }

    @Test
    fun colour_at_the_caret_inside_another_colour_does_not_nest_markers() {
        val text = "[[r]]one two[[/]]"
        val edit = NoteInkMarkup.paintCaret(text, 9, NoteInk.BLUE)
        val runs = NoteInkMarkup.runs(edit.text)
        assertEquals(listOf(NoteInk.RED, NoteInk.BLUE, NoteInk.RED), runs.map { it.ink })
        assertEquals("one two", NoteInkMarkup.visible(edit.text))
    }

    @Test
    fun clear_removes_only_the_touched_colour() {
        val text = "[[r]]one[[/]] [[b]]two[[/]]"
        val edit = NoteInkMarkup.clear(text, 19, 22)
        assertEquals("[[r]]one[[/]] two", edit.text)
        assertEquals("two", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }

    @Test
    fun clear_at_the_caret_makes_the_next_words_default_ink() {
        val text = "[[r]]one two[[/]]"
        val edit = NoteInkMarkup.clear(text, 9, 9)
        assertEquals("one two", NoteInkMarkup.visible(edit.text))
        val typed = edit.text.substring(0, edit.selectionStart) + "X" +
            edit.text.substring(edit.selectionStart)
        // The typed letter is outside every coloured run.
        assertTrue(NoteInkMarkup.runs(typed).none { run ->
            typed.indexOf('X') in run.contentStart until run.contentEnd
        })
    }

    // ---- headings: Normal / H1 / H2 / H3 set exactly ----

    @Test
    fun set_heading_sets_each_level_and_back_to_normal() {
        assertEquals("# Title", RichText.setHeading("Title", 5, 5, 1).text)
        assertEquals("## Title", RichText.setHeading("# Title", 7, 7, 2).text)
        assertEquals("### Title", RichText.setHeading("## Title", 8, 8, 3).text)
        assertEquals("Title", RichText.setHeading("### Title", 9, 9, 0).text)
        assertEquals("Title", RichText.setHeading("> Title", 7, 7, 0).text)
    }

    @Test
    fun set_heading_keeps_the_selection_on_the_same_words() {
        val edit = RichText.setHeading("hello world", 6, 11, 2)
        assertEquals("## hello world", edit.text)
        assertEquals("world", edit.text.substring(edit.selectionStart, edit.selectionEnd))
        assertEquals(2, RichText.headingLevel(edit.text, edit.selectionStart))
        assertEquals(0, RichText.headingLevel("plain", 2))
    }

    // ---- alignment storage ----

    @Test
    fun alignment_round_trips_and_start_stores_nothing() {
        assertEquals(BlockAlign.START, BlockAlignCodec.parse(""))
        assertEquals("align=center", BlockAlignCodec.encode("", BlockAlign.CENTER))
        assertEquals(BlockAlign.CENTER, BlockAlignCodec.parse("align=center"))
        assertEquals("", BlockAlignCodec.encode("align=center", BlockAlign.START))
    }

    @Test
    fun alignment_preserves_other_block_data() {
        val data = "scale=0.5,align=end"
        assertEquals(BlockAlign.END, BlockAlignCodec.parse(data))
        assertEquals("scale=0.5,align=center", BlockAlignCodec.encode(data, BlockAlign.CENTER))
        assertEquals("scale=0.5", BlockAlignCodec.encode(data, BlockAlign.START))
        assertEquals(BlockAlign.START, BlockAlignCodec.parse("align=sideways"))
    }

    // ---- active formatting state ----

    @Test
    fun active_formats_read_the_caret() {
        val bold = FormatState.detect("a **bold** word", 5, 5)
        assertTrue(bold.bold)
        assertFalse(bold.italic)
        val pending = FormatState.detect("a ****", 4, 4)
        assertTrue(pending.bold)
        val heading = FormatState.detect("## Title", 8, 8)
        assertEquals(2, heading.headingLevel)
        assertTrue(EditorAction.HEADING in heading.activeActions())
        val quote = FormatState.detect("> words", 3, 3)
        assertTrue(quote.quote)
        val inked = FormatState.detect("[[b]]blue[[/]]", 7, 7)
        assertEquals(NoteInk.BLUE, inked.ink)
        val highlighted = FormatState.detect("a ==mark== b", 5, 5)
        assertTrue(highlighted.highlight)
    }

    @Test
    fun active_formats_read_a_selection() {
        val formats = FormatState.detect("a *soft* and ~~gone~~", 2, 8)
        assertTrue(formats.italic)
        assertFalse(formats.strike)
        assertTrue(EditorAction.ITALIC in formats.activeActions())
    }

    // ---- paired delimiters wrap the selection, content and selection preserved ----

    @Test
    fun typing_a_quote_over_a_word_wraps_it() {
        val edit = Delimiters.wrapSelectionWithTyped("say word now", 4, 8, "\"")!!
        assertEquals("say \"word\" now", edit.text)
        assertEquals("word", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }

    @Test
    fun every_paired_delimiter_wraps_a_selection() {
        val cases = mapOf(
            "(" to "(word)", "[" to "[word]", "{" to "{word}",
            "\"" to "\"word\"", "'" to "'word'"
        )
        for ((typed, expected) in cases) {
            val edit = Delimiters.wrapSelectionWithTyped("word", 0, 4, typed)!!
            assertEquals(expected, edit.text)
            assertEquals("word", edit.text.substring(edit.selectionStart, edit.selectionEnd))
        }
    }
}
