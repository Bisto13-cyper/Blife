package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.IdeaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9 integration matrix, core level: the modules work alone, link
 * optionally, and survive rename/delete/export/history without depending on
 * each other. Device behaviour is the owner's phone pass; these tests pin
 * the shared logic every screen relies on.
 */
class IntegrationPhase9Test {

    private fun sheetPayload() = SheetPayload(
        title = "Term",
        type = SheetType.SIMPLE,
        columns = listOf(
            SheetColumn("Subject", id = "c-subject", type = CellType.TEXT),
            SheetColumn("Score", ColumnKind.NUMBER, id = "c-score", type = CellType.NUMBER),
            SheetColumn("State", id = "c-state", type = CellType.STATUS,
                choices = listOf("Done", "Delayed"))
        ),
        rows = listOf(
            listOf("Mechanics", "18", "Done"),
            listOf("Optics", "9", "Delayed")
        ),
        typedRows = listOf(
            listOf(TypedCell.text("Mechanics"), TypedCell(CellType.NUMBER, "18"),
                TypedCell(CellType.STATUS, "Done")),
            listOf(TypedCell.text("Optics"), TypedCell(CellType.NUMBER, "9"),
                TypedCell(CellType.STATUS, "Delayed"))
        ),
        rules = listOf(
            ConditionalRule(
                id = "r1", scope = RuleScope.ROW, columnId = "c-state",
                operator = RuleOperator.EQ, value = "Delayed", fillColor = "#FF0000"
            )
        ),
        views = listOf(
            SheetViewDef(
                id = "v1", name = "By score", kind = ViewKind.GRID,
                config = SheetViewConfig(sort = listOf(SortKey("c-score", ascending = false)))
            )
        ),
        bands = emptyList(),
        restrictScores = false,
        stableId = "sheet-1",
        rowIds = listOf("row-1", "row-2")
    )

    @Test
    fun `notes work with no ideas sheets or links anywhere`() {
        val pages = listOf("# Plan\n\n- [ ] read\n- [x] write", "second page")
        val back = MarkdownFile.import(MarkdownFile.export("Solo note", pages))
        assertEquals("Solo note", back.title)
        assertEquals(pages, back.pages)
        assertTrue(Relations.otherEnds(
            EntityRef(EntityKind.NOTE, "n1"), emptyList()
        ).isEmpty())
    }

    @Test
    fun `ideas capture and promote without any note page existing`() {
        val capture = IdeaWorkflows.parseCapture("Build a treehouse")!!
        assertEquals(IdeaKind.ONE_LINE, capture.kind)
        val idea = IdeaLike(
            id = 5L, title = capture.title, body = capture.body,
            kind = capture.kind, createdAt = 1L, updatedAt = 1L
        )
        val promoted = IdeaWorkflows.promote(idea)
        assertEquals(IdeaKind.FULL, promoted.kind)
        assertEquals(5L, promoted.id)
    }

    @Test
    fun `sheets work with no persons and no other module used`() {
        val payload = sheetPayload()
        val csv = SheetExchange.toCsv(payload)
        assertTrue(csv.contains("Mechanics"))
        val read = SheetExchange.fromCsv(csv)
        assertTrue(read is SheetExchange.Result.Ok)
        assertEquals(2, (read as SheetExchange.Result.Ok).payload.rows.size)
    }

    @Test
    fun `linking is optional symmetric and rename-proof`() {
        val idea = EntityRef(EntityKind.IDEA, "idea-1")
        val person = EntityRef(EntityKind.PERSON, "person-1")
        val link = RelationRecord(idea, person)
        assertEquals(listOf(person), Relations.otherEnds(idea, listOf(link)))
        assertEquals(listOf(idea), Relations.otherEnds(person, listOf(link)))
        // Renaming either side changes no stored identity.
        assertEquals(null, Relations.refusal(idea, EntityRef(EntityKind.NOTE, "n1"), listOf(link)))
        assertEquals(
            Relations.Refusal.DUPLICATE,
            Relations.refusal(person, idea, listOf(link))
        )
    }

