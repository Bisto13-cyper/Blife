package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exporting and importing. A plain CSV carries the table; our own BCSV carries the table and
 * everything that makes it a Blife sheet. The rules that matter: a round trip changes nothing, and
 * a file that is not ours - or is from another version - is refused with a reason instead of
 * being half-read into his data.
 */
class SheetExchangeTest {

    private val payload = SheetPayload(
        title = "Physics",
        type = SheetType.EXAMES,
        columns = listOf(
            SheetColumn("Subject", ColumnKind.TEXT),
            SheetColumn("Score", ColumnKind.NUMBER),
            SheetColumn("Out of", ColumnKind.NUMBER),
            SheetColumn("%", ColumnKind.PERCENT)
        ),
        bands = listOf(ColorBand(90.0, BandColor.GREEN), ColorBand(0.0, BandColor.RED)),
        restrictScores = true,
        rows = listOf(
            listOf("Mechanics", "18", "20", ""),
            listOf("Optics, light", "7", "10", ""),
            listOf("He said \"easy\"", "15", "20", "")
        ),
        note = "term one"
    )

    @Test
    fun bcsv_round_trips_everything_including_kinds_bands_and_rules() {
        val back = SheetExchange.fromBcsv(SheetExchange.toBcsv(payload))
        assertTrue(back is SheetExchange.Result.Ok)
        val read = (back as SheetExchange.Result.Ok).payload
        assertEquals(payload.title, read.title)
        assertEquals(payload.type, read.type)
        assertEquals(payload.columns, read.columns.map { it.copy(id = "") })
        assertTrue(read.columns.all { it.id.isNotBlank() })
        assertEquals(payload.restrictScores, read.restrictScores)
        assertEquals(payload.note, read.note)
        assertEquals(payload.rows, read.rows)
        assertEquals(payload.bands.map { it.minPercent to it.color }, read.bands.map { it.minPercent to it.color })
    }

    @Test
    fun a_file_that_is_not_ours_is_refused_by_name() {
        val answer = SheetExchange.fromBcsv("name,score\nAli,10")
        assertEquals(
            SheetExchange.Problem.NOT_A_SHEET,
            (answer as SheetExchange.Result.Refused).problem
        )
    }

    @Test
    fun a_file_from_another_version_is_refused_with_its_version_number() {
        val text = SheetExchange.toBcsv(payload)
            .replaceFirst("${SheetExchange.MAGIC} ${SheetExchange.VERSION}", "${SheetExchange.MAGIC} 99")
        val answer = SheetExchange.fromBcsv(text) as SheetExchange.Result.Refused
        assertEquals(SheetExchange.Problem.UNSUPPORTED_VERSION, answer.problem)
        assertEquals(99, answer.version)
    }

    @Test
    fun a_damaged_body_is_refused_instead_of_being_guessed_at() {
        val text = "${SheetExchange.MAGIC} 1\n{not json"
        assertEquals(
            SheetExchange.Problem.UNREADABLE,
            (SheetExchange.fromBcsv(text) as SheetExchange.Result.Refused).problem
        )
    }

    @Test
    fun plain_csv_carries_the_table_and_quotes_the_awkward_cells() {
        val csv = SheetExchange.toCsv(payload)
        assertTrue(csv.startsWith("Subject,Score,Out of,%"))
        assertTrue(csv.contains("\"Optics, light\""))
        assertTrue(csv.contains("\"He said \"\"easy\"\"\""))
        val back = SheetExchange.fromCsv(csv) as SheetExchange.Result.Ok
        assertEquals(4, back.payload.columns.size)
        assertEquals("Optics, light", back.payload.rows[1][0])
        assertEquals("He said \"easy\"", back.payload.rows[2][0])
        // A plain file cannot promise kinds, so nothing is claimed.
        assertTrue(back.payload.columns.all { it.kind == ColumnKind.TEXT })
    }

    @Test
    fun csv_reading_handles_a_quoted_newline_and_crlf() {
        val rows = SheetExchange.readCsv("a,b\r\n\"two\nlines\",3\r\n")
        assertEquals(listOf("a", "b"), rows[0])
        assertEquals("two\nlines", rows[1][0])
        assertEquals("3", rows[1][1])
    }

    @Test
    fun an_empty_csv_is_refused_rather_than_making_an_empty_sheet() {
        assertEquals(
            SheetExchange.Problem.EMPTY,
            (SheetExchange.fromCsv("") as SheetExchange.Result.Refused).problem
        )
    }

    @Test
    fun a_model_file_says_it_is_a_model_and_comes_back_as_one() {
        val model = payload.copy(kind = SheetExchange.KIND_MODEL, rows = emptyList())
        val back = SheetExchange.fromBcsv(SheetExchange.toBcsv(model)) as SheetExchange.Result.Ok
        assertEquals(SheetExchange.KIND_MODEL, back.payload.kind)
        assertEquals(payload.columns, back.payload.columns.map { it.copy(id = "") })
    }

    @Test
    fun a_file_that_forgets_its_kind_is_read_as_a_sheet_not_a_model() {
        val text = SheetExchange.toBcsv(payload).replace("\"kind\":\"model\"", "\"kind\":\"\"")
        val back = SheetExchange.fromBcsv(text) as SheetExchange.Result.Ok
        assertEquals(SheetExchange.KIND_SHEET, back.payload.kind)
    }

    @Test
    fun a_model_file_with_no_columns_is_refused() {
        val text = "${SheetExchange.MAGIC} 1\n" + MiniJson.write(
            MiniJson.obj(
                "kind" to MiniJson.str(SheetExchange.KIND_MODEL),
                "title" to MiniJson.str("Empty"),
                "columns" to MiniJson.arr(emptyList())
            )
        )
        assertEquals(
            SheetExchange.Problem.NO_COLUMNS,
            (SheetExchange.fromBcsv(text) as SheetExchange.Result.Refused).problem
        )
    }

    @Test
    fun a_row_that_is_short_or_long_is_fitted_to_the_columns() {
        val back = SheetExchange.fromCsv("a,b,c\n1,2\n1,2,3,4") as SheetExchange.Result.Ok
        assertEquals(3, back.payload.rows[0].size)
        assertEquals(3, back.payload.rows[1].size)
    }
}
