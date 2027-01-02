package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Toggle indentation and Return behaviour (spec §7): the header aligns with its
 * sibling, the body sits one level deeper, a nested header aligns with its
 * parent's body; Return continues the level inside the content and Return on
 * the empty line it made leaves the toggle, one level at a time.
 */
class ToggleEnterTest {

    @Test
    fun header_body_and_nested_header_align_level_by_level() {
        val text = "sibling\n" +
            "> [!toggle]+ Title\n" +
            "> body\n" +
            "> > [!toggle]+ Nested\n" +
            "> > deep"
        val rendered = RichText.render(text)
        assertEquals(
            listOf(
                "sibling",
                "\u25BE  Title",
                "   body",
                "   \u25BE  Nested",
                "      deep"
            ),
            rendered.text.split("\n")
        )
    }

    @Test
    fun enter_inside_the_body_continues_the_same_level() {
        val text = "> [!toggle]+ Physics\n> speed"
        val edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        assertEquals("$text\n> ", edit.edit.text)
        assertEquals(edit.edit.text.length, edit.edit.selectionStart)
    }

    @Test
    fun enter_again_on_the_empty_line_exits_the_toggle() {
        val text = "> [!toggle]+ Physics\n> speed\n> "
        val edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        // No blank nested item remains; the content above is preserved and the
        // caret is on the plain line outside the toggle.
        assertEquals("> [!toggle]+ Physics\n> speed\n", edit.edit.text)
        assertEquals(edit.edit.text.length, edit.edit.selectionStart)
        assertEquals(MarkdownTyping.Action.EXIT, edit.action)
    }

    @Test
    fun enter_mid_body_splits_the_line_at_the_same_level() {
        val text = "> [!toggle]+ Physics\n> speed"
        val caret = text.indexOf("speed") + 3
        val edit = MarkdownTyping.enter(text, caret, BlockSplit.Kind.TOGGLE)!!
        assertEquals("> [!toggle]+ Physics\n> spe\n> ed", edit.edit.text)
        assertEquals(text.indexOf("speed") + 3 + 3, edit.edit.selectionStart)
    }

    @Test
    fun nested_enter_exits_one_level_at_a_time() {
        var text = "> [!toggle]+ A\n> > [!toggle]+ B\n> > deep"
        var edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        assertEquals("$text\n> > ", edit.edit.text)

        text = edit.edit.text
        edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        // Out of the nested toggle, into the parent's body — not straight out.
        assertEquals("> [!toggle]+ A\n> > [!toggle]+ B\n> > deep\n> ", edit.edit.text)

        text = edit.edit.text
        edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        assertEquals("> [!toggle]+ A\n> > [!toggle]+ B\n> > deep\n", edit.edit.text)
    }

    @Test
    fun a_list_inside_the_body_continues_and_then_exits() {
        val text = "> [!toggle]+ A\n> \u2022  one"
        val edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        assertEquals("$text\n> \u2022  ", edit.edit.text)
        val exit = MarkdownTyping.enter(
            edit.edit.text, edit.edit.text.length, BlockSplit.Kind.TOGGLE
        )!!
        assertEquals("$text\n", exit.edit.text)
    }

    @Test
    fun a_numbered_list_inside_the_body_renumbers() {
        val text = "> [!toggle]+ A\n> 1.  one\n> 2.  two"
        val caret = text.indexOf("one") + 3
        val edit = MarkdownTyping.enter(text, caret, BlockSplit.Kind.TOGGLE)!!
        assertEquals(
            "> [!toggle]+ A\n> 1.  one\n> 2.  \n> 3.  two",
            edit.edit.text
        )
    }

    @Test
    fun a_lettered_list_inside_the_body_continues_as_letters() {
        // C. under B. is the third letter, not Roman 100: Return gives D.
        val text = "> [!toggle]+ A\n> B.  two\n> C.  three"
        val edit = MarkdownTyping.enter(text, text.length, BlockSplit.Kind.TOGGLE)!!
        assertEquals("$text\n> D.  ", edit.edit.text)
    }

