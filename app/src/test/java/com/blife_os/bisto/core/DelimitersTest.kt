package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Paired characters: wrapping what he selected, closing what he opens, and never doubling a
 * closer he types over.
 */
class DelimitersTest {

    private val quote = Delimiters.Pair("\"", "\"")
    private val paren = Delimiters.Pair("(", ")")

    @Test
    fun a_selection_is_wrapped_and_stays_selected() {
        val edit = Delimiters.wrap("say hello now", 4, 9, quote)
        assertEquals("say \"hello\" now", edit.text)
        // The wrapped words stay selected, so the toolbar can toggle the pair back off.
        assertEquals(5, edit.selectionStart)
        assertEquals(10, edit.selectionEnd)
        assertEquals("hello", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }

    @Test
    fun typing_a_quote_over_a_selected_word_wraps_it_and_keeps_it_selected() {
        val edit = Delimiters.wrapSelectionWithTyped("say hello now", 4, 9, "\"")!!
        assertEquals("say \"hello\" now", edit.text)
        assertEquals(5, edit.selectionStart)
        assertEquals(10, edit.selectionEnd)
    }

    @Test
    fun typing_an_opening_bracket_over_a_selection_wraps_it() {
        for ((typed, wrapped) in listOf("(" to "(hello)", "[" to "[hello]", "{" to "{hello}", "'" to "'hello'", "`" to "`hello`")) {
            val edit = Delimiters.wrapSelectionWithTyped("say hello now", 4, 9, typed)!!
            assertEquals("say $wrapped now", edit.text)
            assertEquals("hello", edit.text.substring(edit.selectionStart, edit.selectionEnd))
        }
    }

    @Test
    fun typing_over_nothing_selected_does_not_wrap() {
        // Empty selection: normal typing (autoClose) owns it, not the wrap.
        assertNull(Delimiters.wrapSelectionWithTyped("ab", 1, 1, "("))
        assertNull(Delimiters.wrapSelectionWithTyped("ab", 1, 1, "\""))
        // And the empty-selection pair insertion itself is unchanged.
        val edit = Delimiters.wrap("ab", 1, 1, paren)
        assertEquals("a()b", edit.text)
        assertEquals(2, edit.selectionStart)
        assertEquals(2, edit.selectionEnd)
    }

    @Test
    fun typing_a_character_that_opens_no_pair_never_wraps() {
        assertNull(Delimiters.wrapSelectionWithTyped("say hello now", 4, 9, "x"))
        assertNull(Delimiters.wrapSelectionWithTyped("say hello now", 4, 9, ")"))
        assertNull(Delimiters.wrapSelectionWithTyped("say hello now", 4, 9, ""))
        // Markdown markers are toolbar wraps, not typed wraps.
        assertNull(Delimiters.wrapSelectionWithTyped("say hello now", 4, 9, "*"))
    }

    @Test
    fun with_nothing_selected_both_halves_are_written_and_the_caret_sits_between_them() {
        val edit = Delimiters.wrap("ab", 1, 1, paren)
        assertEquals("a()b", edit.text)
        assertEquals(2, edit.selectionStart)
        assertEquals(2, edit.selectionEnd)
    }

    @Test
    fun typing_an_opening_character_writes_the_closing_one_too() {
        val edit = Delimiters.autoClose("ab", 2, "(")
        assertEquals("ab()", edit!!.text)
        assertEquals(3, edit.selectionStart)
    }

    @Test
    fun a_quote_touching_a_word_is_left_alone_so_contractions_still_work() {
        assertNull(Delimiters.autoClose("don", 3, "'"))
        assertNull(Delimiters.autoClose("don", 3, "\""))
        // At the start of a line, or after a space, a quote does open a pair.
        val opened = Delimiters.autoClose("he said ", 8, "\"")
        assertEquals("he said \"\"", opened!!.text)
    }

    @Test
    fun a_bracket_after_a_word_still_opens_and_closes() {
        val edit = Delimiters.autoClose("note", 4, "(")
        assertEquals("note()", edit!!.text)
    }

    @Test
    fun a_character_that_opens_nothing_is_not_touched() {
        assertNull(Delimiters.autoClose("abc", 1, "x"))
        assertNull(Delimiters.autoClose("abc", 1, ""))
    }

    @Test
    fun a_closer_that_is_already_there_is_stepped_over_instead_of_doubled() {
        assertTrue(Delimiters.shouldStepOver("a(b)c", 3, ")"))
        assertFalse(Delimiters.shouldStepOver("abc", 1, ")"))
        assertFalse(Delimiters.shouldStepOver("abc", 1, "x"))
    }

    @Test
    fun backspace_between_two_empty_halves_removes_both() {
        val edit = Delimiters.deletePair("a()b", 2)
        assertEquals("ab", edit!!.text)
        assertEquals(1, edit.selectionStart)
        assertNull(Delimiters.deletePair("ab", 1))
    }

    @Test
    fun every_markdown_marker_that_comes_in_pairs_is_known() {
        listOf("\"", "'", "(", "[", "{", "*", "**", "~~", "`").forEach { marker ->
            assertTrue("$marker is not a known opening", Delimiters.pairFor(marker) != null)
        }
    }
}
