package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 15 part A: bullet shortcuts that actually show their bullet, ordered letter
 * lists (a. A. أ.), cursor/offset stability, auto-recognised links and phone numbers,
 * and double-tap word ranges. Typing is simulated character by character through the
 * same onTextChanged path the block field uses.
 */
class Round15EditorTest {

    /** Types [input] one character at a time, applying typing conversions as they fire. */
    private fun type(input: String, start: String = ""): TextEdit {
        var text = start
        var caret = start.length
        for (ch in input) {
            val current = text.substring(0, caret) + ch + text.substring(caret)
            val result = MarkdownTyping.onTextChanged(text, current, caret + 1)
            if (result != null) {
                text = result.edit.text
                caret = result.edit.selectionStart
            } else {
                text = current
                caret += 1
            }
        }
        return TextEdit(text, caret, caret)
    }

    // ---- item 2: • and ° ----

    @Test
    fun bullet_glyphs_convert_and_stay_visible() {
        for (glyph in listOf("•", "°", "٭", "▪", "◦")) {
            val edit = type("$glyph item")
            assertEquals("$glyph  item", edit.text)
            // The root cause on device: the renderer hid the glyph, leaving a stray
            // space, so the conversion looked broken. It must read as a bullet.
            val rendered = RichText.render(edit.text)
            assertEquals(LineKind.BULLET, rendered.lines[0].kind)
            assertTrue(rendered.text.startsWith(glyph))
            assertEquals(edit.text.length, edit.selectionStart)
        }
    }

    @Test
    fun bullet_shortcut_does_not_retrigger_or_eat_spaces() {
        // Extra spaces after the glyph are refused once, never stacked or looped.
        assertEquals("•  item", type("•   item").text)
        assertEquals("°  item", type("°  item").text)
        assertEquals("•  one\n•  two", type("• one\ntwo").text)
        assertEquals("°  one\n°  two", type("° one\ntwo").text)
        // Backspace at the visible start reverts cleanly, then typing works again.
        val reverted = MarkdownTyping.onTextChanged("•  item", "• item", 2)!!
        assertEquals("item", reverted.edit.text)
        assertEquals(0, reverted.edit.selectionStart)
    }

    @Test
    fun markdown_char_by_char_still_works_together() {
        assertEquals("# Title", type("# Title").text)
        assertEquals("## Sub", type("## Sub").text)
        assertEquals("> quote", type("> quote").text)
        assertEquals("- [ ] task", type("- [ ] task").text)
        assertEquals("•  dash", type("- dash").text)
        assertEquals("1.  first\n2.  second", type("1. first\nsecond").text)
        assertEquals("─".repeat(26), type("---").text)
        assertEquals(
            "# Plan\n•  one\n•  two",
            type("# Plan\n- one\ntwo").text
        )
    }

    // ---- item 3: ordered letter styles ----

    @Test
    fun alpha_lists_type_continue_and_exit() {
        assertEquals("a.  one\nb.  two", type("a. one\ntwo").text)
        assertEquals("A.  one\nB.  two", type("A. one\ntwo").text)
        assertEquals("أ.  واحد\nب.  اثنان", type("أ. واحد\nاثنان").text)
        // Return on the empty item leaves the list.
        assertEquals("a.  one\n\nplain", type("a. one\n\nplain").text)
        assertEquals("أ.  واحد\n\nنص", type("أ. واحد\n\nنص").text)
        // z continues to aa, and the Arabic alphabet doubles the same way.
        assertEquals("z.  last\naa.  next", type("z. last\nnext").text)
        assertEquals("غ.  أخير\nأأ.  تالي", type("غ. أخير\nتالي").text)
        // Roman and decimal keep their styles.
        assertEquals("I.  one\nII.  two", type("I. one\ntwo").text)
        assertEquals(ListStyle.LOWER_ALPHA, MarkdownTyping.classify("b.  x").style)
        assertEquals(ListStyle.UPPER_ALPHA, MarkdownTyping.classify("B.  x").style)
        assertEquals(ListStyle.ARABIC_ALPHA, MarkdownTyping.classify("ب.  x").style)
        assertEquals(ListStyle.ROMAN, MarkdownTyping.classify("II.  x").style)
        assertEquals(BlockSplit.Kind.LIST, BlockSplit.kindOf("a.  x"))
        assertEquals(LineKind.NUMBERED, RichText.render("أ.  x").lines[0].kind)
    }

