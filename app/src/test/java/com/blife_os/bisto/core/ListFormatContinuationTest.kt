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
}
