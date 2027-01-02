package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The live view: the words he sees while typing are the formatted result, and the markers that
 * make the formatting happen are not drawn - while the stored text keeps them, so nothing is lost
 * and the file stays Markdown.
 */
class WysiwygRenderTest {

    @Test
    fun bold_markers_are_not_drawn_but_the_words_are() {
        val rendered = RichText.render("say **hello** now")
        assertEquals("say hello now", rendered.text)
        assertTrue(rendered.spans.any { it.kind == SpanKind.BOLD })
    }

    @Test
    fun italic_and_strikethrough_behave_the_same_way() {
        assertEquals("a b c", RichText.render("a *b* ~~c~~").text)
        val spans = RichText.render("a *b* ~~c~~").spans.map { it.kind }
        assertTrue(SpanKind.ITALIC in spans)
        assertTrue(SpanKind.STRIKE in spans)
    }

    @Test
    fun highlight_hides_its_markers_and_backticks_stay_literal() {
        assertEquals("`x` y", RichText.render("`x` ==y==").text)
    }

    @Test
    fun a_heading_keeps_its_words_and_hides_its_hashes() {
        val rendered = RichText.render("# Title")
        assertEquals("Title", rendered.text)
        assertTrue(rendered.lines.any { it.kind == LineKind.HEADING1 })
    }

    @Test
    fun a_link_shows_its_label_and_hides_the_address() {
        val rendered = RichText.render("see [the page](https://example.com) now")
        assertEquals("see the page now", rendered.text)
        assertFalse(rendered.text.contains("https"))
    }

    @Test
    fun the_stored_text_is_never_touched_by_rendering() {
        val source = "**bold** and # a heading"
        RichText.render(source)
        assertEquals("**bold** and # a heading", source)
    }

    @Test
    fun every_visible_character_maps_back_to_the_text_he_typed() {
        val source = "a **b** c"
        val rendered = RichText.render(source)
        assertEquals(source.length, rendered.origToVisible.size - 1)
        assertTrue(rendered.origToVisible.all { it in 0..rendered.text.length })
    }
}