    @Test
    fun alpha_lists_nest_renumber_and_apply() {
        assertEquals("  a.  one\n  b.  two", type("  a. one\ntwo").text)
        // Splitting item a of a-b-c renumbers the followers in the same style.
        val split = MarkdownTyping.enter("a.  one\nb.  two\nc.  three", 7)!!
        assertEquals("a.  one\nb.  \nc.  two\nd.  three", split.edit.text)
        // Toolbar apply: style preserved in storage, indent kept, start honoured.
        val applied = ListFormat.apply("one\n  two", 0, 9, ListStyle.LOWER_ALPHA)
        assertEquals("a.  one\n  b.  two", applied.text)
        val arabic = ListFormat.apply("واحد\nاثنان", 0, 11, ListStyle.ARABIC_ALPHA)
        assertEquals("أ.  واحد\nب.  اثنان", arabic.text)
        val fromZ = ListFormat.apply("x\ny", 0, 3, ListStyle.LOWER_ALPHA, startNumber = 26)
        assertEquals("z.  x\naa.  y", fromZ.text)
        // Switching styles replaces the marker instead of stacking it.
        val switched = ListFormat.apply("1.  one\n2.  two", 0, 15, ListStyle.UPPER_ALPHA)
        assertEquals("A.  one\nB.  two", switched.text)
        assertEquals("aa", ListFormat.alphaLabel(ListStyle.LOWER_ALPHA, 27))
        assertEquals(27, ListFormat.alphaValue(ListStyle.LOWER_ALPHA, "aa"))
        assertEquals("أأ", ListFormat.alphaLabel(ListStyle.ARABIC_ALPHA, 29))
    }

    // ---- item 5: offset mapping / cursor stability ----

    @Test
    fun offset_maps_are_monotonic_and_bounded() {
        val samples = listOf(
            "", "plain", "# Title\nbody", "•  item\n°  ring", "- [ ] task\n- [x] done",
            "**bold** and *italic* and `code`", "[label](https://example.com) tail",
            "[[r]]red[[/]] plain", "> quote\nnext", "a.  one\nb.  two",
            "intro\n> [!toggle]- Title\n> hidden\n> more\nafter",
            "intro\n> [!toggle]+ Title\n> shown\nafter",
            "─".repeat(26), "one\n\n\nthree", "**unclosed", "trailing **"
        )
        for (sample in samples) {
            val rendered = RichText.render(sample)
            assertEquals(sample.length + 1, rendered.origToVisible.size)
            assertEquals(rendered.text.length + 1, rendered.visibleToOrig.size)
            for (i in 1..sample.length) {
                assertTrue(
                    "origToVisible backwards in <$sample> at $i",
                    rendered.origToVisible[i] >= rendered.origToVisible[i - 1]
                )
                assertTrue(rendered.origToVisible[i] in 0..rendered.text.length)
            }
            for (i in 1 until rendered.visibleToOrig.size) {
                assertTrue(
                    "visibleToOrig backwards in <$sample> at $i",
                    rendered.visibleToOrig[i] >= rendered.visibleToOrig[i - 1]
                )
                assertTrue(rendered.visibleToOrig[i] in 0..sample.length)
            }
            assertEquals(rendered.text.length, rendered.origToVisible[sample.length])
        }
    }

    @Test
    fun caret_lands_on_content_after_markers() {
        val bullet = RichText.render("•  item")
        assertEquals(3, bullet.origToVisible[3])
        assertEquals(3, bullet.visibleToOrig[3])
        val heading = RichText.render("# Title")
        assertEquals(0, heading.origToVisible[2])
        assertEquals(2, heading.visibleToOrig[0])
        val check = RichText.render("- [ ] task")
        assertEquals(2, check.origToVisible[6])
        // Toggle: the next line is its own line, and title taps map into the title.
        val toggle = RichText.render("> [!toggle]+ Title\n> body\nafter")
        assertTrue(toggle.text.contains("Title\n"))
        assertTrue(toggle.text.endsWith("after"))
        val titleAt = toggle.text.indexOf("Title")
        assertEquals(
            "> [!toggle]+ ".length,
            toggle.visibleToOrig[titleAt]
        )
        val collapsed = RichText.render("top\n> [!toggle]- T\n> hidden\nafter")
        // Two spaces after the marker: room for the tappable chevron over it (§8).
        assertEquals("top\n▸  T\nafter", collapsed.text)
        // No offset in the hidden body maps back to 0.
        assertTrue(collapsed.origToVisible.all { it >= 0 })
        assertEquals(collapsed.text.length, collapsed.origToVisible.last())
    }

