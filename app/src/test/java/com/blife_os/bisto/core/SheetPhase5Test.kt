package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 5: codec v2, typed cells, formula scheme, compute, exchange warnings. */
class SheetPhase5Test {

    private fun column(
        name: String,
        type: CellType,
        id: String = name.lowercase(),
        choices: List<String> = emptyList(),
        formulaExpr: String = ""
    ) = SheetColumn(
        name = name, id = id, type = type, choices = choices, formulaExpr = formulaExpr
    )

    private fun ok(column: SheetColumn, raw: String, label: String = ""): TypedCell =
        (SheetTypes.parse(column, raw, label) as SheetTypes.Parsed.Ok).cell

    private fun refused(column: SheetColumn, raw: String): Boolean =
        SheetTypes.parse(column, raw) is SheetTypes.Parsed.Refused

    // ---- codec v2 ----

    @Test
    fun `legacy columns and cells decode and gain stable ids once`() {
        val legacy = """[{"name":"Subject","kind":"TEXT"},{"name":"Mark","kind":"NUMBER"}]"""
        val columns = SheetCodec.decodeColumns(legacy)
        assertEquals(2, columns.size)
        assertEquals(CellType.TEXT, columns[0].effectiveType)
        assertEquals(CellType.NUMBER, columns[1].effectiveType)
        val withIds = SheetCodec.ensureIds(columns)
        assertTrue(withIds.all { it.id.isNotBlank() })
        assertEquals(withIds, SheetCodec.ensureIds(withIds))
        val roundTrip = SheetCodec.decodeColumns(SheetCodec.encodeColumns(withIds))
        assertEquals(withIds, roundTrip)
        assertTrue(SheetCodec.encodeColumns(withIds).contains("\"v\":2"))
        // Plain strings stay valid text cells.
        val cells = SheetCodec.decodeCells("""["Math","9"]""")
        assertEquals(listOf("Math", "9"), cells.map { it.value })
        assertTrue(cells.all { it.type == CellType.TEXT })
    }

    @Test
    fun `duplicate column ids are repaired, existing ids kept`() {
        val columns = listOf(
            column("A", CellType.TEXT, id = "same"),
            column("B", CellType.TEXT, id = "same"),
            column("C", CellType.TEXT, id = "keep")
        )
        val fixed = SheetCodec.ensureIds(columns)
        assertEquals(3, fixed.map { it.id }.toSet().size)
        assertEquals("keep", fixed[2].id)
    }

    @Test
    fun `unknown column and cell types round-trip verbatim without shifting`() {
        val columns = SheetCodec.decodeColumns(
            """{"v":2,"columns":[{"name":"A","id":"a","type":"hologram"},{"name":"B","id":"b","type":"number"}]}"""
        )
        assertEquals(2, columns.size)
        assertEquals("hologram", columns[0].unknownType)
        assertEquals(columns, SheetCodec.decodeColumns(SheetCodec.encodeColumns(columns)))

        val cells = SheetCodec.decodeCells(
            """{"v":2,"cells":["x",{"t":"hologram","v":"spin","extra":3},"y"]}"""
        )
        assertEquals(3, cells.size)
        assertTrue(cells[1].unknown)
        assertEquals("spin", cells[1].value)
        val again = SheetCodec.decodeCells(SheetCodec.encodeCells(cells))
        assertEquals(cells, again)
        assertTrue(SheetCodec.encodeCells(cells).contains("extra"))
        // A malformed slot stays a slot.
        val malformed = SheetCodec.decodeCells("""["a",7,"c"]""")
        assertEquals(3, malformed.size)
        assertEquals("c", malformed[2].value)
    }

    @Test
    fun `typed envelope round-trips and text stays a plain string`() {
        val cells = listOf(
            TypedCell.text("hello"),
            TypedCell(CellType.NUMBER, "42"),
            TypedCell(CellType.PERSON, "7", label = "Mona")
        )
        val encoded = SheetCodec.encodeCells(cells)
        assertTrue(encoded.contains("\"hello\""))
        assertEquals(cells, SheetCodec.decodeCells(encoded))
        assertEquals(
            listOf("hello", "42", "Mona"),
            SheetCodec.decodeStrings(encoded)
        )
    }

    // ---- types ----

