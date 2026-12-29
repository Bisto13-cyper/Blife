package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Markdown by typing, end to end at the pure-function level: markers typed at the start of a
 * line convert and disappear from the rendered text, Return carries lists on and leaves empty
 * items, Backspace at a converted line's start hands it back to plain text.
 */
class MarkdownTypingTest {

    /** Types [keys] one character at a time through the engine, as the editor would. */
    private fun type(start: String, caret: Int, keys: String): TextEdit {
        var text = start
        var at = caret
        for (ch in keys) {
            val result = if (ch == '\n') MarkdownTyping.enter(text, at)
            else MarkdownTyping.typed(text, at, ch)
            if (result != null) {
                text = result.edit.text
                at = result.edit.selectionStart
            } else {
                text = text.substring(0, at) + ch + text.substring(at)
                at++
            }
        }
        return TextEdit(text, at, at)
    }

    private fun type(keys: String): TextEdit = type("", 0, keys)

    private fun backspace(text: String, caret: Int): TextEdit {
        val result = MarkdownTyping.backspace(text, caret)
        return result?.edit ?: TextEdit(text.removeRange(caret - 1, caret), caret - 1, caret - 1)
    }

    // ---- headings ----

    @Test
    fun typing_hash_space_makes_a_heading_and_hides_the_marker() {
        val edit = type("# Title")
        assertEquals("# Title", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
        val rendered = RichText.render(edit.text)
        assertEquals("Title", rendered.text)
        assertEquals(LineKind.HEADING1, rendered.lines[0].kind)
    }

    @Test
    fun typing_two_and_three_hashes_make_h2_and_h3() {
        assertEquals("## Sub", type("## Sub").text)
        assertEquals(LineKind.HEADING2, RichText.render(type("## Sub").text).lines[0].kind)
        assertEquals("### Sub", type("### Sub").text)
        assertEquals(LineKind.HEADING3, RichText.render(type("### Sub").text).lines[0].kind)
        assertEquals("Sub", RichText.render(type("### Sub").text).text)
    }

    @Test
    fun heading_conversion_reports_level_kind_and_marker() {
        val result = MarkdownTyping.typed("##", 2, ' ')!!
        assertEquals(MarkdownTyping.Action.CONVERT, result.action)
        assertEquals(BlockSplit.Kind.HEADING, result.kind)
        assertEquals(LineKind.HEADING2, result.lineKind)
        assertEquals(2, result.headingLevel)
        assertEquals("## ", result.marker)
        assertEquals("## ", result.typedMarker)
        assertEquals(3, result.contentStart)
        assertEquals(3, result.edit.selectionStart)
    }

    @Test
    fun four_hashes_do_not_convert_there_is_no_h4() {
        assertEquals("#### Title", type("#### Title").text)
        assertNull(MarkdownTyping.typed("####", 4, ' '))
    }

    @Test
    fun hash_without_space_does_not_convert() {
        assertEquals("#Title", type("#Title").text)
        assertNull(MarkdownTyping.typed("#", 1, 'T'))
    }

    @Test
    fun typing_a_heading_marker_in_front_of_existing_words_converts_them() {
        val edit = type("Title", 0, "# ")
        assertEquals("# Title", edit.text)
        assertEquals(2, edit.selectionStart)
    }

    // ---- bullets ----

    @Test
    fun typing_dash_space_makes_a_bullet_and_removes_the_dash() {
        val edit = type("- buy milk")
        assertEquals("•  buy milk", edit.text)
        val rendered = RichText.render(edit.text)
        assertEquals(LineKind.BULLET, rendered.lines[0].kind)
        // The bullet itself is drawn (hiding it made •/° look broken on device).
        assertEquals("•  buy milk", rendered.text)
    }

    @Test
    fun typing_star_and_plus_space_make_the_same_bullet() {
        assertEquals("•  item", type("* item").text)
        assertEquals("•  item", type("+ item").text)
    }

    @Test
    fun typing_bullet_glyphs_keeps_the_glyph() {
        assertEquals("•  item", type("• item").text)
        assertEquals("°  item", type("° item").text)
        assertEquals("٭  item", type("٭ item").text)
        assertEquals(LineKind.BULLET, RichText.render(type("° item").text).lines[0].kind)
    }

    @Test
    fun a_lone_bullet_glyph_still_becomes_an_item_as_before() {
        assertEquals("•  ", type("•").text)
        assertEquals("°  ", type("°").text)
    }

    @Test
    fun bullet_conversion_reports_kind_and_typed_marker() {
        val result = MarkdownTyping.typed("-", 1, ' ')!!
        assertEquals(BlockSplit.Kind.LIST, result.kind)
        assertEquals(LineKind.BULLET, result.lineKind)
        assertEquals("•  ", result.marker)
        assertEquals("- ", result.typedMarker)
        assertEquals(3, result.edit.selectionStart)
    }

    // ---- numbered ----

    @Test
    fun typing_number_dot_space_makes_a_numbered_item() {
        assertEquals("1.  first", type("1. first").text)
        assertEquals("3.  third", type("3. third").text)
        assertEquals(LineKind.NUMBERED, RichText.render(type("1. first").text).lines[0].kind)
    }

    @Test
    fun any_number_up_to_three_digits_converts() {
        assertEquals("12.  twelfth", type("12. twelfth").text)
        assertEquals("123.  many", type("123. many").text)
        assertEquals(12, MarkdownTyping.typed("12.", 3, ' ')!!.number)
    }

    @Test
    fun a_year_does_not_become_a_numbered_item() {
        assertNull(MarkdownTyping.typed("2026.", 5, ' '))
        assertEquals("2026. was a year", type("2026. was a year").text)
    }

    @Test
    fun zero_and_leading_zeroes_are_canonicalised() {
        assertEquals("0.  zero", type("0. zero").text)
        assertEquals("1.  ", MarkdownTyping.typed("01.", 3, ' ')!!.edit.text)
    }

    @Test
    fun a_closing_bracket_number_converts_to_the_dot_form() {
        assertEquals("2.  ", MarkdownTyping.typed("2)", 2, ' ')!!.edit.text)
    }

    @Test
    fun roman_numberals_still_convert() {
        assertEquals("I.  one", type("I. one").text)
        assertEquals("IV.  ", MarkdownTyping.typed("IV.", 3, ' ')!!.edit.text)
    }

    // ---- checklist ----

    @Test
    fun typing_the_whole_checklist_marker_makes_an_open_box() {
        val edit = type("- [ ] buy milk")
        assertEquals("- [ ] buy milk", edit.text)
        val rendered = RichText.render(edit.text)
        assertEquals(LineKind.CHECK_OPEN, rendered.lines[0].kind)
        assertTrue(rendered.text.contains("buy milk"))
        assertTrue(!rendered.text.contains("[ ]"))
    }

    @Test
    fun typing_a_ticked_box_makes_a_done_check() {
        val edit = type("- [x] done")
        assertEquals("- [x] done", edit.text)
        assertEquals(LineKind.CHECK_DONE, RichText.render(edit.text).lines[0].kind)
        assertEquals(true, MarkdownTyping.typed("- [X]", 5, ' ')!!.checked)
        assertEquals("- [x] ", MarkdownTyping.typed("- [X]", 5, ' ')!!.edit.text)
    }

    @Test
    fun checklist_upgrades_from_the_bullet_the_dash_just_made() {
        // "- " converts to a bullet immediately; "[ ] " typed after it upgrades to a checklist.
        var edit = type("- ")
        assertEquals("•  ", edit.text)
        edit = type(edit.text, edit.selectionStart, "[ ] task")
        assertEquals("- [ ] task", edit.text)
    }

    @Test
    fun checklist_conversion_reports_checked_state() {
        val open = MarkdownTyping.typed("- [ ]", 5, ' ')!!
        assertEquals(BlockSplit.Kind.CHECK, open.kind)
        assertEquals(false, open.checked)
        assertEquals(6, open.contentStart)
        val done = MarkdownTyping.typed("* [x]", 5, ' ')!!
        assertEquals("- [x] ", done.edit.text)
        assertEquals(true, done.checked)
    }

    @Test
    fun brackets_without_the_trailing_space_do_not_convert() {
        assertEquals("•  [ ]task", type("- [ ]task").text)
        assertNull(MarkdownTyping.typed("- [ ]", 5, 't'))
    }

    // ---- quote and divider ----

    @Test
    fun typing_angle_space_makes_a_quote_and_hides_the_marker() {
        val edit = type("> wise words")
        assertEquals("> wise words", edit.text)
        val rendered = RichText.render(edit.text)
        assertEquals("wise words", rendered.text)
        assertEquals(LineKind.QUOTE, rendered.lines[0].kind)
        assertEquals(BlockSplit.Kind.QUOTE, MarkdownTyping.typed(">", 1, ' ')!!.kind)
    }

    @Test
    fun three_dashes_draw_a_divider() {
        val edit = type("---")
        assertEquals(ListFormat.DIVIDER.repeat(26), edit.text)
        assertEquals(26, edit.selectionStart)
        assertEquals(LineKind.DIVIDER, RichText.render(edit.text).lines[0].kind)
        assertEquals(
            MarkdownTyping.Action.DIVIDER,
            MarkdownTyping.typed("--", 2, '-')!!.action
        )
    }

    @Test
    fun three_stars_and_underscores_draw_the_same_divider() {
        assertEquals(ListFormat.DIVIDER.repeat(26), type("***").text)
        assertEquals(ListFormat.DIVIDER.repeat(26), type("___").text)
    }

    @Test
    fun two_dashes_or_a_dash_word_do_not_draw_a_divider() {
        assertEquals("--", type("--").text)
        assertEquals("--x", type("--x").text)
        assertNull(MarkdownTyping.typed("---", 3, 'x'))
    }

    @Test
    fun a_divider_with_words_after_the_caret_does_not_convert() {
        assertNull(MarkdownTyping.typed("--rest", 2, '-'))
    }

    // ---- where markers must not fire ----

    @Test
    fun markers_mid_text_never_convert() {
        assertEquals("a # Title", type("a # Title").text)
        assertEquals("a - item", type("a - item").text)
        assertEquals("say > quote", type("say > quote").text)
        assertEquals("in 1. first", type("in 1. first").text)
        assertEquals("a --- b", type("a --- b").text)
    }

    @Test
    fun markers_on_a_later_line_convert_only_that_line() {
        val edit = type("intro\n# Title")
        assertEquals("intro\n# Title", edit.text)
        assertEquals("intro\n•  item", type("intro\n- item").text)
    }

    @Test
    fun up_to_three_leading_spaces_still_convert_and_are_kept_as_indent() {
        val result = MarkdownTyping.typed("  -", 3, ' ')!!
        assertEquals("  •  ", result.edit.text)
        assertEquals("  ", result.indent)
        assertEquals("   # Title", type("   # Title").text)
    }

    @Test
    fun four_leading_spaces_or_a_tab_do_not_convert() {
        assertNull(MarkdownTyping.typed("    -", 5, ' '))
        assertNull(MarkdownTyping.typed("\t-", 2, ' '))
        assertEquals("    - item", type("    - item").text)
    }

    @Test
    fun an_escaped_marker_does_not_convert() {
        assertEquals("\\# Title", type("\\# Title").text)
        assertEquals("\\- item", type("\\- item").text)
    }

    @Test
    fun markers_inside_a_fenced_code_block_do_not_convert() {
        val code = "```\n- not a list\n# not a heading"
        assertEquals(code, type("```\n- not a list\n# not a heading").text)
        assertNull(MarkdownTyping.typed("```\n-", 5, ' '))
        assertNull(MarkdownTyping.typed("```kotlin\n#", 11, ' '))
    }

    @Test
    fun markers_convert_again_after_the_code_fence_closes() {
        val edit = type("```\ncode\n```\n- item")
        assertEquals("```\ncode\n```\n•  item", edit.text)
    }

    @Test
    fun a_code_table_or_image_block_never_converts() {
        for (kind in listOf(
            BlockSplit.Kind.CODE, BlockSplit.Kind.TABLE,
            BlockSplit.Kind.IMAGE
        )) {
            assertNull(MarkdownTyping.typed("-", 1, ' ', kind))
            assertNull(MarkdownTyping.enter("•  item", 7, kind))
            assertNull(MarkdownTyping.backspace("# Title", 2, kind))
        }
        // Inside a toggle the markers are its own furniture and never convert;
        // Return/Backspace there are the toggle's own rules (EditorObjectsTest).
        val toggle = "> [!toggle]+ A\n> -"
        assertNull(
            MarkdownTyping.typed(
                toggle, toggle.length, ' ', BlockSplit.Kind.TOGGLE
            )
        )
    }

    @Test
    fun a_marker_typed_into_a_converted_lines_words_stays_literal() {
        assertEquals("•  - nested", type("- - nested").text)
        assertEquals("# - Title", type("# - Title").text)
        assertEquals("> # quote", type("> # quote").text)
    }

    @Test
    fun ordinary_prose_and_inline_markers_are_never_touched() {
        assertEquals("hello world", type("hello world").text)
        assertEquals("**bold** and *italic*", type("**bold** and *italic*").text)
        assertEquals("a - b, 3.5 kg, e.g. this", type("a - b, 3.5 kg, e.g. this").text)
    }

    @Test
    fun arabic_words_after_a_marker_convert_the_same_way() {
        assertEquals("# عنوان", type("# عنوان").text)
        assertEquals("•  شراء الحليب", type("- شراء الحليب").text)
    }

    // ---- Return: continuation ----

    @Test
    fun return_continues_a_bullet() {
        assertEquals("•  one\n•  two", type("- one\ntwo").text)
        assertEquals("°  one\n°  ", type("° one\n").text)
    }

    @Test
    fun return_continues_an_imported_dash_or_star_list_in_its_own_style() {
        assertEquals("- one\n- ", MarkdownTyping.enter("- one", 5)!!.edit.text)
        assertEquals("* one\n* ", MarkdownTyping.enter("* one", 5)!!.edit.text)
    }

    @Test
    fun return_continues_a_checklist_with_an_open_box() {
        assertEquals("- [ ] one\n- [ ] two", type("- [ ] one\ntwo").text)
        val afterDone = MarkdownTyping.enter("- [x] done", 10)!!
        assertEquals("- [x] done\n- [ ] ", afterDone.edit.text)
        assertEquals(false, afterDone.checked)
        assertEquals(BlockSplit.Kind.CHECK, afterDone.kind)
    }

    @Test
    fun return_numbers_on_and_renumbers_the_items_after() {
        assertEquals("1.  one\n2.  two", type("1. one\ntwo").text)
        val split = MarkdownTyping.enter("1.  one\n2.  two\n3.  three", 7)!!
        assertEquals("1.  one\n2.  \n3.  two\n4.  three", split.edit.text)
        assertEquals(2, split.number)
    }

    @Test
    fun return_continues_roman_numbering() {
        assertEquals("IV.  four\nV.  ", MarkdownTyping.enter("IV.  four", 9)!!.edit.text)
    }

    @Test
    fun return_in_the_middle_of_an_item_splits_it_under_a_new_marker() {
        val edit = MarkdownTyping.enter("- [ ] buy milk", 9)!!
        assertEquals("- [ ] buy\n- [ ]  milk", edit.edit.text)
        val bullet = MarkdownTyping.enter("•  buy milk", 6)!!
        assertEquals("•  buy\n•   milk", bullet.edit.text)
    }

    @Test
    fun return_continues_a_quote() {
        assertEquals("> one\n> two", type("> one\ntwo").text)
        assertEquals(MarkdownTyping.Action.CONTINUE, MarkdownTyping.enter("> one", 5)!!.action)
    }

    @Test
    fun return_keeps_the_indent_of_the_next_item() {
        assertEquals("  •  one\n  •  ", MarkdownTyping.enter("  •  one", 8)!!.edit.text)
        assertEquals("  - [ ] one\n  - [ ] ", MarkdownTyping.enter("  - [ ] one", 11)!!.edit.text)
        assertEquals("  1.  one\n  2.  ", MarkdownTyping.enter("  1.  one", 9)!!.edit.text)
    }

    @Test
    fun return_after_a_heading_or_plain_line_is_left_to_the_editor() {
        assertNull(MarkdownTyping.enter("# Title", 7))
        assertNull(MarkdownTyping.enter("plain", 5))
        assertNull(MarkdownTyping.enter("# Title", 4))
    }

    @Test
    fun return_before_the_first_word_puts_an_empty_item_above() {
        val edit = MarkdownTyping.enter("•  item", 3)!!
        assertEquals("•  \n•  item", edit.edit.text)
        assertEquals(7, edit.edit.selectionStart)
        val heading = MarkdownTyping.enter("# Title", 2)!!
        assertEquals("\n# Title", heading.edit.text)
        assertEquals(3, heading.edit.selectionStart)
    }

    @Test
    fun return_in_a_divider_puts_a_plain_line_after_it() {
        val divider = ListFormat.DIVIDER.repeat(26)
        val edit = MarkdownTyping.enter(divider, 26)!!
        assertEquals("$divider\n", edit.edit.text)
        assertEquals(27, edit.edit.selectionStart)
        // Before the divider, Return opens a plain line above and the caret
        // stays with the divider object instead of splitting it.
        val above = MarkdownTyping.enter(divider, 0)!!
        assertEquals("\n" + divider, above.edit.text)
        assertEquals(1, above.edit.selectionStart)
    }

    // ---- Return: leaving an empty item ----

    @Test
    fun return_on_an_empty_bullet_leaves_the_list() {
        assertEquals("•  one\n\n", type("- one\n\n").text)
        val edit = MarkdownTyping.enter("•  one\n•  ", 10)!!
        assertEquals(MarkdownTyping.Action.EXIT, edit.action)
        assertEquals(BlockSplit.Kind.TEXT, edit.kind)
        assertEquals(8, edit.edit.selectionStart)
    }

    @Test
    fun return_on_an_empty_check_quote_or_heading_leaves_it() {
        assertEquals("- [ ] one\n\n", type("- [ ] one\n\n").text)
        assertEquals("\n", MarkdownTyping.enter("- [x] ", 6)!!.edit.text)
        assertEquals("> one\n\n", type("> one\n\n").text)
        assertEquals("\n", MarkdownTyping.enter("# ", 2)!!.edit.text)
        assertEquals("\n", MarkdownTyping.enter("1.  ", 4)!!.edit.text)
    }

    @Test
    fun return_on_an_empty_item_in_the_middle_keeps_the_rest() {
        val edit = MarkdownTyping.enter("•  \nnext", 3)!!
        assertEquals("\n\nnext", edit.edit.text)
        assertEquals(1, edit.edit.selectionStart)
    }

    // ---- Backspace: reverting ----

    @Test
    fun backspace_at_a_headings_start_reverts_it_to_plain_text() {
        val result = MarkdownTyping.backspace("# Title", 2)!!
        assertEquals("Title", result.edit.text)
        assertEquals(0, result.edit.selectionStart)
        assertEquals(MarkdownTyping.Action.REVERT, result.action)
        assertEquals(BlockSplit.Kind.TEXT, result.kind)
        assertEquals("# ", result.typedMarker)
        assertEquals("Title", MarkdownTyping.backspace("### Title", 4)!!.edit.text)
    }

    @Test
    fun backspace_at_a_bullets_start_reverts_it() {
        assertEquals("item", MarkdownTyping.backspace("•  item", 3)!!.edit.text)
        assertEquals("item", MarkdownTyping.backspace("°  item", 3)!!.edit.text)
        assertEquals("item", MarkdownTyping.backspace("- item", 2)!!.edit.text)
        assertEquals("item", MarkdownTyping.backspace("* item", 2)!!.edit.text)
    }

    @Test
    fun backspace_at_a_checklists_start_reverts_it_tick_and_all() {
        assertEquals("task", MarkdownTyping.backspace("- [ ] task", 6)!!.edit.text)
        assertEquals("done", MarkdownTyping.backspace("- [x] done", 6)!!.edit.text)
    }

    @Test
    fun backspace_at_a_quote_or_numbered_start_reverts_it() {
        assertEquals("words", MarkdownTyping.backspace("> words", 2)!!.edit.text)
        assertEquals("first", MarkdownTyping.backspace("1.  first", 4)!!.edit.text)
        assertEquals("twelfth", MarkdownTyping.backspace("12.  twelfth", 5)!!.edit.text)
    }

    @Test
    fun backspace_on_an_empty_converted_line_clears_the_marker() {
        assertEquals("", backspace("# ", 2).text)
        assertEquals("", backspace("•  ", 3).text)
        assertEquals("", backspace("- [ ] ", 6).text)
    }

    @Test
    fun backspace_keeps_the_indent_when_it_reverts() {
        val result = MarkdownTyping.backspace("  # Title", 4)!!
        assertEquals("  Title", result.edit.text)
        assertEquals(2, result.edit.selectionStart)
    }

    @Test
    fun backspace_inside_the_words_is_an_ordinary_deletion() {
        assertNull(MarkdownTyping.backspace("# Title", 7))
        assertNull(MarkdownTyping.backspace("•  item", 5))
        assertNull(MarkdownTyping.backspace("plain", 3))
        assertNull(MarkdownTyping.backspace("plain", 0))
        assertEquals("# Titl", backspace("# Title", 7).text)
    }

    @Test
    fun backspace_in_a_divider_removes_the_whole_line() {
        val divider = ListFormat.DIVIDER.repeat(26)
        assertEquals("", MarkdownTyping.backspace(divider, 26)!!.edit.text)
        assertEquals("", MarkdownTyping.backspace(divider, 13)!!.edit.text)
        // The whole object and one newline go, so the lines around it close
        // up with no blank line left behind.
        assertEquals(
            "above\nbelow",
            MarkdownTyping.backspace("above\n$divider\nbelow", 6 + 26)!!.edit.text
        )
    }

    @Test
    fun convert_then_backspace_is_the_escape_hatch() {
        var edit = type("- item")
        assertEquals("•  item", edit.text)
        // Caret home to the line's visible start, then Backspace: plain words again.
        edit = backspace(edit.text, MarkdownTyping.contentStart(edit.text, 0)!!)
        assertEquals("item", edit.text)
    }

    // ---- the editor-facing diff adapter ----

    @Test
    fun on_text_changed_reads_a_typed_space_as_a_conversion() {
        val result = MarkdownTyping.onTextChanged("#", "# ", 2)!!
        assertEquals("# ", result.edit.text)
        assertEquals(LineKind.HEADING1, result.lineKind)
        assertEquals("•  ", MarkdownTyping.onTextChanged("-", "- ", 2)!!.edit.text)
        assertEquals("- [ ] ", MarkdownTyping.onTextChanged("- [ ]", "- [ ] ", 6)!!.edit.text)
    }

    @Test
    fun on_text_changed_reads_return_as_continuation_and_exit() {
        assertEquals(
            "•  one\n•  ",
            MarkdownTyping.onTextChanged("•  one", "•  one\n", 7)!!.edit.text
        )
        assertEquals(
            "•  one\n\n",
            MarkdownTyping.onTextChanged("•  one\n•  ", "•  one\n•  \n", 11)!!.edit.text
        )
    }

    @Test
    fun on_text_changed_reads_backspace_at_a_lines_start_as_a_revert() {
        // The keyboard deleted the marker's last character; the engine removes the rest.
        assertEquals("Title", MarkdownTyping.onTextChanged("# Title", "#Title", 1)!!.edit.text)
        assertEquals("item", MarkdownTyping.onTextChanged("•  item", "• item", 2)!!.edit.text)
        assertEquals("task", MarkdownTyping.onTextChanged("- [ ] task", "- [ ]task", 5)!!.edit.text)
    }

    @Test
    fun on_text_changed_leaves_ordinary_edits_and_pastes_alone() {
        assertNull(MarkdownTyping.onTextChanged("hello", "hello!", 6))
        assertNull(MarkdownTyping.onTextChanged("hello", "hell", 4))
        assertNull(MarkdownTyping.onTextChanged("same", "same", 4))
        assertNull(MarkdownTyping.onTextChanged("", "# Pasted heading", 16))
        assertNull(MarkdownTyping.onTextChanged("", "- [ ] pasted task", 17))
    }

    @Test
    fun on_text_changed_keeps_the_legacy_bare_marker_shortcuts() {
        assertEquals("1.  ", MarkdownTyping.onTextChanged("", "1.", 2)!!.edit.text)
        assertEquals("•  ", MarkdownTyping.onTextChanged("", "•", 1)!!.edit.text)
        assertEquals("1.  ", MarkdownTyping.onTextChanged("1.  ", "1.   ", 5)!!.edit.text)
    }

    // ---- classify / contentStart ----

    @Test
    fun classify_reads_every_stored_form() {
        assertEquals(LineKind.HEADING1, MarkdownTyping.classify("# Title").lineKind)
        assertEquals(3, MarkdownTyping.classify("### Title").headingLevel)
        assertEquals(LineKind.BULLET, MarkdownTyping.classify("- item").lineKind)
        assertEquals(LineKind.BULLET, MarkdownTyping.classify("  * item").lineKind)
        assertEquals(LineKind.CHECK_DONE, MarkdownTyping.classify("- [X] done").lineKind)
        assertEquals(12, MarkdownTyping.classify("12.  item").number)
        assertEquals(4, MarkdownTyping.classify("IV.  item").number)
        assertEquals(LineKind.QUOTE, MarkdownTyping.classify("> words").lineKind)
        assertEquals(LineKind.DIVIDER, MarkdownTyping.classify("---").lineKind)
        assertEquals(LineKind.TEXT, MarkdownTyping.classify("#Title").lineKind)
        assertEquals(LineKind.TEXT, MarkdownTyping.classify("1.5 kg").lineKind)
        assertEquals(LineKind.TEXT, MarkdownTyping.classify("plain").lineKind)
    }

    @Test
    fun classify_agrees_with_block_split_kinds() {
        val lines = listOf(
            "# Title", "## Title", "- item", "1.  item", "- [ ] task",
            "- [x] task", "> words", ListFormat.DIVIDER.repeat(26), "plain"
        )
        for (line in lines) {
            assertEquals(line, BlockSplit.kindOf(line), MarkdownTyping.classify(line).kind)
        }
    }

    @Test
    fun content_start_points_at_the_words() {
        assertEquals(2, MarkdownTyping.contentStart("# Title", 5))
        assertEquals(6, MarkdownTyping.contentStart("- [ ] task", 8))
        assertEquals(9, MarkdownTyping.contentStart("intro\n•  item", 8))
        assertNull(MarkdownTyping.contentStart("plain", 2))
    }

    @Test
    fun a_full_note_typed_by_markers_stores_plain_markdown() {
        val edit = type("# Shopping\n- milk\n[ ] eggs\n\n1. first\n\n> note\n\n---")
        assertEquals(
            "# Shopping\n•  milk\n- [ ] eggs\n\n1.  first\n\n> note\n\n" +
                ListFormat.DIVIDER.repeat(26),
            edit.text
        )
        // And it splits into the same block kinds it always did: nothing new to store.
        assertEquals(
            listOf(BlockSplit.Kind.HEADING),
            BlockSplit.split("# Shopping\n\n").map { it.kind }
        )
    }

    @Test
    fun empty_text_and_out_of_range_carets_are_safe() {
        assertNull(MarkdownTyping.enter("", 0))
        assertNull(MarkdownTyping.backspace("", 0))
        assertNull(MarkdownTyping.typed("", 0, 'a'))
        assertEquals("# ", MarkdownTyping.typed("#", 99, ' ')!!.edit.text)
        assertNull(MarkdownTyping.backspace("plain", 99))
    }

    @Test
    fun an_indented_divider_converts_and_drops_the_indent() {
        assertEquals(
            ListFormat.DIVIDER.repeat(26),
            MarkdownTyping.typed("  --", 4, '-')!!.edit.text
        )
    }

    @Test
    fun numbering_past_999_still_counts_on() {
        assertEquals("999.  last\n1000.  ", MarkdownTyping.enter("999.  last", 10)!!.edit.text)
    }

    @Test
    fun return_on_an_empty_heading_between_lines_leaves_a_plain_line() {
        val edit = MarkdownTyping.enter("above\n# \nbelow", 8)!!
        assertEquals("above\n\n\nbelow", edit.edit.text)
        assertEquals(7, edit.edit.selectionStart)
    }

    // ---- alphabetic lists: C is a letter after B, not the Roman hundred ----

    /** Presses Return at the end of the last item until the list has [items] items. */
    private fun enterSequence(first: String, items: Int): String {
        var text = first
        repeat(items - 1) {
            text = MarkdownTyping.enter(text, text.length)!!.edit.text + "x"
        }
        return text
    }

    @Test
    fun an_upper_alpha_list_continues_past_c_instead_of_switching_script() {
        // The reported bug: A. B. C. then Return produced CI.
        assertEquals(
            "A.  one\nB.  two\nC.  three\nD.  four\nE.  five",
            type("A. one\ntwo\nthree\nfour\nfive").text
        )
        val abc = "A.  one\nB.  two\nC.  three"
        val afterC = MarkdownTyping.enter(abc, abc.length)!!
        assertEquals("A.  one\nB.  two\nC.  three\nD.  ", afterC.edit.text)
        assertEquals(ListStyle.UPPER_ALPHA, afterC.style)
        assertEquals(4, afterC.number)
    }

    @Test
    fun return_walks_the_whole_upper_alphabet_then_doubles() {
        val labels = ('A'..'Z').map { it.toString() } + "AA"
        assertEquals(
            labels.map { "$it.  x" },
            enterSequence("A.  x", labels.size).split("\n")
        )
    }

    @Test
    fun return_walks_the_whole_lower_alphabet_then_doubles() {
        val labels = ('a'..'z').map { it.toString() } + "aa"
        assertEquals(
            labels.map { "$it.  x" },
            enterSequence("a.  x", labels.size).split("\n")
        )
    }

    @Test
    fun return_walks_the_whole_arabic_alphabet_then_doubles() {
        val labels = ListFormat.ARABIC_ALPHABET.map { it.toString() } + "أأ"
        assertEquals(
            labels.map { "$it.  x" },
            enterSequence("أ.  x", labels.size).split("\n")
        )
    }

    @Test
    fun return_walks_roman_one_to_ten_without_turning_into_letters() {
        val labels = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        assertEquals(
            labels.map { "$it.  x" },
            enterSequence("I.  x", labels.size).split("\n")
        )
        assertEquals("I.  one\nII.  two\nIII.  three", type("I. one\ntwo\nthree").text)
    }

    @Test
    fun classify_reads_ambiguous_tokens_in_the_context_of_the_line_above() {
        // Letters after letters, including the ones that are also Roman numerals.
        assertEquals(ListStyle.UPPER_ALPHA, MarkdownTyping.classify("C.  x", "B.  y").style)
        assertEquals(3, MarkdownTyping.classify("C.  x", "B.  y").number)
        assertEquals(ListStyle.UPPER_ALPHA, MarkdownTyping.classify("D.  x", "C.  y").style)
        assertEquals(4, MarkdownTyping.classify("D.  x", "C.  y").number)
        assertEquals(9, MarkdownTyping.classify("I.  x", "H.  y").number)
        assertEquals(12, MarkdownTyping.classify("L.  x", "K.  y").number)
        assertEquals(13, MarkdownTyping.classify("M.  x", "L.  y").number)
        assertEquals(22, MarkdownTyping.classify("V.  x", "U.  y").number)
        assertEquals(24, MarkdownTyping.classify("X.  x", "W.  y").number)
        // A genuine Roman run, and a lone ambiguous token, stay Roman.
        assertEquals(ListStyle.ROMAN, MarkdownTyping.classify("II.  x", "I.  y").style)
        assertEquals(2, MarkdownTyping.classify("II.  x", "I.  y").number)
        assertEquals(ListStyle.ROMAN, MarkdownTyping.classify("V.  x", "IV.  y").style)
        assertEquals(5, MarkdownTyping.classify("V.  x", "IV.  y").number)
        assertEquals(ListStyle.ROMAN, MarkdownTyping.classify("X.  x", "IX.  y").style)
        assertEquals(ListStyle.ROMAN, MarkdownTyping.classify("C.  x").style)
        assertEquals(100, MarkdownTyping.classify("C.  x").number)
        // A nested line does not take the outer list's context, or give it one.
        assertEquals(ListStyle.ROMAN, MarkdownTyping.classify("  I.  x", "B.  y").style)
    }

    @Test
    fun typing_an_ambiguous_marker_converts_in_context() {
        val afterB = "A.  one\nB.  two\nC."
        val letter = MarkdownTyping.typed(afterB, afterB.length, ' ')!!
        assertEquals("A.  one\nB.  two\nC.  ", letter.edit.text)
        assertEquals(ListStyle.UPPER_ALPHA, letter.style)
        assertEquals(3, letter.number)
        // The whole run above counts, not just the line directly over the caret.
        val afterC = "A.  one\nB.  two\nC.  three\nD."
        val next = MarkdownTyping.typed(afterC, afterC.length, ' ')!!
        assertEquals(ListStyle.UPPER_ALPHA, next.style)
        assertEquals(4, next.number)
        // Roman typing is unchanged: under I., and on its own.
        val afterI = "I.  one\nII."
        val roman = MarkdownTyping.typed(afterI, afterI.length, ' ')!!
        assertEquals("I.  one\nII.  ", roman.edit.text)
        assertEquals(ListStyle.ROMAN, roman.style)
        assertEquals(2, roman.number)
        assertEquals(ListStyle.ROMAN, MarkdownTyping.typed("C.", 2, ' ')!!.style)
        assertEquals(100, MarkdownTyping.typed("C.", 2, ' ')!!.number)
        assertEquals(ListStyle.ROMAN, MarkdownTyping.typed("IV.", 3, ' ')!!.style)
    }

    @Test
    fun splitting_an_upper_alpha_item_renumbers_the_letters_after_it() {
        val text = "A.  one\nB.  two\nC.  three\nD.  four"
        val splitB = MarkdownTyping.enter(text, "A.  one\nB.  two".length)!!
        assertEquals("A.  one\nB.  two\nC.  \nD.  three\nE.  four", splitB.edit.text)
        val splitC = MarkdownTyping.enter(text, "A.  one\nB.  two\nC.  three".length)!!
        assertEquals("A.  one\nB.  two\nC.  three\nD.  \nE.  four", splitC.edit.text)
    }

    @Test
    fun a_nested_roman_list_under_letters_keeps_its_own_reading() {
        val nested = "A.  one\nB.  two\n  I.  first\n  II.  second"
        val edit = MarkdownTyping.enter(nested, nested.length)!!
        assertEquals("$nested\n  III.  ", edit.edit.text)
        assertEquals(ListStyle.ROMAN, edit.style)
        // And the outer letter list resumes as letters below the nested run.
        val outer = "A.  one\nB.  two\n  a.  nested\nC.  three"
        val resumed = MarkdownTyping.enter(outer, outer.length)!!
        assertEquals("$outer\nD.  ", resumed.edit.text)
        assertEquals(ListStyle.UPPER_ALPHA, resumed.style)
    }

    @Test
    fun backspace_at_a_letter_items_start_reverts_it() {
        val text = "A.  one\nB.  two\nC.  three"
        val start = MarkdownTyping.contentStart(text, text.length)!!
        assertEquals("A.  one\nB.  two\nthree", MarkdownTyping.backspace(text, start)!!.edit.text)
    }
}
