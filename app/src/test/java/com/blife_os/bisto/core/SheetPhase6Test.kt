package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

/**
 * Phase 6: BCSV v3 is the native format — a representative sheet (typed cells,
 * unknown type, rules, views, special rows, embedded image, person reference,
 * appearance, group, timestamps) round-trips without losing supported features;
 * v1/v2 still read; malformed/future/oversize/traversal files are refused before
 * anything is written; unknown future fields are preserved and reported; merge
 * is safe or refused; CSV sniffs delimiters, escapes formula injection, quotes,
 * and infers types honestly including Arabic-Indic digits.
 */
class SheetPhase6Test {

    private val imageBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)

    private fun representative() = SheetPayload(
        title = "Physics",
        type = SheetType.EXAMES,
        columns = listOf(
            SheetColumn("Subject", id = "col-subject", type = CellType.TEXT),
            SheetColumn("Score", ColumnKind.NUMBER, id = "col-score", type = CellType.NUMBER),
            SheetColumn("Max", ColumnKind.NUMBER, id = "col-max", type = CellType.NUMBER),
            SheetColumn(
                "Double", id = "col-double", type = CellType.FORMULA,
                formulaExpr = "{col-score} * 2"
            ),
            SheetColumn("Who", id = "col-who", type = CellType.PERSON),
            SheetColumn("Pic", id = "col-pic", type = CellType.IMAGE),
            SheetColumn("State", id = "col-state", type = CellType.STATUS,
                choices = listOf("Done", "Delayed"))
        ),
        bands = listOf(ColorBand(85.0, BandColor.GREEN, "#00AA55")),
        restrictScores = true,
        rows = listOf(listOf("Mechanics", "18", "20", "", "Ali", "images/a.jpg", "Done")),
        typedRows = listOf(
            listOf(
                TypedCell.text("Mechanics"),
                TypedCell(CellType.NUMBER, "18"),
                TypedCell(CellType.NUMBER, "20"),
                TypedCell(CellType.FORMULA, ""),
                TypedCell(CellType.PERSON, "7", "Ali"),
                TypedCell(CellType.IMAGE, "images/a.jpg"),
                TypedCell(
                    type = CellType.TEXT, value = "Done", label = "Done",
                    unknownType = "future-type",
                    rawJson = """{"t":"future-type","v":"Done","label":"Done","extra":3}"""
                )
            )
        ),
        note = "term one",
        description = "term one",
        specialRows = listOf(
            SpecialRow(
                SpecialKind.SUM, label = "Total", columns = listOf(1),
                columnIds = listOf("col-score"), expression = "SUM({col-score})"
            )
        ),
        theme = SheetTheme(name = "Night", ground = "#101014", ink = "#FFFFFF"),
        rules = listOf(
            ConditionalRule(
                id = "r1", scope = RuleScope.ROW, columnId = "col-state",
                operator = RuleOperator.EQ, value = "Delayed", fillColor = "#FF0000"
            )
        ),
        views = listOf(
            SheetViewDef(
                id = "v1", name = "Board", kind = ViewKind.BOARD,
                config = SheetViewConfig(
                    sort = listOf(SortKey("col-score", ascending = false)),
                    filters = listOf(ColumnFilter("col-subject", "mech")),
                    groupByColumnId = "col-state",
                    visibleColumnIds = listOf("col-subject", "col-score")
                )
            )
        ),
        stableId = "sheet-stable-1",
        tint = "#123456",
        groupPath = listOf("Study", "Term 1"),
        coverUri = "images/a.jpg",
        rowIds = listOf("row-stable-1"),
        rowCreatedAt = listOf(1000L),
        rowUpdatedAt = listOf(2000L),
        assets = listOf(
            BcsvAsset("images/a.jpg", imageBytes, mime = "image/jpeg")
        ),
        exportedAt = 3000L
    )

    private fun ok(text: String): SheetPayload {
        val result = SheetExchange.fromBcsv(text)
        assertTrue("expected Ok, was $result", result is SheetExchange.Result.Ok)
        return (result as SheetExchange.Result.Ok).payload
    }

    private fun refused(text: String): SheetExchange.Result.Refused {
        val result = SheetExchange.fromBcsv(text)
        assertTrue("expected Refused, was $result", result is SheetExchange.Result.Refused)
        return result as SheetExchange.Result.Refused
    }

    @Test
    fun `v3 representative sheet round-trips without losing supported features`() {
        val payload = representative()
        val text = SheetExchange.toBcsv(payload)
        assertTrue(text.startsWith("#BLIFE-BCSV 3"))
        val back = ok(text)
        assertEquals(3, back.sourceVersion)
        assertEquals(payload.title, back.title)
        assertEquals(payload.type, back.type)
        assertEquals(payload.columns, back.columns)
        assertEquals(payload.bands, back.bands)
        assertTrue(back.restrictScores)
        assertEquals(payload.typedRows, back.typedRows)
        assertEquals("future-type", back.typedRows[0][6].unknownType)
        assertTrue(back.typedRows[0][6].rawJson.contains("\"extra\":3"))
        assertEquals(payload.rules, back.rules)
        assertEquals(payload.views, back.views)
        assertEquals(payload.specialRows, back.specialRows)
        assertEquals(payload.theme, back.theme)
        assertEquals("sheet-stable-1", back.stableId)
        assertEquals("#123456", back.tint)
        assertEquals(listOf("Study", "Term 1"), back.groupPath)
        assertEquals("images/a.jpg", back.coverUri)
        assertEquals(listOf("row-stable-1"), back.rowIds)
        assertEquals(listOf(1000L), back.rowCreatedAt)
        assertEquals(listOf(2000L), back.rowUpdatedAt)
        assertEquals(1, back.assets.size)
        assertTrue(imageBytes.contentEquals(back.assets.single().bytes))
        assertEquals(
            SheetExchange.sha256Hex(imageBytes), back.assets.single().sha256
        )
        assertEquals(1, back.references.size)
        val reference = back.references.single()
        assertEquals("person", reference.targetKind)
        assertEquals("7", reference.targetId)
        assertEquals("Ali", reference.snapshotLabel)
        assertEquals("col-who", reference.columnId)
        // Re-exporting the read payload is stable.
        assertEquals(back.typedRows, ok(SheetExchange.toBcsv(back)).typedRows)
    }

    @Test
    fun `v1 and v2 files still read`() {
        val v1 = "#BLIFE-BCSV 1\n" + """
            {"title":"Old","kind":"sheet","type":"SIMPLE","restrict":false,
             "columns":[{"name":"A","kind":"TEXT"}],
             "bands":[{"min":50,"color":"AMBER"}],
             "rows":[["1"]]}
        """.trimIndent()
        assertEquals(1, ok(v1).sourceVersion)
        assertEquals("Old", ok(v1).title)

        val v2 = "#BLIFE-BCSV 2\n" + """
            {"schemaVersion":2,"title":"Two","kind":"sheet","type":"SIMPLE",
             "restrict":true,
             "columns":{"v":2,"columns":[{"id":"c1","name":"A","kind":"TEXT",
               "rule":"ANY","type":"text","choices":[],"formula":[],
               "formulaExpr":"","op":"PLUS","wordMin":null,"word":""}]},
             "bands":[],"specialRows":{"v":2,"rows":[]},
             "theme":{"name":"","ground":"","ink":"","header":"","computed":""},
             "rules":{"v":2,"rules":[]},"views":[],
             "rows":[[{"t":"number","v":"5","label":""}]]}
        """.trimIndent()
        val back = ok(v2)
        assertEquals(2, back.sourceVersion)
        assertEquals("c1", back.columns.single().id)
        assertEquals("5", back.typedRows.single().single().value)
        assertTrue(back.restrictScores)
    }

    @Test
    fun `future version is refused by number in magic and schema`() {
        val text = SheetExchange.toBcsv(representative())
        val magic = refused(text.replaceFirst("#BLIFE-BCSV 3", "#BLIFE-BCSV 4"))
        assertEquals(SheetExchange.Problem.UNSUPPORTED_VERSION, magic.problem)
        assertEquals(4, magic.version)
        val schema = refused(text.replace("\"schemaVersion\":3", "\"schemaVersion\":9"))
        assertEquals(SheetExchange.Problem.UNSUPPORTED_VERSION, schema.problem)
        assertEquals(9, schema.version)
    }

    @Test
    fun `malformed and unsafe files are refused before import`() {
        assertEquals(
            SheetExchange.Problem.UNREADABLE,
            refused("#BLIFE-BCSV 3\n{not json").problem
        )
        assertEquals(
            SheetExchange.Problem.NOT_A_SHEET,
            refused("a,b\n1,2").problem
        )
        val text = SheetExchange.toBcsv(representative())
        // Path traversal in an asset.
        assertEquals(
            SheetExchange.Problem.UNSAFE_ASSET,
            refused(text.replace("images/a.jpg", "../evil.jpg")).problem
        )
        // Bad base64.
        val badBase64 = text.replace(
            Base64.getEncoder().encodeToString(imageBytes), "!!!not-base64!!!"
        )
        assertEquals(SheetExchange.Problem.BAD_ASSET, refused(badBase64).problem)
        // Hash mismatch.
        val badHash = text.replace(SheetExchange.sha256Hex(imageBytes), "0".repeat(64))
        assertEquals(SheetExchange.Problem.BAD_ASSET, refused(badHash).problem)
        // Duplicate column id.
        val duplicate = text.replace("col-score", "col-subject")
        assertEquals(SheetExchange.Problem.DUPLICATE_ID, refused(duplicate).problem)
        // Reference pointing outside the table.
        val badReference = text.replace("\"row\":0", "\"row\":99")
        assertEquals(
            SheetExchange.Problem.BAD_REFERENCE, refused(badReference).problem
        )
    }

    @Test
    fun `oversize input is refused by cap`() {
        // Boundary-test the gate itself: allocating a cap-sized string here
        // risks OOM in the 320 MB CI test heap (Kotlin repeat builds a
        // UTF-16 char[] first).
        assertTrue(!SheetExchange.textTooLarge(SheetExchange.MAX_TEXT_CHARS))
        assertTrue(SheetExchange.textTooLarge(SheetExchange.MAX_TEXT_CHARS + 1))
        val manyRows = SheetPayload(
            title = "T", type = SheetType.SIMPLE,
            columns = listOf(SheetColumn("A", id = "a")),
            bands = emptyList(), restrictScores = false,
            rows = List(SheetExchange.MAX_ROWS + 1) { listOf("x") }
        )
        try {
            SheetExchange.toBcsv(manyRows)
            fail("oversize export must throw")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `unknown future fields are preserved verbatim and reported`() {
        val text = SheetExchange.toBcsv(representative())
            .replaceFirst("{", """{"futureField":{"nested":[1,2]},"sheetFuture":true,""")
        val back = ok(text)
        assertTrue(back.unknownFields.containsKey("futureField"))
        assertTrue(back.importWarnings.any { it.contains("futureField") })
        val reExported = SheetExchange.toBcsv(back)
        assertTrue(reExported.contains("\"futureField\""))
        assertTrue(reExported.contains("\"nested\""))
    }

    @Test
    fun `preview summarises and references resolve or stay labelled`() {
        val payload = ok(SheetExchange.toBcsv(representative()))
        val resolved = SheetImport.preview(
            payload,
            unresolvedReferences = SheetImport
                .unresolvedReferences(payload, setOf("person:7")).size
        )
        assertEquals(1, resolved.rowCount)
        assertEquals(7, resolved.columnCount)
        assertEquals(1, resolved.assetCount)
        assertEquals(0, resolved.unresolvedReferenceCount)
        val unresolved = SheetImport.unresolvedReferences(payload, emptySet())
        assertEquals(1, unresolved.size)
        assertEquals("Ali", unresolved.single().snapshotLabel)
        assertTrue(
            SheetImport.referenceWarnings(payload, emptySet())
                .any { it.contains("Ali") }
        )
    }

    @Test
    fun `merge by stable row id updates and appends, never deletes`() {
        val payload = representative()
        val existingRows = listOf(
            payload.typedRows.single(),
            listOf(TypedCell.text("Keep me"))
        )
        val incoming = payload.copy(
            typedRows = listOf(
                payload.typedRows.single().mapIndexed { index, cell ->
                    if (index == 0) TypedCell.text("Mechanics updated") else cell
                },
                payload.typedRows.single()
            ),
            rowIds = listOf("row-stable-1", "row-stable-2"),
            rowCreatedAt = listOf(1000L, 4000L),
            rowUpdatedAt = listOf(5000L, 4000L)
        )
        val outcome = SheetImport.planMerge(
            existingColumns = payload.columns,
            existingRows = existingRows,
            existingRowIds = listOf("row-stable-1", "row-keep"),
            existingCreatedAt = listOf(1000L, 900L),
            existingUpdatedAt = listOf(2000L, 900L),
            payload = incoming
        )
        assertTrue(outcome is SheetImport.MergeOutcome.Ok)
        val plan = outcome as SheetImport.MergeOutcome.Ok
        assertEquals(3, plan.rows.size)
        assertEquals("Mechanics updated", plan.rows[0][0].value)
        assertEquals("Keep me", plan.rows[1][0].value)
        assertEquals(1, plan.added)
        assertEquals(1, plan.updated)
        assertEquals(5000L, plan.rowUpdatedAt[0])
    }

    @Test
    fun `merge is refused when columns do not match`() {
        val payload = representative()
        val outcome = SheetImport.planMerge(
            existingColumns = listOf(SheetColumn("Other", id = "other")),
            existingRows = emptyList(),
            existingRowIds = emptyList(),
            existingCreatedAt = emptyList(),
            existingUpdatedAt = emptyList(),
            payload = payload
        )
        assertTrue(outcome is SheetImport.MergeOutcome.Refused)
    }

    @Test
    fun `assets remap to content-addressed paths and cells follow`() {
        val payload = representative()
        val remapped = SheetImport.remapAssets(payload)
        val expected = "images/${SheetExchange.sha256Hex(imageBytes)}.jpg"
        assertEquals(expected, remapped.assets.single().path)
        assertEquals(expected, remapped.coverUri)
        assertEquals(expected, remapped.typedRows[0][5].value)
        // Same content from another name lands on the same file: no duplicates.
        val again = SheetImport.remapAssets(
            payload.copy(
                assets = listOf(BcsvAsset("images/other.jpg", imageBytes)),
                coverUri = "images/other.jpg"
            )
        )
        assertEquals(expected, again.assets.single().path)
    }

    @Test
    fun `csv sniffs semicolon and tab and infers types honestly`() {
        val semicolon = SheetExchange.fromCsv(
            "Name;Score;When\nAli;١٨;2026-01-02\nMona;20;2026-01-03"
        ) as SheetExchange.Result.Ok
        assertEquals(3, semicolon.payload.columns.size)
        assertEquals(CellType.NUMBER, semicolon.payload.columns[1].type)
        assertEquals("18", semicolon.payload.typedRows[0][1].value)
        assertEquals(CellType.DATE, semicolon.payload.columns[2].type)
        assertTrue(semicolon.payload.importWarnings.any { it.contains("delimiter") })

        val tab = SheetExchange.fromCsv("A\tB\n1\t2") as SheetExchange.Result.Ok
        assertEquals(2, tab.payload.columns.size)
        assertEquals("2", tab.payload.rows.single()[1])

        // Leading-zero identifiers and mixed columns stay text.
        val ids = SheetExchange.fromCsv("Code\n007\n012") as SheetExchange.Result.Ok
        assertEquals(null, ids.payload.columns.single().type)
        val mixed = SheetExchange.fromCsv("X\n1\nhello") as SheetExchange.Result.Ok
        assertEquals(null, mixed.payload.columns.single().type)
        assertEquals("hello", mixed.payload.rows[1].single())
    }

    @Test
    fun `csv export escapes injection quotes and round-trips`() {
        val payload = SheetPayload(
            title = "T", type = SheetType.SIMPLE,
            columns = listOf(
                SheetColumn("A", id = "a"), SheetColumn("B", id = "b")
            ),
            bands = emptyList(), restrictScores = false,
            rows = listOf(
                listOf("=2+2", "hello, \"world\""),
                listOf("+SUM(A1)", "two\nlines"),
                listOf("-5", "@handle")
            ),
            typedRows = listOf(
                listOf(TypedCell.text("=2+2"), TypedCell.text("hello, \"world\"")),
                listOf(TypedCell.text("+SUM(A1)"), TypedCell.text("two\nlines")),
                listOf(TypedCell.text("-5"), TypedCell.text("@handle"))
            )
        )
        val csv = SheetExchange.toCsv(payload)
        assertTrue(csv.contains("'=2+2"))
        assertTrue(csv.contains("'+SUM(A1)"))
        assertTrue(csv.contains("\"hello, \"\"world\"\"\""))
        val back = SheetExchange.fromCsv(csv) as SheetExchange.Result.Ok
        assertEquals("=2+2", back.payload.rows[0][0])
        assertEquals("hello, \"world\"", back.payload.rows[0][1])
        assertEquals("two\nlines", back.payload.rows[1][1])
        assertEquals("@handle", back.payload.rows[2][1])
        // CSV warnings name what cannot be preserved.
        val warnings = SheetExchange.exportWarnings(
            representative(), SheetExchange.Kind.CSV
        )
        assertTrue(warnings.any { it.contains("BCSV") })
        assertTrue(warnings.any { it.contains("Image") })
        assertTrue(warnings.any { it.contains("Person") })
    }

    @Test
    fun `bcsv export warnings are empty when everything is embedded`() {
        val warnings = SheetExchange.exportWarnings(
            representative(), SheetExchange.Kind.BCSV
        )
        // Only the unknown-type preservation note remains.
        assertTrue(warnings.all { it.contains("verbatim") })
        val missing = representative().copy(assets = emptyList())
        assertTrue(
            SheetExchange.exportWarnings(missing, SheetExchange.Kind.BCSV)
                .any { it.contains("image", ignoreCase = true) }
        )
    }
}