    @Test
    fun `every type parses validates and displays`() {
        assertEquals("12.5", ok(column("N", CellType.NUMBER), "12,5").value)
        assertTrue(refused(column("N", CellType.NUMBER), "12abc"))
        assertEquals("1000", ok(column("N", CellType.NUMBER), "1,000").value)
        assertEquals("true", ok(column("B", CellType.BOOLEAN), "yes").value)
        assertEquals("Yes", SheetTypes.display(ok(column("B", CellType.BOOLEAN), "yes")))
        assertEquals("☑", SheetTypes.display(ok(column("C", CellType.CHECKBOX), "true")))
        assertEquals("2026-12-27", ok(column("D", CellType.DATE), "2026-12-27").value)
        assertTrue(refused(column("D", CellType.DATE), "2026-02-30"))
        assertEquals("09:05", ok(column("T", CellType.TIME), "9:05").value)
        assertTrue(refused(column("T", CellType.TIME), "25:00"))
        assertEquals(
            "2026-12-27 09:05",
            SheetTypes.display(ok(column("DT", CellType.DATETIME), "2026-12-27 09:05"))
        )
        assertEquals("80", ok(column("P", CellType.PROGRESS), "80%").value)
        assertTrue(refused(column("P", CellType.PROGRESS), "120"))
        assertEquals("★★★★☆", SheetTypes.display(ok(column("R", CellType.RATING), "4")))
        assertTrue(refused(column("R", CellType.RATING), "6"))
        assertEquals(
            "https://example.com",
            ok(column("U", CellType.URL), "example.com").value
        )
        assertTrue(refused(column("U", CellType.URL), "not a url"))
        assertTrue(refused(column("E", CellType.EMAIL), "nope"))
        assertEquals("a@b.com", ok(column("E", CellType.EMAIL), "a@b.com").value)
        assertTrue(refused(column("Ph", CellType.PHONE), "12"))
        assertEquals(
            "images/a.jpg",
            ok(column("I", CellType.IMAGE), "images/a.jpg").value
        )
        val person = ok(column("Who", CellType.PERSON), "7", label = "Mona")
        assertEquals("Mona", SheetTypes.display(person))
        val relation = ok(column("Rel", CellType.RELATION), "note:3", label = "Plan")
        assertEquals("Plan", SheetTypes.display(relation))
        // Read-only types refuse typed input; empty is always valid.
        assertTrue(refused(column("F", CellType.FORMULA), "1"))
        assertTrue(refused(column("Cr", CellType.CREATED_TIME), "now"))
        assertTrue(SheetTypes.parse(column("N", CellType.NUMBER), "") is SheetTypes.Parsed.Ok)
    }

    @Test
    fun `select status and multi-select are enforced`() {
        val select = column("S", CellType.SELECT, choices = listOf("Red", "Blue"))
        assertEquals("Red", ok(select, "red").value)
        assertTrue(refused(select, "Green"))
        val status = column("St", CellType.STATUS)
        assertEquals("In progress", ok(status, "in progress").value)
        assertTrue(refused(status, "Whatever"))
        val multi = column("M", CellType.MULTI_SELECT, choices = listOf("A", "B", "C"))
        assertEquals("A,C", ok(multi, "A, C").value)
        assertTrue(refused(multi, "A,Z"))
    }

    @Test
    fun `arabic digits and paste filtering`() {
        assertEquals(1234.0, SheetMath.parseNumber("١٢٣٤")!!, 0.0)
        assertEquals(12.5, SheetMath.parseNumber("١٢٫٥")!!, 0.0)
        assertEquals(null, SheetMath.parseNumber("12abc34"))
        assertEquals(1000.0, SheetMath.parseNumber("1,000")!!, 0.0)
        assertEquals("12", ColumnRules.accept(ColumnRule.NUMBER, "1a2", emptyList()))
        assertEquals("abc", ColumnRules.accept(ColumnRule.TEXT, "a1b2c", emptyList()))
    }

    @Test
    fun `sort keys and filters per type`() {
        val number = column("N", CellType.NUMBER)
        val cells = listOf("10", "2", "").map { ok(number, it) }
        val sorted = cells.sortedWith(
            compareBy<TypedCell> { it.empty }.thenBy { SheetTypes.sortKey(it) as Double }
        )
        assertEquals(listOf("2", "10", ""), sorted.map { it.value })
        assertTrue(SheetTypes.matchesFilter(ok(number, "42"), "4"))
        assertFalse(SheetTypes.matchesFilter(ok(number, "42"), "7"))
        val date = column("D", CellType.DATE)
        assertTrue(
            SheetTypes.sortKey(ok(date, "2026-01-01")).toString() <
                SheetTypes.sortKey(ok(date, "2026-02-01")).toString()
        )
    }

    // ---- formulas ----

