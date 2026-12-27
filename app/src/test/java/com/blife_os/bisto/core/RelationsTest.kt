package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 7: stable identity, relations, live vs snapshot. The data layer only
 * fetches rows; every rule that decides identity or display lives here and is
 * proven here.
 */
class RelationsTest {

    private val personId = StableIds.newId()
    private val ideaId = StableIds.newId()
    private val noteId = StableIds.newId()
    private val person = EntityRef(EntityKind.PERSON, personId)
    private val idea = EntityRef(EntityKind.IDEA, ideaId)
    private val note = EntityRef(EntityKind.NOTE, noteId)

    // ---------------------------------------------------------- stable ids

    @Test
    fun `minted ids are valid uuids and distinct`() {
        val ids = List(200) { StableIds.newId() }
        assertTrue(ids.all { StableIds.isValid(it) })
        assertEquals(ids.size, ids.toSet().size)
        assertFalse(StableIds.isValid(""))
        assertFalse(StableIds.isValid("7"))
        assertFalse(StableIds.isValid("not-a-uuid"))
    }

    @Test
    fun `backfill keeps valid ids and mints distinct ones for blanks and duplicates`() {
        val kept = StableIds.newId()
        var counter = 0
        val landed = StableIds.backfill(
            listOf(kept, "", kept, "  ", StableIds.newId())
        ) { "minted-${counter++}" }
        assertEquals(kept, landed[0])
        assertEquals(landed.size, landed.toSet().size)
        assertTrue(landed.none { it.isBlank() })
    }

    @Test
    fun `import decision preserves unknown, flags collision, mints for blank`() {
        val existing = setOf(personId)
        assertEquals(
            StableIds.ImportDecision.Preserve,
            StableIds.importDecision(ideaId, existing)
        )
        assertEquals(
            StableIds.ImportDecision.Collision,
            StableIds.importDecision(personId, existing)
        )
        assertEquals(
            StableIds.ImportDecision.MintNew,
            StableIds.importDecision("", existing)
        )
        assertEquals(
            StableIds.ImportDecision.MintNew,
            StableIds.importDecision("legacy-7", existing)
        )
    }

    @Test
    fun `landed id - duplicate choice mints, replace keeps the identity`() {
        val existing = setOf(personId)
        assertEquals(ideaId, StableIds.landedId(ideaId, existing, duplicate = false))
        assertEquals(personId, StableIds.landedId(personId, existing, duplicate = false))
        val copy = StableIds.landedId(personId, existing, duplicate = true)
        assertNotEquals(personId, copy)
        assertTrue(StableIds.isValid(copy))
    }

    @Test
    fun `identity survives rename because relations store the id, not the name`() {
        var title = "Old name"
        val relation = RelationRecord(idea, person)
        title = "New name"
        assertEquals("New name", title)
        assertEquals(listOf(person), Relations.otherEnds(idea, listOf(relation)))
        assertEquals(personId, relation.target.stableId)
    }

    // ------------------------------------------------------------ relations

    @Test
    fun `relations are discoverable from both directions`() {
        val relations = listOf(
            RelationRecord(idea, person),
            RelationRecord(note, idea),
            RelationRecord(person, note)
        )
        assertEquals(setOf(person, note), Relations.otherEnds(idea, relations).toSet())
        assertEquals(setOf(idea, note), Relations.otherEnds(person, relations).toSet())
        assertEquals(setOf(idea, person), Relations.otherEnds(note, relations).toSet())
    }

    @Test
    fun `duplicate links are refused in either direction, self links too`() {
        val existing = listOf(RelationRecord(idea, person))
        assertEquals(
            Relations.Refusal.DUPLICATE,
            Relations.refusal(idea, person, existing)
        )
        assertEquals(
            Relations.Refusal.DUPLICATE,
            Relations.refusal(person, idea, existing)
        )
        assertEquals(Relations.Refusal.SELF, Relations.refusal(idea, idea, existing))
        assertEquals(
            Relations.Refusal.INVALID,
            Relations.refusal(idea, EntityRef(EntityKind.NOTE, ""), existing)
        )
        assertNull(Relations.refusal(idea, note, existing))
    }

    @Test
    fun `deleting an entity removes its relations and only its relations`() {
        val relations = listOf(
            RelationRecord(idea, person),
            RelationRecord(note, idea),
            RelationRecord(person, note)
        )
        assertEquals(
            listOf(RelationRecord(person, note)),
            Relations.afterDelete(idea, relations)
        )
        assertEquals(relations, Relations.afterDelete(
            EntityRef(EntityKind.SHEET, StableIds.newId()), relations
        ))
    }