    @Test
    fun `deleting a linked entity leaves the other side intact and unlinked`() {
        val note = EntityRef(EntityKind.NOTE, "n1")
        val idea = EntityRef(EntityKind.IDEA, "i1")
        val sheet = EntityRef(EntityKind.SHEET, "s1")
        val links = listOf(RelationRecord(idea, note), RelationRecord(idea, sheet))
        val afterDelete = Relations.afterDelete(note, links)
        assertEquals(listOf(RelationRecord(idea, sheet)), afterDelete)
        assertEquals(listOf(sheet), Relations.otherEnds(idea, afterDelete))
    }

    @Test
    fun `live reference follows rename snapshot stays frozen after delete`() {
        val person = EntityRef(EntityKind.PERSON, "p1")
        val live = ReferenceValue(person, ReferenceMode.LIVE, label = "Ali")
        val snapshot = ReferenceValue(
            person, ReferenceMode.SNAPSHOT, label = "Ali", snapshotAt = 42L
        )
        assertEquals("Ali Hassan", live.resolve("Ali Hassan").label)
        assertEquals("Ali", snapshot.resolve("Ali Hassan").label)
        // Source deleted: live badges unresolved with last-known, snapshot unchanged.
        assertTrue(live.resolve(null).unresolved)
        assertEquals("Ali", live.resolve(null).label)
        assertFalse(snapshot.resolve(null).unresolved)
        assertEquals("Ali", snapshot.resolve(null).label)
    }

    @Test
    fun `bcsv round trip preserves identity rules views and rows`() {
        val payload = sheetPayload()
        val read = SheetExchange.fromBcsv(SheetExchange.toBcsv(payload))
        assertTrue(read is SheetExchange.Result.Ok)
        val back = (read as SheetExchange.Result.Ok).payload
        assertEquals("sheet-1", back.stableId)
        assertEquals(listOf("row-1", "row-2"), back.rowIds)
        assertEquals(payload.rules, back.rules)
        assertEquals(payload.views, back.views)
        assertEquals(payload.rows, back.rows)
    }

    @Test
    fun `csv is plain external table with formula injection escaped`() {
        val payload = sheetPayload().copy(
            rows = listOf(listOf("=2+5", "18", "Done")),
            typedRows = listOf(
                listOf(TypedCell.text("=2+5"), TypedCell(CellType.NUMBER, "18"),
                    TypedCell(CellType.STATUS, "Done"))
            ),
            rowIds = listOf("row-1")
        )
        val csv = SheetExchange.toCsv(payload)
        assertFalse(csv.lines().any { it.startsWith("=2+5") })
        val back = SheetExchange.fromCsv(csv)
        assertTrue(back is SheetExchange.Result.Ok)
    }

    @Test
    fun `model edits do not leak into a sheet made from it`() {
        val model = SheetModel(
            key = "m1", name = "Exams", type = SheetType.EXAMES,
            columns = listOf(SheetColumn("Subject", id = "c1")),
            bands = emptyList()
        )
        val sheetConfig = SheetConfig.of(model)
        val editedModel = model.copy(
            columns = listOf(SheetColumn("Renamed", id = "c1"), SheetColumn("Extra", id = "c2"))
        )
        // The sheet keeps its own copy until an explicit update is applied.
        assertEquals(listOf("Subject"), sheetConfig.columns.map { it.name })
        val diff = SheetModelOps.diff(sheetConfig, editedModel)
        assertTrue(diff.isNotEmpty())
        val applied = SheetModelOps.applied(sheetConfig, editedModel)
        assertEquals(listOf("Renamed", "Extra"), applied.columns.map { it.name })
    }