    private val maths = column("Maths", CellType.NUMBER, id = "maths")
    private val science = column("Science", CellType.NUMBER, id = "science")
    private val formulaColumns = listOf(maths, science)
    private val formulaRows = listOf(
        listOf(TypedCell(CellType.NUMBER, "80"), TypedCell(CellType.NUMBER, "60")),
        listOf(TypedCell(CellType.NUMBER, "40"), TypedCell(CellType.NUMBER, "100"))
    )

    private fun eval(expr: String, row: Int? = null): String {
        val table = formulaRows.map { cells -> cells.map { it.value } }
        var context = Formula.Context.fromTable(table, formulaColumns)
        if (row != null) {
            context = context.copy(
                rowValues = formulaColumns.mapIndexed { index, column ->
                    column.id to formulaRows[row][index].value.toDoubleOrNull()
                }.toMap()
            )
        }
        return when (val result = Formula.evaluate(expr, context)) {
            is Formula.Result.Value -> SheetMath.formatNumber(result.value)
            is Formula.Result.Error -> result.code
        }
    }

    @Test
    fun `one scheme by name stored by id survives rename`() {
        val stored = Formula.toStored("{Maths} + {Science}", formulaColumns)
        assertEquals("{maths} + {science}", stored)
        val renamed = listOf(maths.copy(name = "Math"), science)
        assertEquals("{Math} + {Science}", Formula.toDisplay(stored, renamed))
        assertEquals("140", eval(stored, row = 0))
        assertEquals("140", eval("{Maths} + {Science}", row = 0))
    }

    @Test
    fun `aggregations are real and per-row differs from column`() {
        assertEquals("120", eval("SUM({Maths})"))
        assertEquals("60", eval("AVG({Maths})"))
        assertEquals("60", eval("AVERAGE({Maths})"))
        assertEquals("2", eval("COUNT({Maths})"))
        assertEquals("40", eval("MIN({Maths})"))
        assertEquals("80", eval("MAX({Maths})"))
        assertEquals("120", eval("{Maths}")) // no row: column total
        assertEquals("80", eval("{Maths}", row = 0))
        assertEquals("1", eval("IF(AVG({Maths}) >= 50, 1, 0)"))
        assertEquals("3.14", eval("ROUND(3.14159, 2)"))
        assertEquals("25", eval("PERCENT(1, 4)"))
    }

    @Test
    fun `formula errors are visible and checker agrees with evaluator`() {
        assertEquals("#REF", eval("{History} + 1"))
        assertEquals("#DIV0", eval("1 / 0"))
        assertEquals("#VALUE", eval("System.exit(0)"))
        assertTrue(Formula.checkColumns("{Maths} + 1", formulaColumns) is Formula.Check.Ok)
        assertTrue(Formula.checkColumns("{History}", formulaColumns) is Formula.Check.Problem)
        assertTrue(Formula.checkColumns("TOTAL({Maths})", formulaColumns) is Formula.Check.Problem)
    }

    @Test
    fun `every help example evaluates with a fixture table`() {
        FormulaHelp.entries.forEach { entry ->
            assertTrue(
                entry.example,
                Formula.checkColumns(entry.example, formulaColumns) is Formula.Check.Ok
            )
            assertFalse(entry.example, eval(entry.example, row = 0).startsWith("#"))
        }
    }

    @Test
    fun `legacy positional refs still evaluate`() {
        assertEquals("120", eval("SUM({1})"))
        assertEquals("80", eval("{1}", row = 0))
    }

    @Test
    fun `special row templates use column names and evaluate`() {
        assertEquals("SUM({Maths})", SpecialRows.template(SpecialKind.SUM, "Maths"))
        val row = SpecialRow(
            kind = SpecialKind.SUM, columns = listOf(0),
            expression = "SUM({maths})", columnIds = listOf("maths")
        )
        val table = formulaRows.map { cells -> cells.map { it.value } }
        assertEquals("120", SpecialRows.value(row, table, formulaColumns))
        val decoded = SpecialRows.decode(SpecialRows.encode(listOf(row)))
        assertEquals(listOf(row), decoded)
    }

    // ---- compute ----

