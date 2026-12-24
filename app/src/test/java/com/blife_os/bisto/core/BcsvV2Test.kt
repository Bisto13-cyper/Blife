package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A model file carries the conditions, not only the column names, and an older file is still read.
 */
class BcsvV2Test {

    private fun model() = SheetPayload(
        title = "Marks model",
        type = SheetType.EXAMES,
        columns = listOf(
            SheetColumn("Maths", ColumnKind.NUMBER, rule = ColumnRule.NUMBER),
            SheetColumn(
                "Result",
                ColumnKind.TEXT,
                rule = ColumnRule.CHOICES,
                choices = listOf("Pass", "Fail"),
                wordRule = WordRule(50.0, "Pass")
            )
        ),
        bands = SheetMath.defaultBands(),
        restrictScores = true,
        rows = emptyList(),
        kind = SheetExchange.KIND_MODEL,
        description = "Two columns, marks held to the maximum",
        specialRows = listOf(SpecialRow(SpecialKind.SUM, columns = listOf(0))),
        theme = SheetTheme(name = "Night", ground = "#000000")
    )

    @Test
    fun a_model_written_today_keeps_its_conditions() {
        val text = SheetExchange.toBcsv(model())
        val back = SheetExchange.fromBcsv(text)
        assertTrue(back is SheetExchange.Result.Ok)
        val payload = (back as SheetExchange.Result.Ok).payload
        assertEquals(ColumnRule.CHOICES, payload.columns[1].rule)
        assertEquals(listOf("Pass", "Fail"), payload.columns[1].choices)
        assertEquals(WordRule(50.0, "Pass"), payload.columns[1].wordRule)
        assertEquals(ColumnRule.NUMBER, payload.columns[0].rule)
    }

    @Test
    fun a_model_keeps_its_description_special_rows_and_theme() {
        val payload = (SheetExchange.fromBcsv(SheetExchange.toBcsv(model())) as SheetExchange.Result.Ok).payload
        assertEquals("Two columns, marks held to the maximum", payload.description)
        assertEquals(1, payload.specialRows.size)
        assertEquals(SpecialKind.SUM, payload.specialRows.first().kind)
        assertEquals("#000000", payload.theme.ground)
    }

    @Test
    fun a_model_is_recognised_as_a_model_and_not_as_a_sheet() {
        val payload = (SheetExchange.fromBcsv(SheetExchange.toBcsv(model())) as SheetExchange.Result.Ok).payload
        assertEquals(SheetExchange.KIND_MODEL, payload.kind)
        assertTrue(payload.rows.isEmpty())
    }

    @Test
    fun the_file_says_which_version_it_is_in_two_places() {
        val text = SheetExchange.toBcsv(model())
        assertTrue(text.startsWith("#BLIFE-BCSV 2"))
        assertTrue(text.contains("\"schemaVersion\""))
    }

    @Test
    fun an_older_version_one_file_is_still_read() {
        // Exactly what the app wrote before today: names and kinds only.
        val old = "#BLIFE-BCSV 1\n" + """
            {"title":"Old","note":"","kind":"sheet","type":"SIMPLE","restrict":false,
             "columns":[{"name":"A","kind":"TEXT"},{"name":"B","kind":"NUMBER"}],
             "bands":[{"min":50,"color":"AMBER"}],
             "rows":[["1","2"]]}
        """.trimIndent()
        val result = SheetExchange.fromBcsv(old)
        assertTrue(result is SheetExchange.Result.Ok)
        val payload = (result as SheetExchange.Result.Ok).payload
        assertEquals(2, payload.columns.size)
        assertEquals("A", payload.columns[0].name)
        assertEquals(1, payload.rows.size)
        assertEquals("", payload.description)
        assertTrue(payload.specialRows.isEmpty())
    }

    @Test
    fun a_file_from_a_future_version_is_refused_by_number_not_half_read() {
        val text = SheetExchange.toBcsv(model()).replaceFirst("#BLIFE-BCSV 2", "#BLIFE-BCSV 9")
        val result = SheetExchange.fromBcsv(text)
        assertTrue(result is SheetExchange.Result.Refused)
        assertEquals(9, (result as SheetExchange.Result.Refused).version)
    }
}
