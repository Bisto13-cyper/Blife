package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A weighted sheet: every row carries a mark and a weight, and the final percentage is the marks
 * weighed against each other. These tests fix the arithmetic, including the awkward cases: a row
 * with no weight, a sheet nobody has filled in, and a weight of zero.
 */
class WeightedSheetTest {

    @Test
    fun a_heavy_subject_counts_for_more_than_a_light_one() {
        // 100% at weight 3 and 50% at weight 1 -> (300 + 50) / 4 = 87.5
        val final = SheetMath.weightedFinal(listOf(100.0 to 3.0, 50.0 to 1.0))
        assertEquals(87.5, final!!, 0.0001)
    }

    @Test
    fun equal_weights_behave_like_a_plain_average() {
        val final = SheetMath.weightedFinal(listOf(80.0 to 1.0, 60.0 to 1.0, 100.0 to 1.0))
        assertEquals(80.0, final!!, 0.0001)
    }

    @Test
    fun rows_without_a_weight_or_a_mark_are_left_out_not_counted_as_zero() {
        val final = SheetMath.weightedFinal(listOf(90.0 to 2.0, null to 2.0, 40.0 to null, 90.0 to 0.0))
        assertEquals(90.0, final!!, 0.0001)
    }

    @Test
    fun a_sheet_with_nothing_filled_in_has_no_answer_instead_of_zero() {
        assertNull(SheetMath.weightedFinal(emptyList()))
        assertNull(SheetMath.weightedFinal(listOf(null to 1.0, 80.0 to null)))
        assertNull(SheetMath.weightedFinal(listOf(80.0 to 0.0)))
    }

    @Test
    fun a_bonus_mark_above_the_maximum_still_pulls_the_final_up() {
        // 110% at weight 1 and 90% at weight 1 -> 100
        val final = SheetMath.weightedFinal(listOf(110.0 to 1.0, 90.0 to 1.0))
        assertEquals(100.0, final!!, 0.0001)
    }

    @Test
    fun a_weighted_sheet_opens_with_a_mark_a_maximum_and_a_weight() {
        val columns = SheetCodec.defaultColumns(SheetType.WEIGHTED, "Item", "Exam", "Score", "Out of", "%", "Weight")
        assertEquals(
            listOf(ColumnKind.TEXT, ColumnKind.NUMBER, ColumnKind.NUMBER, ColumnKind.WEIGHT, ColumnKind.PERCENT),
            columns.map { it.kind }
        )
        // The percentage is worked out; the weight is his to type.
        assertEquals(true, columns.last().computed)
        assertEquals(false, columns.first { it.kind == ColumnKind.WEIGHT }.computed)
    }
}
