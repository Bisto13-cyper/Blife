package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressions for the 0.47.1 phone-test "sheet crashes immediately":
 * legacy footer formulas that reference themselves/each other recursed
 * until StackOverflowError on first composition, and one formula-type
 * column over the default ten rows took factorial time to display.
 * Malformed/legacy data must degrade visibly (#REF/#VALUE/dash), never
 * crash or freeze the sheet open.
 */
class SheetCrashRegressionTest {

    private fun rows(count: Int, vararg values: String): List<List<TypedCell>> =
        List(count) { values.map { TypedCell.text(it) } }

    // ---- legacy footer formulas ----

    @Test
    fun `footer formula referencing itself reads REF instead of overflowing`() {
        // The old column dialog offered a FORMULA column its own index.
        val columns = listOf(
            SheetColumn("Score", ColumnKind.NUMBER, id = "score"),
            SheetColumn("Total", ColumnKind.FORMULA, formula = listOf(1), id = "total")
        )
        val result = SheetCompute.footer(columns, rows(2, "10", ""), 1)
        assertEquals(Formula.Result.Error("#VALUE"), result)
    }

    @Test
    fun `footer formulas referencing each other read REF instead of overflowing`() {
        val columns = listOf(
            SheetColumn("A", ColumnKind.FORMULA, formula = listOf(1), id = "a"),
            SheetColumn("B", ColumnKind.FORMULA, formula = listOf(0), id = "b")
        )
        assertEquals(
            Formula.Result.Error("#VALUE"),
            SheetCompute.footer(columns, rows(1, "1", "2"), 0)
        )
        assertEquals(
            Formula.Result.Error("#VALUE"),
            SheetCompute.footer(columns, rows(1, "1", "2"), 1)
        )
    }

    @Test
    fun `footer formula over a sum column still works`() {
        val columns = listOf(
            SheetColumn("Score", ColumnKind.SUM, id = "score"),
            SheetColumn("Double", ColumnKind.FORMULA, formula = listOf(0), id = "dbl")
        )
        val result = SheetCompute.footer(columns, rows(2, "10", ""), 1)
        assertEquals(20.0, (result as Formula.Result.Value).value, 0.0)
    }

    @Test
    fun `footer formula with out of range and negative sources degrades`() {
        val columns = listOf(
            SheetColumn("Score", ColumnKind.NUMBER, id = "score"),
            SheetColumn(
                "Total", ColumnKind.FORMULA,
                formula = listOf(9, -1), id = "total"
            )
        )
        assertEquals(
            Formula.Result.Error("#VALUE"),
            SheetCompute.footer(columns, rows(1, "10", ""), 1)
        )
    }

    // ---- formula-type columns ----

    @Test
    fun `formula column over many rows evaluates in linear time`() {
        val columns = listOf(
            SheetColumn("Score", ColumnKind.NUMBER, id = "score"),
            SheetColumn(
                "Double", ColumnKind.TEXT, id = "dbl",
                type = CellType.FORMULA, formulaExpr = "{score} * 2"
            )
        )
        // 30 rows: the unmemoised evaluator needed factorial time and
        // froze the sheet on open (10 rows already took ~11 s per cell).
        val table = List(30) {
            listOf(TypedCell(CellType.NUMBER, "21"), TypedCell.text(""))
        }
        val started = System.currentTimeMillis()
        table.indices.forEach { row ->
            assertEquals("42", SheetCompute.display(columns, table, row, 1))
        }
        assertTrue(
            "formula display took too long",
            System.currentTimeMillis() - started < 5_000
        )
    }

    @Test
    fun `formula columns referencing each other read REF`() {
        val columns = listOf(
            SheetColumn(
                "A", ColumnKind.TEXT, id = "a",
                type = CellType.FORMULA, formulaExpr = "{b} + 1"
            ),
            SheetColumn(
                "B", ColumnKind.TEXT, id = "b",
                type = CellType.FORMULA, formulaExpr = "{a} + 1"
            )
        )
        val table = rows(10, "", "")
        assertEquals("#REF", SheetCompute.display(columns, table, 0, 0))
        assertEquals("#REF", SheetCompute.display(columns, table, 0, 1))
    }

    @Test
    fun `formula column referencing itself by legacy position reads REF`() {
        val columns = listOf(
            SheetColumn("Score", ColumnKind.NUMBER, id = "score"),
            SheetColumn(
                "Double", ColumnKind.TEXT, id = "dbl",
                type = CellType.FORMULA, formulaExpr = "{2} * 2"
            )
        )
        assertEquals("#REF", SheetCompute.display(columns, rows(10, "21", ""), 0, 1))
    }

    @Test
    fun `formula aggregate over another formula column still works`() {
        val columns = listOf(
            SheetColumn("Score", ColumnKind.NUMBER, id = "score"),
            SheetColumn(
                "Double", ColumnKind.TEXT, id = "dbl",
                type = CellType.FORMULA, formulaExpr = "{score} * 2"
            ),
            SheetColumn(
                "Total", ColumnKind.TEXT, id = "total",
                type = CellType.FORMULA, formulaExpr = "SUM({dbl})"
            )
        )
        val table = List(3) {
            listOf(TypedCell(CellType.NUMBER, "10"), TypedCell.text(""), TypedCell.text(""))
        }
        assertEquals("60", SheetCompute.display(columns, table, 0, 2))
    }

    // ---- formula parser depth ----

    @Test
    fun `deeply nested formula is a visible error not a stack overflow`() {
        val nested = "(".repeat(5_000) + "1" + ")".repeat(5_000)
        assertEquals(
            Formula.Result.Error("#VALUE"),
            Formula.evaluate(nested, Formula.Context())
        )
        assertTrue(
            Formula.checkColumns(nested, emptyList()) is Formula.Check.Problem
        )
        val unary = "-".repeat(5_000) + "1"
        assertEquals(
            Formula.Result.Error("#VALUE"),
            Formula.evaluate(unary, Formula.Context())
        )
        // Ordinary nesting still evaluates.
        assertEquals(
            Formula.Result.Value(3.0),
            Formula.evaluate("((1 + 2))", Formula.Context())
        )
    }

    @Test
    fun `formula overflow reads VALUE not Infinity`() {
        val huge = "9".repeat(400)
        assertEquals(
            Formula.Result.Error("#VALUE"),
            Formula.evaluate(huge, Formula.Context())
        )
        assertEquals(
            "#VALUE",
            Formula.display(Formula.Result.Value(Double.POSITIVE_INFINITY))
        )
    }

    // ---- non-finite legacy values ----

    @Test
    fun `nan word rule does not wipe the columns on encode`() {
        val columns = listOf(
            SheetColumn(
                "Score", ColumnKind.NUMBER, id = "score",
                wordRule = WordRule(Double.NaN, "Great")
            ),
            SheetColumn("Note", ColumnKind.TEXT, id = "note")
        )
        val decoded = SheetCodec.decodeColumns(SheetCodec.encodeColumns(columns))
        assertEquals(2, decoded.size)
        assertEquals("Score", decoded[0].name)
        assertEquals(null, decoded[0].wordRule)
    }

    @Test
    fun `non finite bands are dropped not written as invalid json`() {
        val bands = listOf(
            ColorBand(Double.POSITIVE_INFINITY, BandColor.GREEN),
            ColorBand(50.0, BandColor.AMBER)
        )
        val decoded = SheetCodec.decodeBands(SheetCodec.encodeBands(bands))
        assertEquals(listOf(50.0), decoded.map { it.minPercent })
        // Legacy storage with an overflowing exponent decodes the same way.
        val legacy = """[{"min":1e999,"color":"GREEN"},{"min":50,"color":"AMBER"}]"""
        assertEquals(
            listOf(50.0),
            SheetCodec.decodeBands(legacy).map { it.minPercent }
        )
    }

    @Test
    fun `non finite numbers format as a dash`() {
        assertEquals("—", SheetMath.formatPercent(Double.POSITIVE_INFINITY))
        assertEquals("—", SheetMath.formatPercent(Double.NaN))
        assertEquals("—", SheetMath.formatNumber(Double.NEGATIVE_INFINITY))
        assertEquals(null, SheetMath.percent(1e308, 1e-308))
        assertEquals("", SheetTypes.canonicalNumber(Double.NaN))
    }

    @Test
    fun `band and word presets skip non finite thresholds`() {
        val rules = ConditionalRules.fromBands(
            listOf(ColorBand(Double.NaN, BandColor.RED)),
            percentColumnId = "pct"
        ) + ConditionalRules.fromWordRules(
            listOf(
                SheetColumn(
                    "Score", ColumnKind.NUMBER, id = "score",
                    wordRule = WordRule(Double.POSITIVE_INFINITY, "Great")
                )
            )
        )
        assertTrue(rules.isEmpty())
    }

    // ---- legacy sheet first-open core path ----

    @Test
    fun `legacy exames sheet computes percent and rules without crashing`() {
        val legacyColumns = """
            [{"name":"Subject","kind":"TEXT","rule":"ANY","choices":[],"formula":[],"op":"PLUS","wordMin":null,"word":""},
             {"name":"Score","kind":"NUMBER","rule":"NUMBER","choices":[],"formula":[],"op":"PLUS","wordMin":null,"word":""},
             {"name":"Max","kind":"NUMBER","rule":"NUMBER","choices":[],"formula":[],"op":"PLUS","wordMin":null,"word":""}]
        """.trimIndent()
        var columns = SheetCodec.ensureIds(SheetCodec.decodeColumns(legacyColumns))
        // load() appends the percent column a pre-grid EXAMES sheet lacks.
        columns = SheetCodec.ensureIds(
            columns + SheetColumn("Percent", ColumnKind.PERCENT)
        )
        assertTrue(columns.all { it.id.isNotBlank() })
        assertEquals(columns.size, columns.map { it.id }.distinct().size)

        val rules = ConditionalRules.fromBands(
            SheetCodec.decodeBands(""),
            columns.first { it.kind == ColumnKind.PERCENT }.id
        ) + ConditionalRules.fromWordRules(columns)

        // Legacy rows are bare string arrays, shorter than the columns.
        val table = List(10) { SheetCodec.decodeCells("""["Math","80","100"]""") }
        table.indices.forEach { row ->
            assertEquals("80%", SheetCompute.display(columns, table, row, 3))
            ConditionalRules.evaluate(rules, columns, row, table[row])
        }
        columns.indices.forEach { column ->
            SheetCompute.footer(columns, table, column)
        }
        // Blank/duplicate legacy column ids are repaired, positions kept.
        val blankIds = SheetCodec.ensureIds(
            listOf(
                SheetColumn("A", id = ""),
                SheetColumn("B", id = "same"),
                SheetColumn("C", id = "same")
            )
        )
        assertEquals(3, blankIds.map { it.id }.distinct().size)
        assertEquals(listOf("A", "B", "C"), blankIds.map { it.name })
    }

    @Test
    fun `empty and malformed sheet data degrades to empty`() {
        assertTrue(SheetCodec.decodeColumns("").isEmpty())
        assertTrue(SheetCodec.decodeColumns("not json").isEmpty())
        assertTrue(SheetCodec.decodeCells("").isEmpty())
        assertTrue(SheetCodec.decodeCells("[{\"t\":").isEmpty())
        assertTrue(ConditionalRules.decode("").isEmpty())
        assertTrue(SpecialRows.decode("").isEmpty())
        assertTrue(SheetViews.decodeConfig("").visibleColumnIds.isEmpty())
        // A column-less sheet still answers display/footer/view questions.
        assertEquals("", SheetCompute.display(emptyList(), emptyList(), 0, 0))
        assertEquals(
            Formula.Result.Error("#REF"),
            SheetCompute.footer(emptyList(), emptyList(), 0)
        )
        assertEquals(
            1,
            SheetViews.group(
                listOf(SheetRowData(id = 1L, position = 0, cells = emptyList())),
                emptyList(),
                SheetViewConfig()
            ).size
        )
    }
}
