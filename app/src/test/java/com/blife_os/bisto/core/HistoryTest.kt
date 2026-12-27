package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 8: blob dedupe/compression, manifests, retention, triggers, compare. */
class HistoryTest {

    private fun block(id: String, content: String) =
        HistoryCore.BlockSnapshot(id, "text", "", content)

    private fun manifest(
        title: String = "Note",
        pages: List<List<HistoryCore.BlockSnapshot>>
    ) = HistoryCore.Manifest(
        title = title, tags = "", ink = "", fontSp = 0f, coverUri = null, icon = "",
        extra = emptyMap(),
        pages = pages.mapIndexed { index, blocks ->
            HistoryCore.PageSnapshot(
                stableId = "page-$index", paper = null, background = null,
                ink = null, fontSp = null, font = null,
                blocks = blocks.map { it.id to it.hash }
            )
        }
    )

    @Test
    fun `identical blocks share one hash and compress round trip`() {
        val a = block("1", "hello world ".repeat(50))
        val b = block("2", "hello world ".repeat(50))
        assertEquals(a.hash, b.hash)
        val stored = HistoryCore.compress(a.canonical())
        assertTrue(stored.size < a.canonical().size)
        val back = HistoryCore.blockFromCanonical("1", HistoryCore.decompress(stored)!!)
        assertEquals(a, back)
    }

    @Test
    fun `incompressible and damaged blobs are handled honestly`() {
        val random = ByteArray(256) { (it * 37 % 251).toByte() }
        val stored = HistoryCore.compress(random)
        assertTrue(random.contentEquals(HistoryCore.decompress(stored)))
        assertNull(HistoryCore.decompress(byteArrayOf(9, 1, 2, 3)))
        assertNull(HistoryCore.decompress(byteArrayOf(1, 1, 2, 3)))
        assertEquals(0, HistoryCore.decompress(ByteArray(0))!!.size)
    }

    @Test
    fun `manifest round trips and identical states hash identically`() {
        val blocks = listOf(block("a", "one"), block("b", "two"))
        val first = manifest(pages = listOf(blocks))
        val second = manifest(pages = listOf(blocks))
        assertEquals(first.hash(), second.hash())
        assertEquals(first, HistoryCore.decodeManifest(first.encode()))
        val edited = manifest(pages = listOf(listOf(block("a", "one!"), block("b", "two"))))
        assertNotEquals(first.hash(), edited.hash())
        assertNull(HistoryCore.decodeManifest("{broken"))
        assertNull(HistoryCore.decodeManifest("""{"v":99,"pages":[]}"""))
    }

    @Test
    fun `page titles ride in the manifest and old manifests decode untitled`() {
        val titled = HistoryCore.Manifest(
            title = "Note", tags = "", ink = "", fontSp = 0f, coverUri = null,
            icon = "", extra = emptyMap(),
            pages = listOf(
                HistoryCore.PageSnapshot(
                    stableId = "page-1", paper = null, background = null,
                    ink = null, fontSp = null, font = null,
                    blocks = emptyList(), title = "Shopping (Copy)"
                )
            )
        )
        assertEquals(titled, HistoryCore.decodeManifest(titled.encode()))
        // A rename alone is a different document state, so it versions.
        val renamed = titled.copy(
            pages = listOf(titled.pages.single().copy(title = "Groceries"))
        )
        assertNotEquals(titled.hash(), renamed.hash())
        // A manifest written before page titles has no title field at all.
        val legacy = HistoryCore.decodeManifest(
            """{"v":1,"title":"Note","tags":"","ink":"","fontSp":0,"coverUri":null,""" +
                """"icon":"","extra":{},"pages":[{"stableId":"page-1","paper":null,""" +
                """"background":null,"ink":null,"fontSp":null,"font":null,"blocks":[]}]}"""
        )
        assertEquals("", legacy!!.pages.single().title)
    }

    @Test
    fun `small edit stores only changed blocks`() {
        val base = (1..100).map { block("b$it", "paragraph $it with some words in it") }
        val edited = base.mapIndexed { index, snapshot ->
            if (index == 42) block(snapshot.id, "paragraph 43, edited") else snapshot
        }
        val beforeHashes = manifest(pages = listOf(base)).blobHashes
        val afterHashes = manifest(pages = listOf(edited)).blobHashes
        assertEquals(1, (afterHashes - beforeHashes).size)
        assertEquals(99, (afterHashes intersect beforeHashes).size)
    }

