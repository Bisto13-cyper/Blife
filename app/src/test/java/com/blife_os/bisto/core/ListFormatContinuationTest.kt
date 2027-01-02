package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Return inside a checklist or a dash-bullet list: the marker carries to the next line (a done
 * box reopens), and Return on an empty item leaves the list for a plain line.
 */
class ListFormatContinuationTest {

    private fun pressReturn(before: String): TextEdit {
        val after = "$before\n"
        return ListFormat.autoFormat(before, after, after.length)!!
    }

    @Test
    fun return_after_an_open_check_carries_an_open_box_on() {
        val edit = pressReturn("- [ ] buy milk")
        assertEquals("- [ ] buy milk\n- [ ] ", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
        assertEquals(edit.text.length, edit.selectionEnd)
    }

    @Test
    fun return_after_a_done_check_reopens_the_box() {
        assertEquals("- [x] buy milk\n- [ ] ", pressReturn("- [x] buy milk").text)
        assertEquals("- [X] buy milk\n- [ ] ", pressReturn("- [X] buy milk").text)
    }

    @Test
    fun return_on_an_empty_check_removes_the_marker() {
        val edit = pressReturn("- [ ] task\n- [ ] ")
        assertEquals("- [ ] task\n\n", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
        // The bare marker with no trailing space exits the same way.
        assertEquals("- [ ] task\n\n", pressReturn("- [ ] task\n- [ ]").text)
        assertEquals("\n", pressReturn("- [x] ").text)
    }

    @Test
    fun return_after_a_dash_bullet_carries_the_dash_on() {
        val edit = pressReturn("- buy milk")
        assertEquals("- buy milk\n- ", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
    }

    @Test
    fun return_on_an_empty_dash_bullet_exits_the_list() {
        val edit = pressReturn("- buy milk\n- ")
        assertEquals("- buy milk\n\n", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
    }

    @Test
    fun a_checklist_keeps_its_indent_on_the_next_line() {
        assertEquals("  - [ ] task\n  - [ ] ", pressReturn("  - [ ] task").text)
        assertEquals("  - item\n  - ", pressReturn("  - item").text)
    }

    @Test
    fun return_in_the_middle_of_a_check_splits_it_under_a_new_box() {
        val before = "- [ ] buy milk"
        val after = "- [ ] buy\n milk"
        val edit = ListFormat.autoFormat(before, after, "- [ ] buy\n".length)!!
        assertEquals("- [ ] buy\n- [ ]  milk", edit.text)
    }

    // ---- alphabetic lists: C is a letter after B, not the Roman hundred ----

    /** Presses Return at the end of the last item until the list has [items] items. */
    private fun returnSequence(first: String, items: Int): String {
        var text = first
        repeat(items - 1) { text = pressReturn(text).text + "x" }
        return text
    }

    @Test
    fun return_after_c_in_a_letter_list_gives_d_not_ci() {
        assertEquals(
            "A.  one\nB.  two\nC.  three\nD.  ",
            pressReturn("A.  one\nB.  two\nC.  three").text
        )
        val labels = ('A'..'Z').map { it.toString() } + "AA"
        assertEquals(
            labels.map { "$it.  x" },
            returnSequence("A.  x", labels.size).split("\n")
        )
    }

    @Test
    fun return_walks_roman_one_to_ten_without_turning_into_letters() {
        val labels = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
        assertEquals(
            labels.map { "$it.  x" },
            returnSequence("I.  x", labels.size).split("\n")
        )
    }

    @Test
    fun an_ambiguous_token_is_read_in_the_context_of_the_line_above() {
        assertEquals(ListStyle.UPPER_ALPHA to 3, ListFormat.orderedStyleOf("C", "B.  two"))
        assertEquals(ListStyle.UPPER_ALPHA to 4, ListFormat.orderedStyleOf("D", "C.  three"))
        assertEquals(ListStyle.UPPER_ALPHA to 9, ListFormat.orderedStyleOf("I", "H.  eight"))
        assertEquals(ListStyle.ROMAN to 2, ListFormat.orderedStyleOf("II", "I.  one"))
        assertEquals(ListStyle.ROMAN to 5, ListFormat.orderedStyleOf("V", "IV.  four"))
        // On its own the token keeps its old reading.
        assertEquals(ListStyle.ROMAN to 100, ListFormat.orderedStyleOf("C"))
        assertEquals(ListStyle.ROMAN to 100, ListFormat.orderedStyleOf("C", null))
    }

    @Test
    fun renumber_treats_a_b_c_d_as_one_letter_run() {
        // A skipped letter is pulled back into sequence, C and D included.
        assertEquals(
            "A.  one\nB.  two\nC.  four\nD.  five",
            ListFormat.renumber("A.  one\nB.  two\nD.  four\nE.  five", 0)!!.text
        )
        // The duplicate a split leaves behind renumbers on instead of breaking the run.
        val split = "A.  one\nB.  two\nC.  \nC.  three\nD.  four"
        assertEquals(
            "A.  one\nB.  two\nC.  \nD.  three\nE.  four",
            ListFormat.renumber(split, "A.  one\nB.  two\nC.  ".length)!!.text
        )
        // A Roman run renumbers as Roman, exactly as before.
        assertEquals(
            "I.  one\nII.  two\nIII.  four",
            ListFormat.renumber("I.  one\nII.  two\nIV.  four", 0)!!.text
        )
    }

    @Test
    fun toolbar_apply_upper_alpha_walks_a_to_z_then_doubles() {
        val plain = (1..30).joinToString("\n") { "item $it" }
        val applied = ListFormat.apply(plain, 0, plain.length, ListStyle.UPPER_ALPHA)
        val labels = ('A'..'Z').map { it.toString() } + listOf("AA", "AB", "AC", "AD")
        assertEquals(
            labels.mapIndexed { index, label -> "$label.  item ${index + 1}" },
            applied.text.split("\n")
        )
        // Applying it over a letter list that already contains C and D replaces the
        // markers instead of stacking new ones in front of them.
        val relabelled = ListFormat.apply(
            "A.  one\nB.  two\nC.  three\nD.  four", 0, 31, ListStyle.NUMBER
        )
        assertEquals("1.  one\n2.  two\n3.  three\n4.  four", relabelled.text)
    }
}