    @Test
    fun `reserved kinds parse but are not offered in the picker`() {
        assertEquals(EntityKind.TASK, EntityKind.fromWire("task"))
        assertEquals(EntityKind.ROADMAP, EntityKind.fromWire("roadmap"))
        assertFalse(EntityKind.TASK in EntityKind.linkable)
        assertFalse(EntityKind.ROADMAP in EntityKind.linkable)
        assertEquals(person, EntityRef.parse("person:$personId"))
        assertNull(EntityRef.parse("person:"))
        assertNull(EntityRef.parse("bogus:$personId"))
    }

    // -------------------------------------------------- live vs snapshot

    @Test
    fun `live reference follows renames, snapshot never changes`() {
        val live = ReferenceValue(person, ReferenceMode.LIVE, label = "Ali")
        assertEquals("Ali Hassan", live.resolve("Ali Hassan").label)
        assertFalse(live.resolve("Ali Hassan").unresolved)

        val snapshot = live.snapshotOf("Ali", "images/ali.jpg", at = 1234L)
        val resolved = snapshot.resolve("Ali Hassan", "images/new.jpg")
        assertEquals("Ali", resolved.label)
        assertEquals("images/ali.jpg", resolved.imageUri)
        assertEquals(1234L, resolved.snapshotAt)
        assertEquals(ReferenceMode.SNAPSHOT, resolved.mode)
    }

    @Test
    fun `missing live target is unresolved with last-known label, snapshot survives deletion`() {
        val live = ReferenceValue(person, ReferenceMode.LIVE, label = "Ali")
        val gone = live.resolve(null)
        assertTrue(gone.unresolved)
        assertEquals("Ali", gone.label)

        val snapshot = live.snapshotOf("Ali", "", at = 99L)
        val afterDelete = snapshot.resolve(null)
        assertFalse(afterDelete.unresolved)
        assertEquals("Ali", afterDelete.label)
    }

    @Test
    fun `mode conversion is explicit in both directions`() {
        val live = ReferenceValue(person, ReferenceMode.LIVE, label = "Ali")
        val snapshot = live.snapshotOf("Ali", "", at = 5L)
        assertEquals(ReferenceMode.SNAPSHOT, snapshot.mode)
        val back = snapshot.asLive()
        assertEquals(ReferenceMode.LIVE, back.mode)
        assertEquals(0L, back.snapshotAt)
        assertEquals("Ali Hassan", back.resolve("Ali Hassan").label)
    }

    // ------------------------------------------------------- typed cells

    @Test
    fun `person cell envelope carries mode kind snapshot and image`() {
        val cell = TypedCell(
            type = CellType.PERSON, value = personId, label = "Ali",
            refMode = "snapshot", targetKind = "person",
            snapshotAt = 4242L, imageUri = "images/ali.jpg"
        )
        val back = SheetCodec.decodeCells(SheetCodec.encodeCells(listOf(cell))).single()
        assertEquals(cell, back)
        assertEquals(ReferenceMode.SNAPSHOT, back.referenceMode)
        assertEquals(person, back.referenceValue()?.target)
    }

    @Test
    fun `legacy person cell without mode reads as live and keeps its label`() {
        val legacy = SheetCodec.decodeCells(
            """[{"t":"person","v":"7","label":"Ali"}]"""
        ).single()
        assertEquals(ReferenceMode.LIVE, legacy.referenceMode)
        assertEquals("Ali", legacy.label)
    }

    @Test
    fun `display reference badges snapshot and unresolved, live shows current`() {
        val live = TypedCell(CellType.PERSON, personId, "Ali")
        assertEquals(
            "Ali Hassan",
            SheetTypes.displayReference(live, "Ali Hassan", "Snapshot", "Unresolved")
        )
        assertEquals(
            "Ali (Unresolved)",
            SheetTypes.displayReference(live, null, "Snapshot", "Unresolved")
        )
        val snapshot = live.copy(refMode = "snapshot", snapshotAt = 1L)
        assertEquals(
            "Ali (Snapshot)",
            SheetTypes.displayReference(snapshot, "Ali Hassan", "Snapshot", "Unresolved")
        )
        assertEquals(
            "Ali (Snapshot)",
            SheetTypes.displayReference(snapshot, null, "Snapshot", "Unresolved")
        )
    }

    // -------------------------------------------------------------- BCSV

