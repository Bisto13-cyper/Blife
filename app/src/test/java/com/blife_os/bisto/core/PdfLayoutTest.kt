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

    @Test
    fun assemble_covers_every_page_with_a_break_between() {
        val rows = PdfLayout.assemble("My note", listOf("first page", "second page", "third"))
        assertEquals(PdfRowKind.TITLE, rows.first().kind)
        assertEquals("My note", rows.first().text)
        assertEquals(2, rows.count { it.kind == PdfRowKind.PAGE_BREAK })
        assertEquals(
            listOf("first page", "second page", "third"),
            rows.filter { it.kind == PdfRowKind.TEXT }.map { it.text }
        )
    }

    @Test
    fun assemble_classifies_the_lines_a_page_is_made_of() {
        val page = listOf(
            "# Big", "## Mid", "### Small", "> quoted", "- [ ] open", "- [x] done",
            "• bullet", "- dash bullet", "1. numbered", "────",
            "| a | b |", "| --- | --- |", "| 1 | 2 |",
            "![a cat](images/1.png)", "[report.pdf](attachments/report.pdf)", "plain"
        ).joinToString("\n")
        val rows = PdfLayout.assemble("", listOf(page))
        val kinds = rows.map { it.kind }
        assertEquals(
            listOf(
                PdfRowKind.HEADING, PdfRowKind.HEADING, PdfRowKind.HEADING, PdfRowKind.QUOTE,
                PdfRowKind.CHECK, PdfRowKind.CHECK, PdfRowKind.BULLET, PdfRowKind.BULLET,
                PdfRowKind.NUMBERED, PdfRowKind.DIVIDER, PdfRowKind.TABLE, PdfRowKind.TABLE,
                PdfRowKind.IMAGE, PdfRowKind.ATTACHMENT, PdfRowKind.TEXT
            ),
            kinds
        )
        assertEquals(listOf(1, 2, 3), rows.take(3).map { it.level })
        assertEquals(false, rows[4].checked)
        assertEquals(true, rows[5].checked)
        assertEquals("open", rows[4].text)
        assertEquals("a  |  b", rows[10].text)
        assertEquals("a cat", rows[12].text)
        assertEquals("images/1.png", rows[12].target)
        assertEquals("report.pdf", rows[13].text)
        assertEquals("attachments/report.pdf", rows[13].target)
    }

    @Test
    fun assemble_strips_inline_markers_but_keeps_the_words() {
        val page = "**bold** *italic* <u>under</u> ~~gone~~ ==lit== `code` " +
            "[[r]]red[[/]] [label](https://example.com)"
        val row = PdfLayout.assemble("", listOf(page)).single()
        // Backticks are literal text since code formatting was removed (2026-12-31).
        assertEquals("bold italic under gone lit `code` red label", row.text)
    }

    @Test
    fun assemble_renders_mentions_as_live_title_never_the_raw_token() {
        val ref = EntityRef(EntityKind.NOTE, "abc-123")
        val page = "see ${Mentions.token(ref)} now"
        val row = PdfLayout.assemble("", listOf(page)) { "Plan" }.single()
        assertEquals("see @Plan now", row.text)
        val unresolved = PdfLayout.assemble("", listOf(page)).single()
        assertEquals("see @note now", unresolved.text)
    }

    @Test
    fun assemble_expands_a_toggle_and_honours_an_inner_page_break() {
        val page = "> [!toggle]- Physics\n> speed\n\n--- page ---\n\nafter"
        val rows = PdfLayout.assemble("", listOf(page))
        assertEquals(PdfRowKind.HEADING, rows[0].kind)
        assertEquals("Physics", rows[0].text)
        assertEquals("speed", rows[1].text)
        assertEquals(1, rows.count { it.kind == PdfRowKind.PAGE_BREAK })
        assertEquals("after", rows.last().text)
    }

    @Test
    fun assembled_rows_still_paginate_without_loss() {
        val pages = (1..5).map { "page $it\n\n" + (1..40).joinToString("\n") { "line $it" } }
        val rows = PdfLayout.assemble("T", pages)
        val sheets = PdfLayout.paginate(rows, pageHeight = 700f)
        assertEquals(rows, sheets.flatten())
    }
}