    @Test
    fun enter_on_a_collapsed_header_opens_it_and_lands_in_the_body() {
        val text = "> [!toggle]- A\n> body"
        val edit = MarkdownTyping.enter(
            text, text.indexOf('A') + 1, BlockSplit.Kind.TOGGLE
        )!!
        assertEquals("> [!toggle]+ A\n> \n> body", edit.edit.text)
        assertEquals("> [!toggle]+ A\n> ".length, edit.edit.selectionStart)
    }

    @Test
    fun enter_outside_a_toggle_is_unaffected() {
        assertNull(MarkdownTyping.enter("plain", 5))
        val list = MarkdownTyping.enter("\u2022  one", 6)!!
        assertEquals("\u2022  one\n\u2022  ", list.edit.text)
        // A plain line sharing the toggle's block keeps the ordinary rules.
        val after = "> [!toggle]+ A\n> body\n\nplain"
        assertNull(
            MarkdownTyping.enter(after, after.length, BlockSplit.Kind.TOGGLE)
        )
        val listAfter = "> [!toggle]+ A\n> body\n\n\u2022  one"
        val continued = MarkdownTyping.enter(
            listAfter, listAfter.length, BlockSplit.Kind.TOGGLE
        )!!
        assertEquals("$listAfter\n\u2022  ", continued.edit.text)
    }

    @Test
    fun backspace_at_the_body_start_steps_out_keeping_the_words() {
        val text = "> [!toggle]+ A\n> body"
        val edit = MarkdownTyping.backspace(
            text, text.indexOf("body"), BlockSplit.Kind.TOGGLE
        )!!
        assertEquals("> [!toggle]+ A\nbody", edit.edit.text)
        assertEquals(text.indexOf("body") - 2, edit.edit.selectionStart)
    }

    @Test
    fun backspace_at_the_title_start_protects_the_marker() {
        val text = "> [!toggle]+ Title\n> body"
        val titleStart = text.indexOf("Title")
        val edit = MarkdownTyping.backspace(text, titleStart, BlockSplit.Kind.TOGGLE)!!
        assertEquals(text, edit.edit.text)
        assertEquals(titleStart, edit.edit.selectionStart)
    }
}

/**
 * The divider as one independent object (spec §8): one placeholder in the
 * visible text wherever the line sits, selected/copied/deleted as a whole,
 * with the surrounding text preserved and the stored form unchanged.
 */
class DividerObjectTest {

    private val divider = ListFormat.DIVIDER.repeat(26)
    private val text = "above\n$divider\nbelow"

    @Test
    fun a_divider_inside_a_block_renders_as_one_placeholder() {
        val rendered = RichText.render(text)
        assertEquals("above\n\u00A0\nbelow", rendered.text)
        assertEquals(
            listOf(LineKind.TEXT, LineKind.DIVIDER, LineKind.TEXT),
            rendered.lines.map { it.kind }
        )
        assertEquals(1, rendered.dividers.size)
        val line = rendered.dividers.first()
        assertEquals(6, line.origStart)
        assertEquals(32, line.origEnd)
        // Selecting the placeholder selects exactly the stored divider, so it
        // copies and moves as one object; the caret steps over it in one move.
        assertEquals(divider, text.substring(line.origStart, line.origEnd))
        assertEquals(line.origStart, rendered.visibleToOrig[line.visibleOffset])
        assertEquals(line.origEnd, rendered.visibleToOrig[line.visibleOffset + 1])
        assertEquals(line.visibleOffset, rendered.origToVisible[line.origStart])
        assertEquals(line.visibleOffset + 1, rendered.origToVisible[line.origEnd])
    }

    @Test
    fun a_page_break_is_not_a_divider_object() {
        val rendered = RichText.render("a\n--- page ---\nb")
        assertTrue(rendered.dividers.isEmpty())
        assertTrue(rendered.text.contains("--- page ---"))
    }