    @Test
    fun `conditional rule and sort react to changed values`() {
        val payload = sheetPayload()
        val delayed = payload.typedRows[1]
        val style = ConditionalRules.evaluate(payload.rules, payload.columns, 1, delayed)
        assertEquals("#FF0000", style.row.fillColor)
        val fixed = delayed.map {
            if (it.type == CellType.STATUS) TypedCell(CellType.STATUS, "Done") else it
        }
        val cleared = ConditionalRules.evaluate(payload.rules, payload.columns, 1, fixed)
        assertEquals("", cleared.row.fillColor)

        val rows = payload.typedRows.mapIndexed { index, cells ->
            SheetRowData(
                id = index + 1L, position = index, cells = cells,
                stableId = payload.rowIds[index]
            )
        }
        val sorted = SheetViews.apply(rows, payload.columns, payload.views[0].config)
        assertEquals(listOf("row-1", "row-2"), sorted.map { it.stableId })
        // Sorting is presentation only: identities and positions are untouched.
        assertEquals(listOf(0, 1), rows.map { it.position })
    }

    @Test
    fun `history cleanup can never plan pinned newest or live documents`() {
        val now = 2_000_000_000L
        fun meta(id: Long, doc: String, ageDays: Long, pinned: Boolean = false) =
            HistoryCore.VersionMeta(
                id, "note", doc, now - ageDays * 86_400_000, pinned, 100, setOf("h$id")
            )
        val versions = listOf(
            meta(1, "a", 300), meta(2, "a", 200, pinned = true), meta(3, "a", 0),
            meta(4, "b", 300)
        )
        val plan = HistoryCore.planCleanup(
            versions,
            blobSizes = versions.associate { "h${it.id}" to 500L },
            manifestSizes = versions.associate { it.id to 100L },
            policy = HistoryCore.Policy(retentionDays = 90, maxVersionsPerDocument = 1),
            now = now
        )
        assertEquals(listOf(1L), plan.deleteVersionIds)
    }

    @Test
    fun `long page and large sheet stay tractable in core logic`() {
        val longPage = (1..2_000).joinToString("\n\n") { "Paragraph $it with **bold** words." }
        val back = MarkdownFile.import(MarkdownFile.export("Long", listOf(longPage)))
        assertEquals(longPage, back.pages[0])

        val columns = sheetPayload().columns
        val rows = (1..5_000).map { i ->
            SheetRowData(
                id = i.toLong(), position = i - 1,
                cells = listOf(
                    TypedCell.text("Subject $i"),
                    TypedCell(CellType.NUMBER, (i % 100).toString()),
                    TypedCell(CellType.STATUS, if (i % 7 == 0) "Delayed" else "Done")
                ),
                stableId = "row-$i"
            )
        }
        val config = SheetViewConfig(sort = listOf(SortKey("c-score", ascending = false)))
        val sorted = SheetViews.apply(rows, columns, config)
        assertEquals(5_000, sorted.size)
        assertEquals(99.0, SheetMath.parseNumber(sorted.first().cells[1].value))
        val delayedCount = rows.count {
            ConditionalRules.evaluate(sheetPayload().rules, columns, 0, it.cells)
                .row.fillColor.isNotEmpty()
        }
        assertEquals(714, delayedCount)
    }

    @Test
    fun `restart persistence is format-stable for documents sheets and relations`() {
        // What survives a restart is what the formats encode: re-encoding a
        // decoded value is a fixed point, so a reload cannot drift content.
        val payload = sheetPayload()
        val once = SheetExchange.toBcsv(payload)
        val decoded = (SheetExchange.fromBcsv(once) as SheetExchange.Result.Ok).payload
        val twice = SheetExchange.toBcsv(decoded)
        val decodedTwice = (SheetExchange.fromBcsv(twice) as SheetExchange.Result.Ok).payload
        assertEquals(decoded.rows, decodedTwice.rows)
        assertEquals(decoded.stableId, decodedTwice.stableId)
        assertEquals(decoded.rowIds, decodedTwice.rowIds)

        val manifest = HistoryCore.Manifest(
            title = "Note", tags = "", ink = "", fontSp = 0f, coverUri = null,
            icon = "", extra = emptyMap(),
            pages = listOf(
                HistoryCore.PageSnapshot(
                    stableId = "page-1", paper = null, background = null,
                    ink = null, fontSp = null, font = null,
                    blocks = listOf("b1" to HistoryCore.BlockSnapshot("b1", "text", "", "hi").hash)
                )
            )
        )
        assertEquals(manifest, HistoryCore.decodeManifest(manifest.encode()))
    }
}