    @Test
    fun `bcsv carries real stable ids and reference mode`() {
        val sheetId = StableIds.newId()
        val rowId = StableIds.newId()
        val payload = SheetPayload(
            title = "People",
            type = SheetType.SIMPLE,
            columns = listOf(
                SheetColumn("Who", id = "col-who", type = CellType.PERSON),
                SheetColumn("Link", id = "col-link", type = CellType.RELATION)
            ),
            bands = emptyList(),
            restrictScores = false,
            rows = listOf(listOf("Ali", "Idea")),
            typedRows = listOf(
                listOf(
                    TypedCell(
                        CellType.PERSON, personId, "Ali",
                        refMode = "live", targetKind = "person"
                    ),
                    TypedCell(
                        CellType.RELATION, ideaId, "Idea",
                        refMode = "snapshot", targetKind = "idea", snapshotAt = 77L
                    )
                )
            ),
            stableId = sheetId,
            rowIds = listOf(rowId)
        )
        val back = (SheetExchange.fromBcsv(SheetExchange.toBcsv(payload))
            as SheetExchange.Result.Ok).payload
        assertEquals(sheetId, back.stableId)
        assertEquals(listOf(rowId), back.rowIds)
        assertEquals(2, back.references.size)
        val personRef = back.references.first { it.targetKind == "person" }
        assertEquals(personId, personRef.targetStableId)
        assertEquals("live", personRef.mode)
        val ideaRef = back.references.first { it.targetKind == "idea" }
        assertEquals(ideaId, ideaRef.targetStableId)
        assertEquals("snapshot", ideaRef.mode)
        assertEquals(77L, ideaRef.snapshotAt)
        // Snapshot references never count unresolved; live ones resolve by id.
        assertEquals(
            1,
            SheetImport.unresolvedReferences(back, emptySet()).size
        )
        assertEquals(
            0,
            SheetImport.unresolvedReferences(back, setOf("person:$personId")).size
        )
    }

    @Test
    fun `bcsv merge by row stable id updates the same row and appends new ones`() {
        val columns = listOf(SheetColumn("Name", id = "col-name", type = CellType.TEXT))
        val rowA = StableIds.newId()
        val rowB = StableIds.newId()
        val payload = SheetPayload(
            title = "T", type = SheetType.SIMPLE, columns = columns,
            bands = emptyList(), restrictScores = false,
            rows = listOf(listOf("A2"), listOf("B")),
            typedRows = listOf(
                listOf(TypedCell.text("A2")),
                listOf(TypedCell.text("B"))
            ),
            rowIds = listOf(rowA, rowB)
        )
        val outcome = SheetImport.planMerge(
            existingColumns = columns,
            existingRows = listOf(listOf(TypedCell.text("A"))),
            existingRowIds = listOf(rowA),
            existingCreatedAt = listOf(100L),
            existingUpdatedAt = listOf(100L),
            payload = payload
        ) as SheetImport.MergeOutcome.Ok
        assertEquals(2, outcome.rows.size)
        assertEquals("A2", outcome.rows[0][0].value)
        assertEquals("B", outcome.rows[1][0].value)
        assertEquals(listOf(rowA, rowB), outcome.rowIds)
        assertEquals(1, outcome.added)
        assertEquals(1, outcome.updated)
    }

    // ------------------------------------------------------------ backup

    @Test
    fun `backup round-trips relations and stable ids`() {
        val data = BackupData(
            exportedAt = 1_735_689_600_000L,
            schemaVersion = 33,
            tables = mapOf(
                "people" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1L),
                        "name" to BackupCell.text("Ali"),
                        "stableId" to BackupCell.text(personId)
                    )
                ),
                "ideas" to listOf(
                    mapOf(
                        "id" to BackupCell.number(2L),
                        "title" to BackupCell.text("Idea"),
                        "stableId" to BackupCell.text(ideaId)
                    )
                ),
                "relations" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1L),
                        "sourceKind" to BackupCell.text("idea"),
                        "sourceStableId" to BackupCell.text(ideaId),
                        "targetKind" to BackupCell.text("person"),
                        "targetStableId" to BackupCell.text(personId),
                        "relationType" to BackupCell.text("related"),
                        "createdAt" to BackupCell.number(123L)
                    )
                )
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(
            BackupFormat.encode(data),
            knownTables = setOf("people", "ideas", "relations")
        )
        assertEquals(data.tables, decoded.tables)
        assertEquals(
            personId,
            decoded.tables.getValue("relations").single()
                .getValue("targetStableId").value
        )
    }
}
