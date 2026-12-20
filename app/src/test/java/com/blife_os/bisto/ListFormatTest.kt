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
        assertEquals("4000", ListFormat.roman(4000))
    }

    @Test
    fun `a dot list marks every selected line`() {
        val edit = ListFormat.apply("one\ntwo", 0, 7, ListStyle.DOT)
        assertEquals("•  one\n•  two", edit.text)
    }

    @Test
    fun `numbers start where the writer says`() {
        val edit = ListFormat.apply("a\nb\nc", 0, 5, ListStyle.NUMBER, startNumber = 3)
        assertEquals("3.  a\n4.  b\n5.  c", edit.text)
    }

    @Test
    fun `switching style replaces the marker instead of stacking it`() {
        val dotted = ListFormat.apply("x", 0, 1, ListStyle.DOT).text
        val starred = ListFormat.apply(dotted, 0, dotted.length, ListStyle.STAR).text
        assertEquals("٭  x", starred)
        val roman = ListFormat.apply(starred, 0, starred.length, ListStyle.ROMAN).text
        assertEquals("I.  x", roman)
    }

    // --- the auto formatting that runs while he types ---

    @Test
    fun `typing 1 dot turns into a numbered item on its own`() {
        val edit = ListFormat.autoFormat("", "1.", 2)!!
        assertEquals("1.  ", edit.text)
        assertEquals(4, edit.selectionStart)
    }

    @Test
    fun `typing a roman numeral turns into a roman item`() {
        val edit = ListFormat.autoFormat("", "I.", 2)!!
        assertEquals("I.  ", edit.text)
    }

    @Test
    fun `typing a bullet turns into a bullet item`() {
        val edit = ListFormat.autoFormat("", "•", 1)!!
        assertEquals("•  ", edit.text)
        val star = ListFormat.autoFormat("", "٭", 1)!!
        assertEquals("٭  ", star.text)
    }

    @Test
    fun `ordinary prose is never touched`() {
        assertNull(ListFormat.autoFormat("hello", "hello world", 11))
        assertNull(ListFormat.autoFormat("", "a", 1))
    }

    @Test
    fun `return carries a bullet to the next line`() {
        val before = "•  buy milk"
        val after = "$before\n"
        val edit = ListFormat.autoFormat(before, after, after.length)!!
        assertEquals("•  buy milk\n•  ", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
    }

    @Test
    fun `return carries the numbering on`() {
        val before = "3.  three"
        val after = "$before\n"
        val edit = ListFormat.autoFormat(before, after, after.length)!!
        assertEquals("3.  three\n4.  ", edit.text)
    }

    @Test
    fun `return carries roman numerals on`() {
        val before = "IV.  four"
        val after = "$before\n"
        val edit = ListFormat.autoFormat(before, after, after.length)!!
        assertEquals("IV.  four\nV.  ", edit.text)
    }

    @Test
    fun `return on an empty item ends the list`() {
        val before = "•  buy milk\n•  "
        val after = "$before\n"
        val edit = ListFormat.autoFormat(before, after, after.length)!!
        assertEquals("•  buy milk\n\n", edit.text)
    }

    @Test
    fun `three dashes draw one long thin line`() {
        val edit = ListFormat.autoFormat("ab\n--", "ab\n---", 7)!!
        val lines = edit.text.split("\n")
        assertEquals("ab", lines[0])
        assertEquals(26, lines[1].length)
        assertEquals(ListFormat.DIVIDER, lines[1].take(1))
    }

    @Test
    fun `a second space after a marker does not add a third gap`() {
        val edit = ListFormat.autoFormat("1.  ", "1.   ", 5)!!
        assertEquals("1.  ", edit.text)
    }

    @Test
    fun `nothing changes when the text is the same`() {
        assertNull(ListFormat.autoFormat("same", "same", 4))
    }

    @Test
    fun `a drawn divider is recognised as one`() {
        assertEquals(true, ListFormat.isDividerLine("─".repeat(26)))
        assertEquals(false, ListFormat.isDividerLine("---"))
        assertEquals(false, ListFormat.isDividerLine("text"))
    }
}