    @Test
    fun deleting_the_selected_divider_removes_the_whole_object() {
        // Exact selection, partial selection, and caret-on-it all delete whole.
        assertEquals(
            "above\nbelow",
            MarkdownTyping.deleteRange(text, 6, 32)!!.edit.text
        )
        assertEquals(
            "above\nbelow",
            MarkdownTyping.deleteRange(text, 10, 15)!!.edit.text
        )
        assertEquals(
            "above\nbelow",
            MarkdownTyping.backspace(text, 32)!!.edit.text
        )
        // Forward Delete with the caret before it (one stored char removed by
        // the field) is expanded to the whole object by the diff adapter.
        val forward = MarkdownTyping.onTextChanged(
            text, "above\n" + divider.drop(1) + "\nbelow", 6
        )!!
        assertEquals("above\nbelow", forward.edit.text)
        // The field deleting the exact selection leaves a blank line in the
        // raw text; the adapter closes it up.
        val selected = MarkdownTyping.onTextChanged(text, "above\n\nbelow", 6)!!
        assertEquals("above\nbelow", selected.edit.text)
        assertEquals(6, selected.edit.selectionStart)
    }

    @Test
    fun typing_over_a_selected_divider_replaces_the_whole_object() {
        val edit = MarkdownTyping.onTextChanged(text, "above\nx\nbelow", 7)!!
        assertEquals("above\nx\nbelow", edit.edit.text)
        assertEquals(7, edit.edit.selectionStart)
    }

    @Test
    fun backspace_below_and_delete_above_remove_the_object() {
        val below = MarkdownTyping.backspace(text, text.indexOf("below"))!!
        assertEquals("above\nbelow", below.edit.text)
        assertEquals(6, below.edit.selectionStart)
        // Delete at the end of the line above removes the newline beside the
        // divider in the raw text; the object goes with it.
        val above = MarkdownTyping.onTextChanged(
            text, "above" + divider + "\nbelow", 5
        )!!
        assertEquals("above\nbelow", above.edit.text)
        assertEquals(5, above.edit.selectionStart)
    }

    @Test
    fun enter_around_a_divider_never_splits_it() {
        val before = MarkdownTyping.enter(text, 6)!!
        assertEquals("above\n\n$divider\nbelow", before.edit.text)
        assertEquals(7, before.edit.selectionStart)
        val after = MarkdownTyping.enter(text, 32)!!
        assertEquals("above\n$divider\n\nbelow", after.edit.text)
        assertEquals(33, after.edit.selectionStart)
    }

    @Test
    fun typing_on_a_divider_lands_beside_it() {
        val after = MarkdownTyping.typed(text, 32, 'x')!!
        assertEquals("above\n$divider\nx\nbelow", after.edit.text)
        val before = MarkdownTyping.typed(text, 6, 'x')!!
        assertEquals("above\nx\n$divider\nbelow", before.edit.text)
    }

    @Test
    fun a_wider_selection_keeps_everything_outside_it() {
        val edit = MarkdownTyping.deleteRange(text, 2, 35)!!
        assertEquals("ablow", edit.edit.text)
    }

    @Test
    fun deleting_two_adjacent_dividers_leaves_no_blank_line() {
        val pair = "above\n$divider\n$divider\nbelow"
        // Both selected exactly: one outer newline goes too.
        assertEquals(
            "above\nbelow",
            MarkdownTyping.deleteRange(pair, 6, 6 + 26 + 1 + 26)!!.edit.text
        )
        // The field's raw result of that selection closes up the same way.
        val selected = MarkdownTyping.onTextChanged(pair, "above\n\nbelow", 6)!!
        assertEquals("above\nbelow", selected.edit.text)
        // One of the pair alone still deletes cleanly.
        assertEquals(
            "above\n$divider\nbelow",
            MarkdownTyping.deleteRange(pair, 6, 32)!!.edit.text
        )
    }

    @Test
    fun caret_before_an_indented_divider_acts_before_it() {
        val indented = "above\n  $divider\nbelow"
        val beforePlaceholder = 8 // after the two indent spaces
        val typed = MarkdownTyping.typed(indented, beforePlaceholder, 'x')!!
        assertEquals("above\nx\n  $divider\nbelow", typed.edit.text)
        val entered = MarkdownTyping.enter(indented, beforePlaceholder)!!
        assertEquals("above\n\n  $divider\nbelow", entered.edit.text)
    }

    @Test
    fun a_lone_divider_deletes_to_an_empty_block() {
        assertEquals("", MarkdownTyping.deleteRange(divider, 0, 26)!!.edit.text)
        assertEquals(
            "above",
            MarkdownTyping.deleteRange("above\n$divider", 6, 32)!!.edit.text
        )
    }
}
