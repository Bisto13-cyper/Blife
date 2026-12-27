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
    fun a_toggle_exports_as_a_heading_and_plain_text_and_tables_stay_tables() {
        val page = "> [!toggle]- Physics\n> speed\n\n| a | b |\n| --- | --- |\n| 1 | 2 |"
        val exported = MarkdownFile.export("T", listOf(page))
        assertTrue(!exported.contains("[!toggle]"))
        val back = MarkdownFile.import(exported)
        assertEquals("## Physics\nspeed\n\n| a | b |\n| --- | --- |\n| 1 | 2 |", back.pages[0])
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

    @Test
    fun app_furniture_is_translated_to_portable_markdown() {
        val page = "• one\n° two\n٭ three\n\n────\n\n[[r]]red[[/]] and <u>under</u>"
        val exported = MarkdownFile.export("T", listOf(page))
        assertTrue(exported.contains("- one\n- two\n- three"))
        assertTrue(exported.contains("\n---\n"))
        assertTrue(exported.contains("red and <u>under</u>"))
        assertTrue(!exported.contains("[[r]]"))
    }

    @Test
    fun image_targets_pass_through_the_rewrite() {
        val page = "![cat](images/1.png)\n\nsee ![dog](images/2.png) inline"
        val exported = MarkdownFile.export("T", listOf(page)) { "files/" + it.substringAfterLast("/") }
        assertTrue(exported.contains("![cat](files/1.png)"))
        assertTrue(exported.contains("![dog](files/2.png)"))
    }

    @Test
    fun export_warnings_name_every_loss_and_stay_quiet_when_faithful() {
        val page = "> [!toggle]- T\n> [[r]]red[[/]]\n\n• item\n\n![c](images/1.png)"
        val codes = MarkdownFile.exportWarnings("T", listOf(page, "second")).map { it.substringBefore(":") }
        assertTrue(codes.containsAll(listOf("ink-colours", "toggle-state", "custom-bullets", "image-layout", "page-breaks")))
        assertTrue(MarkdownFile.exportWarnings("T", listOf("plain **bold** text")).isEmpty())
    }

    @Test
    fun a_rich_note_round_trips_with_title_pages_and_text() {
        val pages = listOf(
            "## Section\n\n- [ ] milk\n- [x] eggs\n\n> quoted\n\n" +
                "see [site](https://example.com) and <u>under</u>\n\n![cat](images/1.png)",
            "| a | b |\n| --- | --- |\n| 1 | 2 |"
        )
        val back = MarkdownFile.import(MarkdownFile.export("Rich note", pages))
        assertEquals("Rich note", back.title)
        assertEquals(pages, back.pages)
        assertEquals(listOf("images/1.png"), back.imageTargets)
    }

    @Test
    fun import_keeps_frontmatter_and_html_as_text_and_says_so() {
        val text = "---\ntitle: Hi\ntags: [a]\n---\n\n# Real title\n\n<div>raw</div>\n\n![c](pics/1.png)\n"
        val back = MarkdownFile.import(text)
        assertEquals("Real title", back.title)
        assertTrue(back.pages[0].contains("title: Hi"))
        assertTrue(back.pages[0].contains("<div>raw</div>"))
        val codes = back.warnings.map { it.substringBefore(":") }
        assertTrue(codes.containsAll(listOf("frontmatter", "html", "relative-images")))
        assertEquals(listOf("pics/1.png"), back.imageTargets)
    }

    @Test
    fun underline_is_not_reported_as_raw_html() {
        val back = MarkdownFile.import("# T\n\n<u>under</u> text\n")
        assertTrue(back.warnings.none { it.startsWith("html:") })
        assertTrue(!MarkdownFile.unsupported("<u>x</u>").contains("html"))
    }

    @Test
    fun a_leading_divider_is_not_mistaken_for_frontmatter() {
        val back = MarkdownFile.import("---\n\njust a divider above\n")
        assertTrue(back.warnings.none { it.startsWith("frontmatter:") })
        assertTrue(back.pages[0].contains("just a divider"))
    }
}
