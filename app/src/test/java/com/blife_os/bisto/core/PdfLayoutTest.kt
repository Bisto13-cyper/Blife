package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A PDF page never cuts a line in half and never runs off the bottom of the sheet.
 */
class PdfLayoutTest {

    private val measure: (String) -> Float = { it.length.toFloat() }

    @Test
    fun words_are_wrapped_at_the_width_and_kept_whole() {
        val lines = PdfLayout.wrap("one two three four", 9f, measure)
        assertEquals(listOf("one two", "three", "four"), lines)
        assertTrue(lines.all { it.length <= 9 })
    }

    @Test
    fun a_word_wider_than_the_page_is_broken_rather_than_run_off_it() {
        val lines = PdfLayout.wrap("abcdefghijkl", 5f, measure)
        assertTrue(lines.all { it.length <= 5 })
        assertEquals("abcdefghijkl", lines.joinToString(""))
    }

    @Test
    fun empty_text_still_gives_one_empty_line() {
        assertEquals(listOf(""), PdfLayout.wrap("", 10f, measure))
    }

    @Test
    fun rows_are_handed_out_to_pages_without_splitting_any() {
        val rows = (1..10).map { PdfLayout.Row("line $it", 10f) }
        val pages = PdfLayout.paginate(rows, pageHeight = 35f)
        assertEquals(4, pages.size)
        assertEquals(rows, pages.flatten())
        pages.forEach { page ->
            assertTrue(page.sumOf { it.height.toDouble() } <= 35.0)
        }
    }

    @Test
    fun nothing_is_dropped_however_long_the_note_is() {
        val rows = (1..500).map { PdfLayout.Row("line $it", 12f) }
        val pages = PdfLayout.paginate(rows, pageHeight = 700f)
        assertEquals(500, pages.flatten().size)
        assertTrue(pages.all { it.isNotEmpty() })
    }

    @Test
    fun an_empty_note_makes_no_pages() {
        assertTrue(PdfLayout.paginate(emptyList(), 100f).isEmpty())
    }
}
