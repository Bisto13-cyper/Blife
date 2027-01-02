package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Special rows work over the whole table, can target more than one column, and survive being stored.
 */
class SpecialRowsTest {

    private val table = listOf(
        listOf("10", "20"),
        listOf("30", "40"),
        listOf("", "50")
    )

    @Test
    fun a_sum_row_adds_every_number_in_the_columns_it_names() {
        val row = SpecialRow(SpecialKind.SUM, columns = listOf(0, 1))
        assertEquals("150", SpecialRows.value(row, table))
    }

    @Test
    fun an_average_row_averages_the_numbers_that_are_there() {
        val row = SpecialRow(SpecialKind.AVERAGE, columns = listOf(0))
        assertEquals("20", SpecialRows.value(row, table))
    }

    @Test
    fun a_count_row_counts_values_not_empty_cells() {
        val row = SpecialRow(SpecialKind.COUNT, columns = listOf(1))
        assertEquals("3", SpecialRows.value(row, table))
    }

    @Test
    fun a_row_with_nothing_to_read_draws_nothing_rather_than_a_zero() {
        val row = SpecialRow(SpecialKind.SUM, columns = listOf(5))
        assertEquals("", SpecialRows.value(row, table))
    }

    @Test
    fun several_special_rows_live_in_one_table_and_keep_their_order() {
        val rows = listOf(
            SpecialRow(SpecialKind.SUM, columns = listOf(0)),
            SpecialRow(SpecialKind.AVERAGE, label = "Mean", columns = listOf(0)),
            SpecialRow(SpecialKind.FORMULA, formula = "SUM(1) + 2", columns = listOf(0, 1))
        )
        val back = SpecialRows.decode(SpecialRows.encode(rows))
        assertEquals(rows, back)
        assertEquals("Average", SpecialRows.label(rows[1].copy(label = "")))
        assertEquals("Mean", SpecialRows.label(rows[1]))
    }

    @Test
    fun a_formula_row_is_worked_out_from_the_columns_it_names() {
        val row = SpecialRow(SpecialKind.FORMULA, columns = listOf(0, 1), formula = "{0} + {1}")
        assertEquals("150", SpecialRows.value(row, table))
    }

    @Test
    fun a_formula_is_checked_against_the_columns_that_exist() {
        val names = listOf("Maths", "Science")
        assertTrue(Formula.check("{Maths} + 2", names) is Formula.Check.Ok)
        val unknown = Formula.check("{History} + 2", names) as Formula.Check.Problem
        assertEquals(Formula.Issue.UNKNOWN_COLUMN, unknown.reason)
        assertEquals("History", unknown.detail)
    }

    @Test
    fun a_missing_bracket_and_an_unknown_function_are_named_for_what_they_are() {
        val names = listOf("Maths")
        assertEquals(
            Formula.Issue.MISSING_BRACKET,
            (Formula.check("{Maths} + (2", names) as Formula.Check.Problem).reason
        )
        assertEquals(
            Formula.Issue.UNKNOWN_FUNCTION,
            (Formula.check("TOTAL({Maths})", names) as Formula.Check.Problem).reason
        )
        assertEquals(
            Formula.Issue.EMPTY,
            (Formula.check("   ", names) as Formula.Check.Problem).reason
        )
    }

    @Test
    fun the_arithmetic_does_the_ordinary_things_in_the_ordinary_order() {
        assertEquals("14", Formula.value("2 + 3 * 4", emptyMap()))
        assertEquals("20", Formula.value("(2 + 3) * 4", emptyMap()))
        assertEquals("5", Formula.value("10 / 2", emptyMap()))
        assertEquals("8", Formula.value("ROUND(7.6)", emptyMap()))
    }

    @Test
    fun a_formula_can_never_do_anything_but_arithmetic() {
        // Anything that is not a number, an operator, a bracket or a known function is a visible
        // #VALUE error rather than being run (or silently becoming 0).
        assertEquals("#VALUE", Formula.value("System.exit(0)", emptyMap()))
    }
}
