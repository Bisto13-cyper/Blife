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
    fun mentions_export_as_live_title_text_never_the_raw_token() {
        val ref = EntityRef(EntityKind.PERSON, "abc-123")
        val page = "ask ${Mentions.token(ref)} about | x |\n\n" +
            "| who | what |\n| --- | --- |\n| ${Mentions.token(ref)} | plan |"
        val exported = MarkdownFile.export("T", listOf(page), mentionLabel = { "Sara" })
        assertTrue(exported.contains("ask @Sara about"))
        assertTrue(exported.contains("| @Sara | plan |"))
        assertTrue(!exported.contains("[[ref:"))
        // Unresolved still never leaks the token or the stable id.
        val unresolved = MarkdownFile.export("T", listOf(page))
        assertTrue(unresolved.contains("@person"))
        assertTrue(!unresolved.contains("abc-123"))
        // And the loss is named before export.
        val codes = MarkdownFile.exportWarnings("T", listOf(page))
            .map { it.substringBefore(":") }
        assertTrue(codes.contains("mentions"))
    }

    @Test
    fun table_colours_round_trip_through_a_comment_above_the_pipe_table() {
        val colors = Tables.TableColors(
            background = "#112233", header = "#445566", border = "#778899",
            text = "#AABBCC", headerText = "#DDEEFF",
            cellBackground = "#101820", alternateRow = "#1A2430",
            selectedCell = "#2A3A4A"
        )
        val page = "before\n\n| a | b |\n| --- | --- |\n| 1 | 2 |\n\n" +
            "| c | d |\n| --- | --- |\n| 3 | 4 |"
        val exported = MarkdownFile.export(
            "T", listOf(page),
            tableColors = listOf(listOf(colors, Tables.TableColors()))
        )
        // The style rides in an HTML comment; the pipe table underneath
        // is plain Markdown for every other tool.
        assertTrue(exported.contains("<!-- blife:table-style v=1 "))
        assertTrue(exported.contains("tableBg=#112233"))
        assertTrue(exported.contains("| a | b |"))
        // Only the coloured table gets a comment.
        assertEquals(
            1, exported.split("blife:table-style").size - 1
        )
        val back = MarkdownFile.import(exported)
        assertEquals(listOf(page), back.pages)
        assertEquals(
            listOf(listOf(colors, Tables.TableColors())), back.tableColors
        )
        assertTrue(back.warnings.none { it.startsWith("html:") })
        // Re-exporting the import reproduces the file exactly.
        assertEquals(
            exported,
            MarkdownFile.export(
                "T", back.pages, tableColors = back.tableColors
            )
        )
    }

    @Test
    fun table_colours_align_across_pages_and_uncoloured_tables() {
        val red = Tables.TableColors(header = "#FF0000")
        val pages = listOf(
            "| a | b |\n| --- | --- |\n| 1 | 2 |",
            "text\n\n| c | d |\n| --- | --- |\n| 3 | 4 |\n\n" +
                "| e | f |\n| --- | --- |\n| 5 | 6 |"
        )
        val exported = MarkdownFile.export(
            "T", pages,
            tableColors = listOf(
                listOf(Tables.TableColors()),
                listOf(Tables.TableColors(), red)
            )
        )
        val back = MarkdownFile.import(exported)
        assertEquals(pages, back.pages)
        assertEquals(
            listOf(
                listOf(Tables.TableColors()),
                listOf(Tables.TableColors(), red)
            ),
            back.tableColors
        )
    }

    @Test
    fun a_table_style_comment_without_a_table_is_kept_as_text() {
        val orphan = "<!-- blife:table-style v=1 tableStyleV=1,tableBg=#112233 -->"
        val back = MarkdownFile.import("# T\n\n$orphan\n\njust words\n")
        assertTrue(back.pages[0].contains(orphan))
        assertTrue(back.tableColors.all { it.isEmpty() })
        // A plain pipe table with no comment imports with empty colours,
        // and invalid colour values sanitise instead of breaking import.
        val plain = MarkdownFile.import(
            "# T\n\n| a | b |\n| --- | --- |\n| 1 | 2 |\n"
        )
        assertEquals(
            listOf(listOf(Tables.TableColors())), plain.tableColors
        )
        val broken = MarkdownFile.import(
            "# T\n\n<!-- blife:table-style v=9 " +
                "tableStyleV=9,tableBg=banana,tableHeader=#00FF00 -->\n" +
                "| a | b |\n| --- | --- |\n| 1 | 2 |\n"
        )
        assertEquals(
            "#00FF00", broken.tableColors[0][0].header
        )
        assertEquals(null, broken.tableColors[0][0].background)
    }

    @Test
    fun a_leading_divider_is_not_mistaken_for_frontmatter() {
        val back = MarkdownFile.import("---\n\njust a divider above\n")
        assertTrue(back.warnings.none { it.startsWith("frontmatter:") })
        assertTrue(back.pages[0].contains("just a divider"))
    }
}