    private fun meta(
        id: Long, doc: String, at: Long, pinned: Boolean = false,
        hashes: Set<String> = setOf("h$id")
    ) = HistoryCore.VersionMeta(id, "note", doc, at, pinned, 100, hashes)

    @Test
    fun `cleanup never plans pinned or newest and frees orphaned blobs`() {
        val now = 1_000_000_000L
        val versions = listOf(
            meta(1, "a", now - 200L * 86_400_000),
            meta(2, "a", now - 100L * 86_400_000, pinned = true),
            meta(3, "a", now - 1_000),
            meta(4, "b", now - 200L * 86_400_000)
        )
        val plan = HistoryCore.planCleanup(
            versions,
            blobSizes = mapOf("h1" to 500, "h2" to 500, "h3" to 500, "h4" to 500),
            manifestSizes = versions.associate { it.id to 100L },
            policy = HistoryCore.Policy(retentionDays = 90),
            now = now
        )
        // 1 is old and unpinned; 2 pinned; 3 newest of a; 4 newest of b.
        assertEquals(listOf(1L), plan.deleteVersionIds)
        assertEquals(setOf("h1"), plan.deleteBlobHashes)
        assertEquals(600, plan.freedBytes)
        assertFalse(plan.pinnedExceedsCap)
    }

    @Test
    fun `per document count and byte cap delete oldest first`() {
        val now = 1_000_000_000L
        val versions = (1..10).map { meta(it.toLong(), "a", now - (10 - it) * 1000L) }
        val byCount = HistoryCore.planCleanup(
            versions,
            blobSizes = (1..10).associate { "h$it" to 100L },
            manifestSizes = versions.associate { it.id to 10L },
            policy = HistoryCore.Policy(
                maxVersionsPerDocument = 3, maxTotalBytes = 0, retentionDays = 0
            ),
            now = now
        )
        assertEquals((1L..7L).toList(), byCount.deleteVersionIds)

        val byCap = HistoryCore.planCleanup(
            versions,
            blobSizes = (1..10).associate { "h$it" to 100L },
            manifestSizes = versions.associate { it.id to 10L },
            policy = HistoryCore.Policy(
                maxVersionsPerDocument = 0, maxTotalBytes = 350, retentionDays = 0
            ),
            now = now
        )
        assertTrue(byCap.usageAfterBytes <= 350)
        assertEquals(10L, versions.last().id)
        assertFalse(10L in byCap.deleteVersionIds)
    }

    @Test
    fun `shared blobs survive and pinned over cap warns instead of deleting`() {
        val now = 1_000_000_000L
        val versions = listOf(
            meta(1, "a", now - 5000, hashes = setOf("shared", "old")),
            meta(2, "a", now - 1000, pinned = true, hashes = setOf("shared", "pinned"))
        )
        val plan = HistoryCore.planCleanup(
            versions,
            blobSizes = mapOf("shared" to 900, "old" to 100, "pinned" to 900),
            manifestSizes = mapOf(1L to 50, 2L to 50),
            policy = HistoryCore.Policy(
                maxVersionsPerDocument = 0, maxTotalBytes = 1000, retentionDays = 0
            ),
            now = now
        )
        assertEquals(listOf(1L), plan.deleteVersionIds)
        assertEquals(setOf("old"), plan.deleteBlobHashes)
        assertTrue(plan.pinnedExceedsCap)
        assertTrue(HistoryCore.nearLimit(900, HistoryCore.Policy(maxTotalBytes = 1000)))
        assertFalse(HistoryCore.nearLimit(100, HistoryCore.Policy(maxTotalBytes = 1000)))
    }

    @Test
    fun `trigger policy gates interval and disabled but never manual`() {
        val policy = HistoryCore.Policy(enabled = true, intervalMinutes = 10)
        assertFalse(
            HistoryCore.shouldCapture(policy, HistoryCore.Trigger.INTERVAL, 0, 5 * 60_000)
        )
        assertTrue(
            HistoryCore.shouldCapture(policy, HistoryCore.Trigger.INTERVAL, 0, 10 * 60_000)
        )
        assertTrue(HistoryCore.shouldCapture(policy, HistoryCore.Trigger.CLOSE, 0, 1))
        val off = policy.copy(enabled = false)
        assertFalse(HistoryCore.shouldCapture(off, HistoryCore.Trigger.CLOSE, 0, 1))
        assertFalse(HistoryCore.shouldCapture(off, HistoryCore.Trigger.INTERVAL, 0, Long.MAX_VALUE / 2))
        assertTrue(HistoryCore.shouldCapture(off, HistoryCore.Trigger.MANUAL, 0, 1))
        assertTrue(HistoryCore.shouldCapture(off, HistoryCore.Trigger.RESTORE_SAFETY, 0, 1))
        assertFalse(
            HistoryCore.shouldCapture(
                policy.copy(intervalMinutes = 0), HistoryCore.Trigger.INTERVAL, 0, Long.MAX_VALUE / 2
            )
        )
    }

