package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The featured columns: what a column does, what may be typed in it, the word it writes by
 * itself, and the values printed under it. Pure arithmetic and pure text rules, so the sheet's
 * answers are tested rather than trusted.
 */
class SheetColumnsTest {

    @Test
    fun a_number_column_refuses_letters_and_keeps_a_half_typed_number() {
        assertEquals("12.5", ColumnRules.accept(ColumnRule.NUMBER, "12.5", emptyList()))
        assertEquals("1", ColumnRules.accept(ColumnRule.NUMBER, "1a", emptyList()))
        assertEquals("", ColumnRules.accept(ColumnRule.NUMBER, "", emptyList()))
        assertEquals("90%", ColumnRules.accept(ColumnRule.PERCENT, "90%", emptyList()))
    }

    @Test
    fun a_text_column_refuses_digits_so_a_mark_cannot_slip_into_a_name() {
        assertEquals("Mechanics", ColumnRules.accept(ColumnRule.TEXT, "Mechanics", emptyList()))
        // The digit is refused as it is typed, so the letters before it are kept.
        assertEquals("Mechanics", ColumnRules.accept(ColumnRule.TEXT, "Mechanics7", emptyList()))
    }

    @Test
    fun an_emoji_column_only_takes_emoji() {
        assertEquals("\uD83D\uDE00", ColumnRules.accept(ColumnRule.EMOJI, "\uD83D\uDE00", emptyList()))
        assertEquals("", ColumnRules.accept(ColumnRule.EMOJI, "a", emptyList()))
    }

    @Test
    fun choices_are_offered_while_typing() {
        val choices = listOf("Pass", "Fail", "Pending")
        assertEquals(listOf("Pending"), ColumnRules.matchingChoices(choices, "Pe"))
        assertEquals(choices, ColumnRules.matchingChoices(choices, ""))
    }

    @Test
    fun a_sum_column_prints_the_total_under_it() {
        val column = SheetColumn("Score", ColumnKind.SUM)
        assertEquals(45.0, SheetGrid.footer(column, listOf("10", "20", "", "15"))!!, 0.0001)
    }

    @Test
    fun an_average_column_ignores_the_empty_cells() {
        val column = SheetColumn("Score", ColumnKind.AVERAGE)
        assertEquals(15.0, SheetGrid.footer(column, listOf("10", "20", ""))!!, 0.0001)
    }

    @Test
    fun a_count_column_counts_the_rows_that_have_a_value() {
        val column = SheetColumn("Score", ColumnKind.COUNT)
        assertEquals(2.0, SheetGrid.footer(column, listOf("10", "", "20"))!!, 0.0001)
    }

    @Test
    fun a_column_that_only_shows_a_row_value_has_no_footer() {
        assertNull(SheetGrid.footer(SheetColumn("Score", ColumnKind.NUMBER), listOf("1", "2")))
        assertNull(SheetGrid.footer(SheetColumn("%", ColumnKind.PERCENT), listOf("1", "2")))
    }

    @Test
    fun a_formula_adds_subtracts_multiplies_and_divides_the_totals_it_reads() {
        val totals = listOf<Double?>(10.0, 5.0)
        assertEquals(15.0, SheetMath.formula(totals, FormulaOp.PLUS)!!, 0.0001)
        assertEquals(5.0, SheetMath.formula(totals, FormulaOp.MINUS)!!, 0.0001)
        assertEquals(50.0, SheetMath.formula(totals, FormulaOp.TIMES)!!, 0.0001)
        assertEquals(2.0, SheetMath.formula(totals, FormulaOp.DIVIDE)!!, 0.0001)
    }

    @Test
    fun a_formula_with_a_missing_column_or_a_division_by_zero_has_no_answer() {
        assertNull(SheetMath.formula(listOf(10.0, null), FormulaOp.PLUS))
        assertNull(SheetMath.formula(emptyList(), FormulaOp.PLUS))
        assertNull(SheetMath.formula(listOf(10.0, 0.0), FormulaOp.DIVIDE))
    }

    @Test
    fun the_word_appears_only_when_the_value_reaches_the_line() {
        val rule = WordRule(90.0, "ممتاز")
        assertEquals("ممتاز", SheetMath.wordFor(95.0, rule))
        assertEquals("ممتاز", SheetMath.wordFor(90.0, rule))
        assertNull(SheetMath.wordFor(89.9, rule))
        assertNull(SheetMath.wordFor(null, rule))
        assertNull(SheetMath.wordFor(99.0, null))
    }

    @Test
    fun a_column_keeps_its_rules_and_its_word_through_the_store() {
        val column = SheetColumn(
            name = "الدرجة",
            kind = ColumnKind.NUMBER,
            rule = ColumnRule.CHOICES,
            choices = listOf("ناجح", "راسب"),
            formula = listOf(0, 2),
            formulaOp = FormulaOp.MINUS,
            wordRule = WordRule(50.0, "ناجح")
        )
        val back = SheetCodec.decodeColumns(SheetCodec.encodeColumns(listOf(column))).first()
        assertEquals(column, back)
    }

    @Test
    fun an_old_column_without_rules_still_opens_as_a_plain_text_column() {
        val old = SheetCodec.encodeColumns(listOf(SheetColumn("A", ColumnKind.TEXT)))
        val back = SheetCodec.decodeColumns(old).first()
        assertEquals(ColumnRule.ANY, back.rule)
        assertNull(back.wordRule)
        assertTrue(back.choices.isEmpty())
    }

    @Test
    fun a_colour_rule_keeps_the_colour_he_picked() {
        val bands = listOf(ColorBand(80.0, BandColor.GREEN, "#00C853"), ColorBand(0.0, BandColor.RED))
        val back = SheetCodec.decodeBands(SheetCodec.encodeBands(bands))
        assertEquals("#00C853", back.first().custom)
        assertNull(back.last().custom)
    }
}
