package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 4: global/local model architecture. Isolation is structural — a sheet holds a
 * copy of the configuration, so editing the model cannot reach it — and the only way
 * back is the explicit update, whose preview is [SheetModelOps.diff].
 */
class SheetModelOpsTest {

    private val theme = SheetTheme(name = "Night", ground = "#101014", ink = "#FFFFFF")
    private val bands = listOf(ColorBand(85.0, BandColor.GREEN, "#00AA55"))
    private val specials = listOf(
        SpecialRow(SpecialKind.SUM, label = "Total", columns = listOf(1), expression = "SUM({2})")
    )
    private val model = SheetModel(
        key = "saved-7",
        name = "Marks",
        type = SheetType.EXAMES,
        columns = listOf(
            SheetColumn("Subject"),
            SheetColumn("Mark", ColumnKind.NUMBER),
            SheetColumn("Max", ColumnKind.NUMBER),
            SheetColumn("%", ColumnKind.PERCENT)
        ),
        bands = bands,
        restrictScores = true,
        id = 7L,
        description = "term marks",
        specialRows = specials,
        theme = theme
    )

    @Test
    fun `creating from a model copies the whole configuration`() {
        val config = SheetConfig.of(model)
        assertEquals(model.type, config.type)
        assertEquals(model.columns, config.columns)
        assertEquals(bands, config.bands)
        assertTrue(config.restrictScores)
        assertEquals(specials, config.specialRows)
        assertEquals(theme, config.theme)
        assertEquals("term marks", config.description)
    }

    @Test
    fun `editing the global model afterwards cannot reach an existing sheet`() {
        val sheetConfig = SheetConfig.of(model)
        val editedModel = model.copy(
            columns = model.columns + SheetColumn("Extra"),
            restrictScores = false,
            theme = SheetTheme(),
            specialRows = emptyList()
        )
        // The sheet's copy is untouched; only an explicit update would apply the edit,
        // and its preview names exactly what would change.
        assertEquals(4, sheetConfig.columns.size)
        assertTrue(sheetConfig.restrictScores)
        assertEquals(
            listOf(
                SheetConfigChange.COLUMNS,
                SheetConfigChange.RESTRICT,
                SheetConfigChange.SPECIAL_ROWS,
                SheetConfigChange.THEME
            ),
            SheetModelOps.diff(sheetConfig, editedModel)
        )
    }

    @Test
    fun `local edits never leak into the model and diff is empty when matching`() {
        val local = SheetConfig.of(model).copy(restrictScores = false)
        assertTrue(model.restrictScores)
        assertEquals(listOf(SheetConfigChange.RESTRICT), SheetModelOps.diff(local, model))
        assertTrue(SheetModelOps.diff(SheetConfig.of(model), model).isEmpty())
    }

    @Test
    fun `update applies the model shape but keeps the sheet note`() {
        val local = SheetConfig.of(model).copy(description = "my own note", restrictScores = false)
        val applied = SheetModelOps.applied(local, model)
        assertTrue(applied.restrictScores)
        assertEquals("my own note", applied.description)
    }

    @Test
    fun `validation is unified and built-in names are taken`() {
        val builtIn = model.copy(key = "exames", name = "Exames", builtIn = true, id = 0L)
        assertEquals(
            SheetModels.Refusal.DUPLICATE,
            SheetModels.validate(model.copy(name = "exames", id = 0L), listOf(builtIn))
        )
        assertEquals(
            SheetModels.Refusal.NO_COLUMNS,
            SheetModels.validate(model.copy(columns = emptyList()), emptyList())
        )
        assertEquals(
            SheetModels.Refusal.TOO_MANY_COLUMNS,
            SheetModels.validate(
                model.copy(columns = List(SheetModels.MAX_COLUMNS + 1) { SheetColumn("C$it") }),
                emptyList()
            )
        )
        assertEquals(
            SheetModels.Refusal.TOO_LONG,
            SheetModels.validate(model.copy(name = "x".repeat(41)), emptyList())
        )
        assertNull(SheetModels.validate(model, listOf(builtIn)))
        // Editing itself under its own name is not a duplicate.
        assertNull(SheetModels.validate(model, listOf(model)))
    }

