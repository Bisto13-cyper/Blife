package com.blife_os.bisto

import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteInkTest {

    @Test
    fun `a painted stretch is found with its content`() {
        val text = "hello [[r]]red words[[/]] and plain"
        val runs = NoteInkMarkup.runs(text)
        assertEquals(1, runs.size)
        assertEquals(NoteInk.RED, runs[0].ink)
        assertEquals("red words", text.substring(runs[0].contentStart, runs[0].contentEnd))
    }

    @Test
    fun `markers disappear from the visible text`() {
        assertEquals(
            "hello red words and plain",
            NoteInkMarkup.visible("hello [[r]]red words[[/]] and plain")
        )
        assertEquals("no colour here", NoteInkMarkup.visible("no colour here"))
    }

    @Test
    fun `several colours in one note are all found`() {
        val text = "[[g]]a[[/]] middle [[b]]b[[/]]"
        val runs = NoteInkMarkup.runs(text)
        assertEquals(listOf(NoteInk.GREEN, NoteInk.BLUE), runs.map { it.ink })
        assertEquals("a middle b", NoteInkMarkup.visible(text))
    }

    @Test
    fun `painting a selection wraps exactly those words`() {
        val text = "make this red"
        val edit = NoteInkMarkup.paint(text, 5, 9, NoteInk.RED)!!
        assertEquals("make [[r]]this[[/]] red", edit.text)
        assertEquals("this", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }

    @Test
    fun `painting nothing does nothing`() {
        assertNull(NoteInkMarkup.paint("word", 2, 2, NoteInk.BLUE))
    }

    @Test
    fun `a broken marker is left alone instead of eating the note`() {
        val text = "[[r]]never closed"
        assertEquals(0, NoteInkMarkup.runs(text).size)
        assertEquals(text, NoteInkMarkup.visible(text))
    }
}
