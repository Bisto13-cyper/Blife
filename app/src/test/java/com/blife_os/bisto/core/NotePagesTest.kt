package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pages inside one note, and the table rows the editor now draws. */
class NotePagesTest {

    @Test
    fun aPlainNoteIsOnePage() {
        assertEquals(1, NotePages.count("just words"))
        assertEquals(1, NotePages.pageAt("just words", 5))
    }

    @Test
    fun aBreakMakesASecondPage() {
        val text = "one\n${NotePages.MARKER}\ntwo"
        assertEquals(2, NotePages.count(text))
        assertEquals(1, NotePages.pageAt(text, 1))
        assertEquals(2, NotePages.pageAt(text, text.length))
    }

    @Test
    fun theArrowsWalkBetweenPages() {
        val text = "one\n${NotePages.MARKER}\ntwo\n${NotePages.MARKER}\nthree"
        val second = NotePages.jump(text, 0, forward = true)
        assertEquals(2, NotePages.pageAt(text, second))
        val third = NotePages.jump(text, second, forward = true)
        assertEquals(3, NotePages.pageAt(text, third))
        val back = NotePages.jump(text, third, forward = false)
        assertEquals(2, NotePages.pageAt(text, back))
    }

    @Test
    fun theFirstPageHasNothingBeforeIt() {
        val text = "one\n${NotePages.MARKER}\ntwo"
        assertEquals(0, NotePages.jump(text, 0, forward = false))
    }

    @Test
    fun addingAPagePutsTheCaretOnIt() {
        val edit = NotePages.addPage("one", 3)
        assertTrue(edit.text.contains(NotePages.MARKER))
        assertEquals(2, NotePages.pageAt(edit.text, edit.selectionStart))
        assertEquals(2, NotePages.count(edit.text))
    }

    @Test
    fun aBreakLineIsDrawnAsARule() {
        assertEquals(LineKind.DIVIDER, RichText.render(NotePages.MARKER).lines.first().kind)
    }

    @Test
    fun aTableRowIsDrawnAsATableRow() {
        val rendered = RichText.render("| a | b |")
        assertEquals(LineKind.TABLE, rendered.lines.first().kind)
        assertEquals("| a | b |", rendered.text)
    }

    @Test
    fun theTableButtonDropsATwoByTwoSkeleton() {
        val edit = RichText.insertTable("hello", 5)
        assertEquals("hello\n|  |  |\n|  |  |\n", edit.text)
        // A table is rows on one page, not a page break.
        assertEquals(1, NotePages.count(edit.text))
    }
}
