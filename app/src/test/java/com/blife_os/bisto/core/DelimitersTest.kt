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
    fun a_selection_is_wrapped_and_the_caret_lands_after_it() {
        val edit = Delimiters.wrap("say hello now", 4, 9, quote)
        assertEquals("say \"hello\" now", edit.text)
        assertEquals("say \"hello\"".length, edit.selectionStart)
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