    @Test
    fun caret_mapping_through_external_edits() {
        // Insert above: caret shifts with its words. Insert below: caret unmoved.
        assertEquals(10, CaretMapping.mapOffset("hello world", "say hello world", 6))
        assertEquals(6, CaretMapping.mapOffset("hello world", "hello world!", 6))
        // Delete above: caret shifts back with its words.
        assertEquals(2, CaretMapping.mapOffset("say hello", "hello", 6))
        // Delete the word under the caret: caret stays where the word was.
        assertEquals(6, CaretMapping.mapOffset("hello world", "hello ", 8))
        // Selection through an edit above keeps covering the same words.
        val (from, to) = CaretMapping.mapSelection("hello world", "say hello world", 6, 11)
        assertEquals("world", "say hello world".substring(from, to))
        assertEquals(0, CaretMapping.mapOffset("", "new", 0))
        assertEquals(0, CaretMapping.mapOffset("old", "", 2))
    }

    @Test
    fun deleting_inside_formatted_text_keeps_caret() {
        // Backspace inside bold deletes one letter, markers and caret stay put.
        val before = "**bold** word"
        val after = before.removeRange(5, 6) // delete 'd'
        assertNull(MarkdownTyping.onTextChanged(before, after, 5))
        val rendered = RichText.render(after)
        assertEquals("bol word", rendered.text)
        assertEquals(3, rendered.origToVisible[5])
        // Editing a line above a markdown block does not move its content start.
        val text = "intro\n•  item"
        assertEquals(9, MarkdownTyping.contentStart(text, 10))
        val edited = "longer intro\n•  item"
        assertEquals(16, MarkdownTyping.contentStart(edited, 17))
    }

    // ---- item 6: auto-recognition ----

    @Test
    fun urls_and_phones_are_recognised_while_typing() {
        val text = "see https://example.com/path. or www.blife.app, mail him@blife.app " +
            "call +20 100 123 4567 or 0100 123 4567"
        val found = Recognize.findAll(text)
        assertEquals(
            listOf(
                "https://example.com/path",
                "https://www.blife.app",
                "mailto:him@blife.app",
                "tel:+201001234567",
                "tel:01001234567"
            ),
            found.map { it.target }
        )
        assertEquals("https://example.com", RichText.linkAt("go example.com now", 5))
        assertEquals("tel:+201001234567", RichText.linkAt("call +201001234567 ok", 8))
        // Rendered as link spans with no markdown typed.
        val rendered = RichText.render("go example.com or 0100 123 4567")
        assertEquals(2, rendered.spans.count { it.kind == SpanKind.LINK })
        // Existing markdown links keep working and win.
        assertEquals(
            "https://x.dev",
            RichText.linkAt("[site](https://x.dev) example.com", 2)
        )
        val md = RichText.render("[example.com](https://x.dev)")
        assertEquals(1, md.spans.count { it.kind == SpanKind.LINK })
        assertEquals("https://x.dev", md.spans.first { it.kind == SpanKind.LINK }.linkTarget)
        // Backticks are literal: the address between them still links,
        // and the backticks themselves stay visible.
        val code = RichText.render("`example.com`")
        assertEquals("`example.com`", code.text)
        assertEquals(1, code.spans.count { it.kind == SpanKind.LINK })
    }

    @Test
    fun ordinary_numbers_and_text_are_not_links() {
        for (plain in listOf(
            "version 1.2.3 is out", "on 2026-12-28 at 10:30", "pi is 3.14159",
            "room 1234, page 42", "e.g. this and etc. that", "file.txt and note.md",
            "score 3-2 in 2026", "call me maybe"
        )) {
            assertTrue(plain, Recognize.findAll(plain).isEmpty())
        }
    }

    // ---- item 4: double-tap word ranges ----

    @Test
    fun word_selection_ranges() {
        val text = "hello brave new world"
        assertEquals(6..10, WordSelection.rangeAt(text, 8))
        assertEquals(0..4, WordSelection.rangeAt(text, 0))
        assertEquals(0..4, WordSelection.rangeAt(text, 5)) // caret before the space: left word
        assertEquals(0..4, WordSelection.rangeAt("don't stop", 2).let {
            // don't is one word: 0..4 inclusive is d-o-n-'-t
            it
        })
        assertEquals(0..9, WordSelection.rangeAt("well-known thing", 3))
        assertEquals(0..9, WordSelection.rangeAt("snake_case x", 3))
        val arabic = "مرحبا بالعالم"
        assertEquals(6..12, WordSelection.rangeAt(arabic, 8))
        // Smart: a URL or phone number selects whole.
        val link = "go https://example.com/a now"
        val range = WordSelection.rangeAt(link, 10)!!
        assertEquals("https://example.com/a", link.substring(range.first, range.last + 1))
        val phone = "call 0100 123 4567 now"
        val phoneRange = WordSelection.rangeAt(phone, 8)!!
        assertEquals("0100 123 4567", phone.substring(phoneRange.first, phoneRange.last + 1))
        assertNull(WordSelection.rangeAt("   ", 1))
        assertNull(WordSelection.rangeAt("", 0))
    }
}
