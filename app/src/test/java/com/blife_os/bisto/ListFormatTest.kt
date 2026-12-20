package com.blife_os.bisto

import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.ListStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListFormatTest {

    @Test
    fun `roman numerals count the way a person reads them`() {
        assertEquals("I", ListFormat.roman(1))
        assertEquals("IV", ListFormat.roman(4))
        assertEquals("V", ListFormat.roman(5))
        assertEquals("IX", ListFormat.roman(9))
        assertEquals("XIV", ListFormat.roman(14))
        assertEquals("XL", ListFormat.roman(40))
        assertEquals("4000", ListFormat.roman(4000)) // out of range falls back to digits
    }

    @Test
    fun `a dot list marks every selected line`() {
        val edit = ListFormat.apply("one\ntwo", 0, 7, ListStyle.DOT)
        assertEquals("• one\n• two", edit.text)
    }

    @Test
    fun `numbers start where the writer says`() {
        val edit = ListFormat.apply("a\nb\nc", 0, 5, ListStyle.NUMBER, startNumber = 3)
        assertEquals("3. a\n4. b\n5. c", edit.text)
    }

    @Test
    fun `roman list starts at the chosen number`() {
        val edit = ListFormat.apply("a\nb", 0, 3, ListStyle.ROMAN, startNumber = 3)
        assertEquals("III. a\nIV. b", edit.text)
    }

    @Test
    fun `switching style replaces the marker instead of stacking it`() {
        val dotted = ListFormat.apply("x", 0, 1, ListStyle.DOT).text
        assertEquals("• x", dotted)
        val starred = ListFormat.apply(dotted, 0, dotted.length, ListStyle.STAR).text
        assertEquals("٭ x", starred)
        val roman = ListFormat.apply(starred, 0, starred.length, ListStyle.ROMAN).text
        assertEquals("I. x", roman)
    }

    @Test
    fun `blank lines are left alone`() {
        val edit = ListFormat.apply("a\n\nb", 0, 4, ListStyle.DOT)
        assertEquals("• a\n\n• b", edit.text)
    }

    @Test
    fun `only the line the caret is on is marked`() {
        val text = "first\nsecond"
        val edit = ListFormat.apply(text, 8, 8, ListStyle.RING)
        assertEquals("first\n° second", edit.text)
    }

    @Test
    fun `return inside a numbered list continues the numbering`() {
        val edit = ListFormat.continueList("3. buy milk", 12)
        assertEquals("3. buy milk\n4. ", edit?.text)
    }

    @Test
    fun `return inside a roman list continues with the next numeral`() {
        val edit = ListFormat.continueList("IV. four", 8)
        assertEquals("IV. four\nV. ", edit?.text)
    }

    @Test
    fun `return on a plain line is not a list`() {
        assertNull(ListFormat.continueList("just a sentence", 5))
    }

    @Test
    fun `the selection after a toolbar tap covers the whole block`() {
        val edit = ListFormat.apply("a\nb", 0, 3, ListStyle.DOT)
        assertEquals("• a\n• b", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }
}