    @Test
    fun `compute percent formula timestamps and cycle guard`() {
        val columns = listOf(
            column("Mark", CellType.NUMBER, id = "mark"),
            column("Max", CellType.NUMBER, id = "max"),
            SheetColumn(name = "%", kind = ColumnKind.PERCENT, id = "pct"),
            column("Double", CellType.FORMULA, id = "dbl", formulaExpr = "{mark} * 2"),
            column("Created", CellType.CREATED_TIME, id = "cr"),
            column("Loop", CellType.FORMULA, id = "loop", formulaExpr = "{loop} + 1")
        )
        val rows = listOf(
            listOf(
                TypedCell(CellType.NUMBER, "9"),
                TypedCell(CellType.NUMBER, "10"),
                TypedCell.text(""),
                TypedCell.text(""),
                TypedCell.text(""),
                TypedCell.text("")
            )
        )
        assertEquals("90%", SheetCompute.display(columns, rows, 0, 2))
        assertEquals("18", SheetCompute.display(columns, rows, 0, 3))
        assertEquals("#REF", SheetCompute.display(columns, rows, 0, 5))
        val created = SheetCompute.display(columns, rows, 0, 4, createdAt = 1_700_000_000_000L)
        assertTrue(created.isNotBlank())
        val sumColumns = columns.mapIndexed { index, column ->
            if (index == 0) column.copy(kind = ColumnKind.SUM) else column
        }
        assertEquals(
            9.0,
            (SheetCompute.footer(sumColumns, rows, 0) as Formula.Result.Value).value,
            0.0
        )
    }

    // ---- exchange ----

    @Test
    fun `bcsv carries typed cells rules and views, csv warns instead of dropping silently`() {
        val columns = listOf(
            column("Task", CellType.TEXT, id = "task"),
            column("State", CellType.STATUS, id = "state"),
            column("Photo", CellType.IMAGE, id = "photo")
        )
        val payload = SheetPayload(
            title = "T", type = SheetType.SIMPLE, columns = columns,
            bands = emptyList(), restrictScores = false,
            rows = listOf(listOf("Write", "Done", "images/a.jpg")),
            typedRows = listOf(
                listOf(
                    TypedCell.text("=danger"),
                    TypedCell(CellType.STATUS, "Done"),
                    TypedCell(CellType.IMAGE, "images/a.jpg")
                )
            ),
            rules = listOf(
                ConditionalRule(
                    id = "r1", scope = RuleScope.ROW, columnId = "state",
                    operator = RuleOperator.EQ, value = "Done", fillColor = "#4CB782"
                )
            ),
            views = listOf(
                SheetViewDef(
                    id = "1", name = "Board", kind = ViewKind.BOARD,
                    config = SheetViewConfig(groupByColumnId = "state")
                )
            )
        )
        val back = (SheetExchange.fromBcsv(SheetExchange.toBcsv(payload))
            as SheetExchange.Result.Ok).payload
        assertEquals(payload.typedRows, back.typedRows)
        assertEquals(payload.rules, back.rules)
        assertEquals(1, back.views.size)
        assertEquals(ViewKind.BOARD, back.views.single().kind)
        assertEquals("state", back.views.single().config.groupByColumnId)

        val csv = SheetExchange.toCsv(payload)
        assertTrue(csv.contains("'=danger")) // formula injection escaped
        val csvWarnings = SheetExchange.exportWarnings(payload, SheetExchange.Kind.CSV)
        assertTrue(csvWarnings.isNotEmpty())
        val bcsvWarnings = SheetExchange.exportWarnings(payload, SheetExchange.Kind.BCSV)
        assertTrue(bcsvWarnings.any { it.contains("image", ignoreCase = true) })
    }

    @Test
    fun `backup round-trip carries sheet views rules and typed cells`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 32,
            preferences = emptyMap(),
            assets = emptyList(),
            tables = mapOf(
                "sheets" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1),
                        "rulesJson" to BackupCell.text(
                            ConditionalRules.encode(
                                listOf(ConditionalRule(id = "r", columnId = "state"))
                            )
                        )
                    )
                ),
                "sheet_rows" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1),
                        "cellsJson" to BackupCell.text(
                            SheetCodec.encodeCells(
                                listOf(TypedCell(CellType.STATUS, "Done"))
                            )
                        ),
                        "createdAt" to BackupCell.number(10),
                        "updatedAt" to BackupCell.number(20)
                    )
                ),
                "sheet_views" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1),
                        "sheetId" to BackupCell.number(1),
                        "name" to BackupCell.text("Board"),
                        "kind" to BackupCell.text("board"),
                        "configJson" to BackupCell.text(
                            SheetViews.encodeConfig(
                                SheetViewConfig(groupByColumnId = "state")
                            )
                        ),
                        "position" to BackupCell.number(0)
                    )
                )
            )
        )
        val back = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables.keys, back.tables.keys)
        assertEquals(
            data.tables["sheet_views"], back.tables["sheet_views"]
        )
        assertEquals(data.tables["sheets"], back.tables["sheets"])
        assertEquals(data.tables["sheet_rows"], back.tables["sheet_rows"])
    }
}
