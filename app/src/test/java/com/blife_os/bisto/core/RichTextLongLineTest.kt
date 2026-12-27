package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The inline scan is a single pass now (it used to substring the rest of the line per character,
 * O(n^2) on long lines). A 5000-character line with every marker in it must render exactly as
 * the old scan rendered it: same visible text, same spans, same offset maps.
 */
class RichTextLongLineTest {

    @Test
    fun a_5000_character_line_with_markers_renders_correctly() {
        val filler = "word ".repeat(1000) // 5000 characters
        val source = "**bold** " + filler +
            "[[r]]red[[/]] *italic* ~~struck~~ ==marked== `code` [the site](https://example.com) end"
        assertTrue(source.length > 5000)

        val rendered = RichText.render(source)

        val expected = "bold " + filler + "red italic struck marked code the site end"
        assertEquals(expected, rendered.text)
        assertEquals(1, rendered.lines.size)
        assertEquals(LineKind.TEXT, rendered.lines[0].kind)

        fun spanText(kind: SpanKind): List<String> =
            rendered.spans.filter { it.kind == kind }
                .map { rendered.text.substring(it.start, it.end) }
        assertEquals(listOf("bold"), spanText(SpanKind.BOLD))
        assertEquals(listOf("red"), spanText(SpanKind.INK))
        assertEquals(NoteInk.RED, rendered.spans.first { it.kind == SpanKind.INK }.ink)
        assertEquals(listOf("italic"), spanText(SpanKind.ITALIC))
        assertEquals(listOf("struck"), spanText(SpanKind.STRIKE))
        assertEquals(listOf("marked"), spanText(SpanKind.HIGHLIGHT))
        assertEquals(listOf("code"), spanText(SpanKind.CODE))
        assertEquals(listOf("the site"), spanText(SpanKind.LINK))

        // Offset maps cover every position on both sides and never run backwards.
        assertEquals(source.length + 1, rendered.origToVisible.size)
        assertEquals(rendered.text.length + 1, rendered.visibleToOrig.size)
        assertEquals(rendered.text.length, rendered.origToVisible[source.length])
        assertEquals(source.length, rendered.visibleToOrig[rendered.text.length])
        for (i in 1 until rendered.origToVisible.size) {
            assertTrue(rendered.origToVisible[i] >= rendered.origToVisible[i - 1])
        }
        // A visible character maps back to the same character in the source.
        val siteAt = rendered.text.indexOf("the site")
        assertEquals(siteAt, rendered.origToVisible[rendered.visibleToOrig[siteAt]])
        assertEquals('t', source[rendered.visibleToOrig[siteAt]])
    }

    @Test
    fun a_link_on_a_later_line_renders_its_label() {
        val rendered = RichText.render("first line\nsee [the site](https://example.com) now\nlast")
        assertEquals("first line\nsee the site now\nlast", rendered.text)
        val link = rendered.spans.first { it.kind == SpanKind.LINK }
        assertEquals("the site", rendered.text.substring(link.start, link.end))
        assertEquals(3, rendered.lines.size)
    }

    @Test
    fun brackets_that_are_not_links_or_ink_stay_visible() {
        val rendered = RichText.render("a [bracket] and [[not ink]] and [half](open")
        assertEquals("a [bracket] and [[not ink]] and [half](open", rendered.text)
    }
}
