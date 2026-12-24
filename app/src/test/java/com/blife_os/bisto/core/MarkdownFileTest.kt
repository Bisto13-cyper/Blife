package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A note can leave the app as a Markdown file and come back as the same note.
 */
class MarkdownFileTest {

    @Test
    fun a_note_exports_with_its_title_as_the_first_heading() {
        val text = MarkdownFile.export("Physics", listOf("speed\n\nacceleration"))
        assertTrue(text.startsWith("# Physics\n\n"))
        assertTrue(text.contains("speed"))
    }

    @Test
    fun the_file_ends_with_exactly_one_newline() {
        val text = MarkdownFile.export("T", listOf("body\n\n"))
        assertTrue(text.endsWith("body\n"))
        assertTrue(!text.endsWith("\n\n"))
    }

    @Test
    fun a_note_comes_back_with_the_same_title_and_pages() {
        val pages = listOf("one\n\n- a\n- b", "two\n\n| x | y |\n| --- | --- |\n| 1 | 2 |")
        val exported = MarkdownFile.export("My note", pages)
        val back = MarkdownFile.import(exported)
        assertEquals("My note", back.title)
        assertEquals(pages, back.pages)
    }

    @Test
    fun several_pages_stay_several_pages() {
        val pages = listOf("first", "second", "third")
        val back = MarkdownFile.import(MarkdownFile.export("T", pages))
        assertEquals(3, back.pages.size)
        assertEquals("second", back.pages[1])
    }

    @Test
    fun a_file_without_a_heading_keeps_every_line_as_content() {
        val back = MarkdownFile.import("just text\n\nmore text\n")
        assertEquals("", back.title)
        assertEquals(1, back.pages.size)
        assertTrue(back.pages[0].contains("just text"))
    }

    @Test
    fun windows_line_endings_do_not_survive_the_round_trip_as_stray_characters() {
        val back = MarkdownFile.import("a\r\nb\r\n\r\nc")
        assertTrue(!back.pages[0].contains("\r"))
    }

    @Test
    fun toggles_and_tables_are_written_as_the_text_they_are() {
        val page = "> [!toggle]+ Physics\n> speed\n\n| a | b |\n| --- | --- |\n| 1 | 2 |"
        val back = MarkdownFile.import(MarkdownFile.export("T", listOf(page)))
        assertEquals(page, back.pages[0])
    }

    @Test
    fun the_pictures_a_note_uses_are_listed_and_web_images_are_not() {
        val page = "![a](images/1.png)\n\n![b](https://example.com/x.png)\n\n![c](images/2.jpg)"
        assertEquals(listOf("images/1.png", "images/2.jpg"), MarkdownFile.imageTargets(page))
    }

    @Test
    fun constructs_without_an_editor_are_named_rather_than_dropped() {
        val text = "<div>raw</div>\n\n[^1]: a footnote\n\n[ref]: https://example.com"
        val named = MarkdownFile.unsupported(text)
        assertTrue(named.contains("html"))
        assertTrue(named.contains("footnote"))
        assertTrue(named.contains("reference-link"))
        // and the text itself is still all there
        val back = MarkdownFile.import(text)
        assertTrue(back.pages[0].contains("<div>raw</div>"))
    }
}