    @Test
    fun `same shape compares the full configuration`() {
        assertTrue(SheetModels.sameShape(model, model.copy(name = "Other", id = 9L)))
        assertFalse(SheetModels.sameShape(model, model.copy(theme = SheetTheme())))
        assertFalse(SheetModels.sameShape(model, model.copy(specialRows = emptyList())))
        assertFalse(
            SheetModels.sameShape(
                model,
                model.copy(bands = listOf(ColorBand(85.0, BandColor.GREEN, "#FF0000")))
            )
        )
        assertFalse(
            SheetModels.sameShape(
                model,
                model.copy(
                    columns = model.columns.mapIndexed { index, column ->
                        if (index == 1) column.copy(rule = ColumnRule.CHOICES, choices = listOf("a"))
                        else column
                    }
                )
            )
        )
    }

    @Test
    fun `duplicate names are fresh and within the limit`() {
        val existing = listOf(model, model.copy(name = "Marks copy", id = 8L))
        assertEquals("Marks copy 2", SheetModels.duplicateName("Marks", existing))
        assertTrue(SheetModels.duplicateName("x".repeat(40), emptyList()).length <= 40)
    }

    @Test
    fun `deleting a column remaps cells formula and special refs`() {
        val columns = listOf(
            SheetColumn("A"),
            SheetColumn("B", ColumnKind.NUMBER),
            SheetColumn("C", ColumnKind.NUMBER),
            SheetColumn("F", ColumnKind.FORMULA, formula = listOf(1, 2))
        )
        val rows = listOf(listOf("a", "1", "2", ""), listOf("b", "3", "4", ""))
        val specials = listOf(SpecialRow(SpecialKind.SUM, columns = listOf(1, 2)))
        val (nextColumns, nextRows, nextSpecials) =
            SheetModelOps.deleteColumn(columns, rows, specials, 1)!!
        assertEquals(listOf("A", "C", "F"), nextColumns.map { it.name })
        assertEquals(listOf(1), nextColumns[2].formula)
        assertEquals(listOf(listOf("a", "2", ""), listOf("b", "4", "")), nextRows)
        assertEquals(listOf(1), nextSpecials[0].columns)
        assertNull(SheetModelOps.deleteColumn(listOf(SheetColumn("A")), rows, specials, 0))
    }

    @Test
    fun `moving a column remaps positional refs to follow it`() {
        val columns = listOf(
            SheetColumn("A"),
            SheetColumn("B", ColumnKind.NUMBER),
            SheetColumn("F", ColumnKind.FORMULA, formula = listOf(1))
        )
        val (moved, specials) = SheetModelOps.moveColumnRefs(
            columns, listOf(SpecialRow(SpecialKind.SUM, columns = listOf(1))), 1, 2
        )
        assertEquals(listOf("A", "F", "B"), moved.map { it.name })
        assertEquals(listOf(2), moved[1].formula)
        assertEquals(listOf(2), specials[0].columns)
    }

    @Test
    fun `undo reconciliation deletes exactly the rows the target does not hold`() {
        assertEquals(listOf(3L), SheetModelOps.rowIdsToDelete(listOf(1, 2, 3), listOf(1, 2)))
        assertEquals(emptyList<Long>(), SheetModelOps.rowIdsToDelete(listOf(1, 2), listOf(1, 2, 3)))
    }

    @Test
    fun `special row expression and label survive encoding`() {
        val rows = listOf(
            SpecialRow(
                SpecialKind.PERCENT, label = "Share", columns = listOf(1),
                formula = "SUM({2}) * 2", percentMode = PercentMode.OF_MAX,
                expression = "SUM({2}) * 2"
            )
        )
        assertEquals(rows, SpecialRows.decode(SpecialRows.encode(rows)))
    }

