package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sheets versions on the Phase 8 manifest/blob store. */
class SheetHistoryTest {

    private fun snapshot() = SheetHistory.SheetSnapshot(
        stableId = "sheet-1",
        title = "Marks",
        type = "EXAMES",
        coverUri = "images/cover.png",
        columnsJson = """[{"id":"c1","name":"Name"}]""",
        bandsJson = "[]",
        restrictScores = true,
        tint = "gold",
        groupId = 7L,
        themeJson = "{}",
        note = "term 1",
        specialRowsJson = "[]",
        sourceModelId = 3L,
        rulesJson = "[]",
        rows = listOf(
            SheetHistory.RowSnapshot("row-a", 0, """["Ali"]""", 10L, 20L),
            SheetHistory.RowSnapshot(
                "row-b", 1,
                """[{"t":"file","v":"attachments/x.pdf","l":"x.pdf"}]""",
                11L, 21L
            )
        ),
        views = listOf(
            SheetHistory.ViewSnapshot("Board", "BOARD", "{}", 0, 5L, 6L)
        )
    )

    @Test
    fun roundTripThroughManifestAndBlobs() {
        val original = snapshot()
        val (manifest, blobs) = SheetHistory.toManifest(original)
        assertTrue(SheetHistory.isSheetManifest(manifest))
        // The generic history paths decode this manifest and walk its
        // blob hashes; that is what makes retention/cleanup work.
        val decoded = HistoryCore.decodeManifest(manifest.encode())!!
        assertEquals(blobs.map { it.hash }.toSet(), decoded.blobHashes)
        val byHash = blobs.associateBy { it.hash }
        val restored = SheetHistory.fromManifest(decoded) { byHash[it] }
        assertEquals(original, restored)
    }

    @Test
    fun identicalStatesHashIdentically() {
        val first = SheetHistory.toManifest(snapshot()).first
        val second = SheetHistory.toManifest(snapshot()).first
        assertEquals(first.encode(), second.encode())
    }

    @Test
    fun missingRowBlobIsDamagedNotHalfApplied() {
        val (manifest, blobs) = SheetHistory.toManifest(snapshot())
        assertNull(SheetHistory.fromManifest(manifest) { null })
        val one = blobs.first()
        assertNull(
            SheetHistory.fromManifest(manifest) {
                if (it == one.hash) one else null
            }
        )
    }

    @Test
    fun documentManifestIsNotASheet() {
        val document = HistoryCore.Manifest(
            title = "Note", tags = "", ink = "auto", fontSp = 0f,
            coverUri = null, icon = "", extra = emptyMap(),
            pages = emptyList()
        )
        assertNull(SheetHistory.fromManifest(document) { null })
    }

    @Test
    fun compareCountsRowChanges() {
        val before = snapshot()
        val now = before.copy(
            title = "Marks 2",
            rows = listOf(
                before.rows[0].copy(cellsJson = """["Ali","9"]"""),
                SheetHistory.RowSnapshot("row-c", 1, "[]", 30L, 30L)
            )
        )
        val compare = SheetHistory.compare(before, now)
        assertTrue(compare.titleChanged)
        assertEquals(1, compare.rowsAdded)
        assertEquals(1, compare.rowsRemoved)
        assertEquals(1, compare.rowsChanged)
        assertEquals(2, compare.rowsBefore)
        assertEquals(2, compare.rowsNow)
    }
}
