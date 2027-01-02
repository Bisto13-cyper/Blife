package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A model wider than a phone screen: twenty columns are allowed, they survive the model file, and
 * nothing in the middle is dropped on the way.
 */
class WideModelTest {

    private fun wide(count: Int) = SheetPayload(
        title = "Wide",
        type = SheetType.SIMPLE,
        columns = (1..count).map { index ->
            SheetColumn(
                name = "Column " + index,
                kind = if (index % 2 == 0) ColumnKind.NUMBER else ColumnKind.TEXT,
                rule = if (index % 2 == 0) ColumnRule.NUMBER else ColumnRule.ANY
            )
        },
        bands = SheetMath.defaultBands(),
        restrictScores = false,
        rows = emptyList(),
        kind = SheetExchange.KIND_MODEL
    )

    @Test
    fun twenty_columns_are_allowed_and_a_twenty_first_is_not() {
        assertEquals(20, SheetModels.MAX_COLUMNS)
        assertTrue(SheetModels.MAX_COLUMNS > 8)
    }

    @Test
    fun a_model_wider_than_eight_columns_survives_the_model_file() {
        val payload = wide(12)
        val back = SheetExchange.fromBcsv(SheetExchange.toBcsv(payload)) as SheetExchange.Result.Ok
        assertEquals(12, back.payload.columns.size)
        assertEquals("Column 1", back.payload.columns.first().name)
        assertEquals("Column 12", back.payload.columns.last().name)
        assertEquals(ColumnKind.NUMBER, back.payload.columns[1].kind)
        assertEquals(ColumnRule.NUMBER, back.payload.columns[1].rule)
    }

    @Test
    fun the_widest_allowed_model_survives_too() {
        val payload = wide(SheetModels.MAX_COLUMNS)
        val back = SheetExchange.fromBcsv(SheetExchange.toBcsv(payload)) as SheetExchange.Result.Ok
        assertEquals(SheetModels.MAX_COLUMNS, back.payload.columns.size)
    }

    @Test
    fun the_column_list_the_model_editor_draws_keeps_every_column_in_order() {
        val columns = wide(20).columns
        val decoded = SheetCodec.decodeColumns(SheetCodec.encodeColumns(columns))
        assertEquals(20, decoded.size)
        assertEquals(columns.map { it.name }, decoded.map { it.name })
        assertEquals(columns.map { it.kind }, decoded.map { it.kind })
    }

    @Test
    fun a_wide_model_can_carry_special_rows_over_its_far_columns() {
        val payload = wide(20).copy(
            specialRows = listOf(SpecialRow(SpecialKind.SUM, columns = listOf(0, 10, 19)))
        )
        val back = SheetExchange.fromBcsv(SheetExchange.toBcsv(payload)) as SheetExchange.Result.Ok
        assertEquals(listOf(0, 10, 19), back.payload.specialRows.single().columns)
    }
}