    @Test
    fun `compare reports added removed changed by block identity`() {
        val before = manifest(
            title = "Old",
            pages = listOf(listOf(block("a", "keep"), block("b", "before"), block("c", "gone")))
        )
        val after = manifest(
            title = "New",
            pages = listOf(listOf(block("a", "keep"), block("b", "after"), block("d", "fresh")))
        )
        val texts = listOf(
            block("a", "keep"), block("b", "before"), block("c", "gone"),
            block("b", "after"), block("d", "fresh")
        ).associate { it.hash to it.content }
        val comparison = HistoryCore.compare(before, after) { texts[it] }
        assertFalse(comparison.identical)
        val byId = comparison.changes.associateBy { it.blockId }
        assertEquals(HistoryCore.ChangeKind.CHANGED, byId["b"]!!.kind)
        assertEquals("before", byId["b"]!!.before)
        assertEquals("after", byId["b"]!!.after)
        assertEquals(HistoryCore.ChangeKind.REMOVED, byId["c"]!!.kind)
        assertEquals(HistoryCore.ChangeKind.ADDED, byId["d"]!!.kind)
        assertNull(byId["a"])
        assertTrue(HistoryCore.compare(before, before) { texts[it] }.identical)
    }

    @Test
    fun `history tables and settings round trip through backup v2`() {
        val blockSnapshot = block("a", "versioned words ".repeat(20))
        val stored = HistoryCore.compress(blockSnapshot.canonical())
        val manifestJson = manifest(pages = listOf(listOf(blockSnapshot))).encode()
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 34,
            tables = mapOf(
                "history_blobs" to listOf(
                    mapOf(
                        "hash" to BackupCell.text(blockSnapshot.hash),
                        "content" to BackupCell.blob(stored),
                        "size" to BackupCell.number(stored.size),
                        "rawSize" to BackupCell.number(blockSnapshot.canonical().size),
                        "createdAt" to BackupCell.number(123L)
                    )
                ),
                "history_versions" to listOf(
                    mapOf(
                        "id" to BackupCell.number(1L),
                        "ownerKind" to BackupCell.text("note"),
                        "ownerStableId" to BackupCell.text("doc-1"),
                        "createdAt" to BackupCell.number(123L),
                        "label" to BackupCell.text(""),
                        "pinned" to BackupCell.number(1),
                        "manifestJson" to BackupCell.text(manifestJson),
                        "manifestHash" to BackupCell.text(
                            HistoryCore.sha256Hex(manifestJson.toByteArray(Charsets.UTF_8))
                        ),
                        "sizeBytes" to BackupCell.number(999L)
                    )
                )
            ),
            preferences = mapOf(
                "history_enabled" to true,
                "history_interval_minutes" to 10,
                "history_max_versions" to 30,
                "history_max_bytes" to 25L * 1024 * 1024,
                "history_retention_days" to 90
            ),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
        assertEquals(data.preferences, decoded.preferences)
        // The restored blob still verifies against its content address.
        val restoredBlob = decoded.tables.getValue("history_blobs").single()
            .getValue("content").value as ByteArray
        val canonical = HistoryCore.decompress(restoredBlob)!!
        assertEquals(blockSnapshot.hash, HistoryCore.sha256Hex(canonical))
        val restoredManifest = HistoryCore.decodeManifest(
            decoded.tables.getValue("history_versions").single()
                .getValue("manifestJson").value as String
        )
        assertEquals(setOf(blockSnapshot.hash), restoredManifest!!.blobHashes)
    }

    @Test
    fun `line diff separates removed and added lines`() {
        val (removed, added) = HistoryCore.lineDiff(
            "one\ntwo\nthree", "one\nTWO\nthree\nfour"
        )
        assertEquals(listOf("two"), removed)
        assertEquals(listOf("TWO", "four"), added)
    }
}
