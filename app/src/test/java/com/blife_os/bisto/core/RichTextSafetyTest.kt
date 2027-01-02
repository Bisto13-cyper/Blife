package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The editor's reader is fed by whatever the writer types, so it has to survive every half-typed
 * marker. These are the shapes that used to be able to throw.
 */
class RichTextSafetyTest {

    private val awkward = listOf(
        "",
        "\n",
        "\n\n\n",
        "#",
        "# ",
        "## ",
        "### ",
        "**",
        "**bold",
        "**bold**",
        "***",
        "`",
        "``code``",
        "==",
        "==mark==",
        "[",
        "[text]",
        "[text](",
        "[text](url)",
        "[](url)",
        "[[",
        "[[r]]",
        "[[r]]red",
        "[[r]]red[[/]]",
        "[[z]]unknown[[/]]",
        "- [ ]",
        "- [x]",
        "- [ ] done",
        "> ",
        "> quote",
        "\u2500\u2500\u2500",
        "| a | b |",
        "|",
        "||",
        "• item",
        "1. one",
        NotePages.MARKER,
        "a" .repeat(5000),
        "[[r]]" + "x".repeat(2000) + "[[/]]",
        "\uD83D\uDE00 emoji **bold** \u0645\u0631\u062D\u0628\u0627"
    )

    @Test
    fun everyHalfTypedShapeRenders() {
        for (source in awkward) {
            val rendered = RichText.render(source)
            assertEquals(
                "visible map has one entry per visible character for: $source",
                rendered.text.length + 1,
                rendered.visibleToOrig.size
            )
            assertEquals(
                "original map covers the source for: $source",
                source.length + 1,
                rendered.origToVisible.size
            )
            assertTrue(
                "no span runs past the visible text for: $source",
                rendered.spans.all { it.start >= 0 && it.end <= rendered.text.length && it.start <= it.end }
            )
            assertTrue(
                "no line runs past the visible text for: $source",
                rendered.lines.all { it.start >= 0 && it.end <= rendered.text.length }
            )
        }
    }

    @Test
    fun everyCaretPositionMapsBothWays() {
        for (source in awkward) {
            val rendered = RichText.render(source)
            for (offset in 0..source.length) {
                val visible = rendered.origToVisible[offset]
                assertTrue("visible offset in range for: $source", visible in 0..rendered.text.length)
            }
            for (offset in 0..rendered.text.length) {
                val original = rendered.visibleToOrig[offset]
                assertTrue("original offset in range for: $source", original in 0..source.length)
            }
        }
    }

    @Test
    fun anUnknownColourIsIgnoredRatherThanThrown() {
        val rendered = RichText.render("[[z]]words[[/]]")
        assertTrue(rendered.text.contains("words"))
        assertTrue(rendered.spans.none { it.kind == SpanKind.INK })
    }
}