    @Test
    fun `special rows land render and read arabic-indic numbers`() {
        val table = listOf(listOf("a", "١٠"), listOf("b", "٥"))
        val sum = SpecialRow(SpecialKind.SUM, columns = listOf(1), expression = "SUM({2})")
        assertEquals("15", SpecialRows.value(sum, table))
        val plain = SpecialRow(SpecialKind.SUM, columns = listOf(1))
        assertEquals("15", SpecialRows.value(plain, table))
    }

    @Test
    fun `decoders never shift columns or cells`() {
        val columns = SheetCodec.decodeColumns(
            """[{"name":"A","kind":"TEXT"},{"kind":"NUMBER"},{"name":"C","kind":"FUTURE","rule":"LATER"}]"""
        )
        assertEquals(3, columns.size)
        assertEquals("", columns[1].name)
        assertEquals("FUTURE", columns[2].unknownKind)
        assertEquals("LATER", columns[2].unknownRule)
        // And the unknown names are written back verbatim, not downgraded.
        val again = SheetCodec.decodeColumns(SheetCodec.encodeColumns(columns))
        assertEquals(columns, again)
        assertEquals(listOf("a", "", "c"), SheetCodec.decodeStrings("""["a",7,"c"]"""))
    }

    @Test
    fun `empty bands are representable and custom hex round-trips`() {
        assertEquals(emptyList<ColorBand>(), SheetCodec.decodeBands("[]"))
        assertEquals(SheetMath.defaultBands(), SheetCodec.decodeBands(""))
        assertEquals(bands, SheetCodec.decodeBands(SheetCodec.encodeBands(bands)))
    }

    @Test
    fun `bcsv round-trips every model field including band hex`() {
        val payload = SheetPayload(
            title = model.name, type = model.type, columns = model.columns, bands = bands,
            restrictScores = true, rows = listOf(listOf("Math", "9", "10", "")),
            note = "term marks", kind = SheetExchange.KIND_MODEL,
            description = "term marks", specialRows = specials, theme = theme
        )
        val back = (SheetExchange.fromBcsv(SheetExchange.toBcsv(payload))
            as SheetExchange.Result.Ok).payload
        // V3 ensures column UUIDs, fills special-row column ids, and stamps the
        // export; every model field itself is identical.
        assertTrue(back.columns.all { it.id.isNotBlank() })
        assertEquals(
            payload.copy(
                typedRows = back.typedRows,
                columns = back.columns,
                specialRows = back.specialRows,
                rowIds = back.rowIds,
                rowCreatedAt = back.rowCreatedAt,
                rowUpdatedAt = back.rowUpdatedAt,
                exportedAt = back.exportedAt,
                sourceVersion = 3
            ),
            back
        )
        assertEquals("Math", back.typedRows.single().first().value)
    }

    @Test
    fun `bcsv refuses unknown type and out-of-range refs instead of guessing`() {
        val good = SheetExchange.toBcsv(
            SheetPayload(
                title = "T", type = SheetType.SIMPLE,
                columns = listOf(SheetColumn("A")), bands = emptyList(),
                restrictScores = false, rows = emptyList()
            )
        )
        val unknownType = good.replace("\"SIMPLE\"", "\"FUTURE\"")
        assertTrue(SheetExchange.fromBcsv(unknownType) is SheetExchange.Result.Refused)
        val badRef = good.replace(
            "\"specialRows\":{\"v\":2,\"rows\":[]}",
            "\"specialRows\":[{\"kind\":\"SUM\",\"label\":\"\",\"columns\":[9],\"formula\":\"\",\"percent\":\"OF_TOTAL\"}]"
        )
        assertTrue(SheetExchange.fromBcsv(badRef) is SheetExchange.Result.Refused)
    }

    @Test
    fun `backup v2 carries the new sheet and model columns`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 31,
            tables = mapOf(
                "sheets" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1),
                        "specialRowsJson" to BackupCell.text(SpecialRows.encode(specials)),
                        "sourceModelId" to BackupCell.number(7)
                    )
                ),
                "sheet_models" to listOf(
                    mapOf(
                        "id" to BackupCell.number(7),
                        "updatedAt" to BackupCell.number(123456789)
                    )
                )
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
        assertEquals(31, decoded.schemaVersion)
    }
}
