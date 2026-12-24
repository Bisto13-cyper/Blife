package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tables edited as tables: rows and columns come and go without the surrounding page moving, and
 * a cell can never break the block apart.
 */
class TablesTest {

    private val page = "intro\n\n| Name | Age |\n| --- | --- |\n| Ali | 30 |\n\noutro"

    @Test
    fun a_table_is_read_with_its_header_and_its_rows() {
        val table = Tables.tables(page).single()
        assertEquals(2, table.columns)
        assertEquals(2, table.rowCount)
        assertEquals("Name", table.cell(0, 0))
        assertEquals("Ali", table.cell(1, 0))
        assertEquals("30", table.cell(1, 1))
    }

    @Test
    fun the_table_under_the_caret_is_found_and_nothing_outside_it() {
        val inside = page.indexOf("Ali") + 1
        assertNotNull(Tables.tableAt(page, inside))
        assertNull(Tables.tableAt(page, 1))
        assertNull(Tables.tableAt(page, page.length - 1))
    }

    @Test
    fun creating_a_table_writes_a_header_a_separator_and_the_rows_asked_for() {
        val edit = Tables.create("hello", 5, rows = 3, columns = 2)
        val table = Tables.tableAt(edit.text, edit.selectionStart)
        assertNotNull(table)
        assertEquals(2, table!!.columns)
        assertEquals(3, table.rowCount)
        assertTrue(table.separatorIndex >= 0)
        assertTrue(edit.text.startsWith("hello"))
        assertTrue(edit.text.contains("---"))
    }

    @Test
    fun a_new_row_lands_under_the_separator_and_not_above_it() {
        val table = Tables.tables(page).single()
        val edit = Tables.addRow(page, table, afterRow = 0)
        val next = Tables.tables(edit.text).single()
        assertEquals(3, next.rowCount)
        assertEquals(2, next.columns)
        // The separator still sits directly under the header.
        assertEquals(1, next.separatorIndex)
        assertEquals("Name", next.cell(0, 0))
        assertEquals("Ali", next.cell(2, 0))
    }

    @Test
    fun a_new_column_widens_every_row() {
        val table = Tables.tables(page).single()
        val edit = Tables.addColumn(page, table, afterColumn = 0)
        val next = Tables.tables(edit.text).single()
        assertEquals(3, next.columns)
        assertEquals("Name", next.cell(0, 0))
        assertEquals("Age", next.cell(0, 2))
    }

    @Test
    fun the_header_row_and_the_last_column_are_kept() {
        val table = Tables.tables(page).single()
        assertNull(Tables.removeRow(page, table, row = 0))
        assertNull(Tables.removeColumn(page, table, column = 0).takeIf { table.columns <= 1 })
        val oneColumn = Tables.tables("| a |\n| --- |\n| b |").single()
        assertEquals(1, oneColumn.columns)
        assertNull(Tables.removeColumn("| a |\n| --- |\n| b |", oneColumn, 0))
    }

    @Test
    fun a_data_row_can_be_taken_away() {
        val table = Tables.tables(page).single()
        val edit = Tables.removeRow(page, table, row = 1)
        assertNotNull(edit)
        val next = Tables.tables(edit!!.text).single()
        assertEquals(1, next.rowCount)
        assertEquals("Name", next.cell(0, 0))
        assertFalse(edit.text.contains("Ali"))
    }

    @Test
    fun a_cell_is_rewritten_without_touching_its_neighbours() {
        val table = Tables.tables(page).single()
        val edit = Tables.setCell(page, table, row = 1, column = 1, value = "31")
        assertNotNull(edit)
        val next = Tables.tables(edit!!.text).single()
        assertEquals("Ali", next.cell(1, 0))
        assertEquals("31", next.cell(1, 1))
        assertEquals("Name", next.cell(0, 0))
        assertTrue(edit.text.startsWith("intro\n\n"))
        assertTrue(edit.text.endsWith("\n\noutro"))
    }

    @Test
    fun a_bar_typed_in_a_cell_does_not_open_a_new_column() {
        val table = Tables.tables(page).single()
        val edit = Tables.setCell(page, table, row = 1, column = 0, value = "Ali | Bob")
        assertNotNull(edit)
        val next = Tables.tables(edit!!.text).single()
        assertEquals(2, next.columns)
        assertEquals("Ali | Bob", next.cell(1, 0))
    }

    @Test
    fun a_line_break_in_a_cell_becomes_a_space_so_the_block_stays_a_table() {
        val table = Tables.tables(page).single()
        val edit = Tables.setCell(page, table, row = 1, column = 1, value = "3\n1")
        assertNotNull(edit)
        val next = Tables.tables(edit!!.text).single()
        assertEquals("3 1", next.cell(1, 1))
    }

    @Test
    fun every_line_of_the_block_is_padded_to_the_same_width() {
        val table = Tables.tables(page).single()
        val edit = Tables.setCell(page, table, row = 1, column = 0, value = "Mohamed Ibrahim")
        assertNotNull(edit)
        val block = edit!!.text.split("\n").filter { it.startsWith("|") }
        assertEquals(1, block.map { it.length }.distinct().size)
    }

    @Test
    fun a_table_missing_its_separator_gets_one() {
        val broken = "| a | b |\n| c | d |"
        val table = Tables.tables(broken).single()
        assertEquals(-1, table.separatorIndex)
        val edit = Tables.setCell(broken, table, row = 0, column = 0, value = "x")
        assertNotNull(edit)
        val next = Tables.tables(edit!!.text).single()
        assertEquals(1, next.separatorIndex)
        assertEquals("x", next.cell(0, 0))
    }

    @Test
    fun moving_between_cells_wraps_in_both_directions() {
        val table = Tables.tables(page).single()
        assertEquals(0 to 1, Tables.nextCell(table, 0, 0))
        assertEquals(1 to 0, Tables.nextCell(table, 0, 1))
        assertEquals(0 to 0, Tables.nextCell(table, 1, 1))
        assertEquals(1 to 1, Tables.previousCell(table, 0, 0))
    }

    @Test
    fun the_caret_after_an_edit_sits_in_the_cell_that_changed() {
        val table = Tables.tables(page).single()
        val edit = Tables.setCell(page, table, row = 1, column = 1, value = "44")
        assertNotNull(edit)
        val caretLine = Toggles.lineOfOffset(edit!!.text, edit.selectionStart)
        assertTrue(edit.text.split("\n")[caretLine].contains("44"))
    }
}
