package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Backup v2: the whole snapshot round-trips, v1 still reads, and bad files are refused. */
class BackupFormatTest {

    private fun sample(): BackupData = BackupData(
        exportedAt = 1_735_689_600_000L,
        schemaVersion = 29,
        tables = mapOf(
            "notes" to listOf(
                mapOf(
                    "id" to BackupCell.number(3L),
                    "title" to BackupCell.text("a \"quoted\" title\nwith lines"),
                    "pinned" to BackupCell.number(1),
                    "coverUri" to BackupCell.NULL_CELL,
                    "fontSp" to BackupCell.number(16.5)
                ),
                mapOf(
                    "id" to BackupCell.number(4L),
                    "title" to BackupCell.text("second"),
                    "pinned" to BackupCell.boolean(false),
                    "coverUri" to BackupCell.text("images/cover.jpg"),
                    "fontSp" to BackupCell.number(0)
                )
            ),
            "document_groups" to listOf(
                mapOf(
                    "id" to BackupCell.number(1L),
                    "ownerKind" to BackupCell.text("note"),
                    "name" to BackupCell.text("Study")
                )
            ),
            "vault_entries" to listOf(
                mapOf(
                    "id" to BackupCell.number(1L),
                    "cipher" to BackupCell.blob(byteArrayOf(0, 1, 2, -1, 127, -128))
                )
            ),
            "empty_table" to emptyList()
        ),
        preferences = mapOf(
            "page_swipe_enabled" to true,
            "profile_name" to "Bisto",
            "one_thing_task_id" to 42L,
            "theme_latitude" to 30.04f,
            "some_count" to 7,
            "some_set" to setOf("b", "a")
        ),
        assets = listOf(
            BackupAsset("images/cover.jpg", byteArrayOf(9, 8, 7, 0, -1)),
            BackupAsset("attachments/nested/file.pdf", byteArrayOf(1, 2, 3))
        )
    )

    @Test
    fun `v2 round-trips every cell type, preferences and assets`() {
        val encoded = BackupFormat.encode(sample())
        val decoded = BackupFormat.decode(encoded)

        assertEquals(1_735_689_600_000L, decoded.exportedAt)
        assertEquals(29, decoded.schemaVersion)
        assertEquals(sample().tables, decoded.tables)
        assertEquals(sample().preferences, decoded.preferences)
        // Assets are written sorted by path, so the file is deterministic.
        assertEquals(sample().assets.sortedBy { it.path }, decoded.assets)
        // Re-encoding the decoded snapshot gives the same file, byte for byte.
        assertEquals(encoded, BackupFormat.encode(decoded))
    }

    @Test
    fun `blob cells survive as bytes, not text`() {
        val decoded = BackupFormat.decode(BackupFormat.encode(sample()))
        val cipher = decoded.tables.getValue("vault_entries").single().getValue("cipher")
        assertEquals(BackupCell.BLOB, cipher.type)
        assertTrue(byteArrayOf(0, 1, 2, -1, 127, -128).contentEquals(cipher.value as ByteArray))
    }

    @Test
    fun `preview counts rows per table, assets and preferences`() {
        val preview = BackupFormat.preview(
            BackupFormat.encode(sample()),
            knownTables = setOf("notes", "document_groups", "vault_entries", "empty_table")
        )
        assertFalse(preview.legacy)
        assertEquals(2, preview.version)
        assertEquals(29, preview.schemaVersion)
        assertEquals(2, preview.tableCounts["notes"])
        assertEquals(1, preview.tableCounts["document_groups"])
        assertEquals(0, preview.tableCounts["empty_table"])
        assertEquals(4, preview.totalRows)
        assertEquals(2, preview.assetCount)
        assertEquals(8L, preview.assetBytes)
        assertEquals(6, preview.preferenceCount)
        assertTrue(preview.unknownTables.isEmpty())
        assertTrue(preview.warnings.isEmpty())
    }

    @Test
    fun `unknown tables are flagged in the preview, not rejected`() {
        val preview = BackupFormat.preview(
            BackupFormat.encode(sample()),
            knownTables = setOf("notes")
        )
        assertEquals(
            listOf("document_groups", "empty_table", "vault_entries"),
            preview.unknownTables
        )
        assertTrue(preview.warnings.single().contains("vault_entries"))
    }

    @Test
    fun `v1 files decode as a legacy payload with a preview`() {
        val v1 = """
            {"app":"Blife","version":1,
             "tasks":[{"title":"one"}],
             "notes":[{"title":"n","body":"b"},{"title":"n2","body":"b2"}],
             "quickNotes":[],"achievements":[{"title":"a"}]}
        """.trimIndent()
        val decoded = BackupFormat.decodeAny(v1)
        assertTrue(decoded is DecodedBackup.V1)
        assertTrue(decoded.preview.legacy)
        assertEquals(1, decoded.preview.version)
        assertEquals(2, decoded.preview.tableCounts["notes"])
        assertEquals(4, decoded.preview.totalRows)
        assertTrue(decoded.preview.warnings.single().contains("version 1"))
        // The strict v2 decoder refuses it by name instead of half-reading it.
        assertThrows(BackupException::class.java) { BackupFormat.decode(v1) }
    }

    @Test
    fun `malformed, wrong-app and future backups are rejected`() {
        assertThrows(BackupException::class.java) { BackupFormat.decodeAny("not json") }
        assertThrows(BackupException::class.java) { BackupFormat.decodeAny("""{"app":"Blife"}""") }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny("""{"app":"Other","version":2,"tables":{}}""")
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny("""{"app":"Blife","version":3,"tables":{}}""")
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny("""{"app":"Blife","version":0,"tables":{}}""")
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny("""{"app":"Blife","version":2}""")
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny(
                """{"app":"Blife","version":2,"tables":{"notes":[{"id":{"t":"x","v":1}}]}}"""
            )
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny(
                """{"app":"Blife","version":2,"tables":{"notes":[{"id":{"t":"n","v":"three"}}]}}"""
            )
        }
    }

    @Test
    fun `unsafe asset paths are rejected on decode and encode`() {
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny(
                """{"app":"Blife","version":2,"tables":{},
                    "assets":[{"path":"../secret","base64":"AA=="}]}"""
            )
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny(
                """{"app":"Blife","version":2,"tables":{},
                    "assets":[{"path":"images/../../secret","base64":"AA=="}]}"""
            )
        }
        assertThrows(BackupException::class.java) {
            BackupFormat.encode(sample().copy(assets = listOf(BackupAsset("/etc/passwd", byteArrayOf(1)))))
        }
    }

    @Test
    fun `oversize backups are rejected before parsing and on encode`() {
        // Boundary-test the gate itself: allocating a cap-sized string here
        // OOMs the 320 MB CI test heap (Kotlin repeat builds a UTF-16 char[]
        // first), which is exactly the failure this guards against regressing.
        assertFalse(BackupFormat.textTooLarge(BackupFormat.MAX_TEXT_CHARS))
        assertTrue(BackupFormat.textTooLarge(BackupFormat.MAX_TEXT_CHARS + 1))

        val tooManyRows = sample().copy(
            tables = mapOf("notes" to List(BackupFormat.MAX_ROWS_PER_TABLE + 1) { emptyMap() })
        )
        assertThrows(BackupException::class.java) { BackupFormat.encode(tooManyRows) }

        val tooManyAssets = sample().copy(
            assets = List(BackupFormat.MAX_ASSETS + 1) { BackupAsset("images/$it.jpg", byteArrayOf(1)) }
        )
        assertThrows(BackupException::class.java) { BackupFormat.encode(tooManyAssets) }
    }

    @Test
    fun `bad base64 is rejected`() {
        assertThrows(BackupException::class.java) {
            BackupFormat.decodeAny(
                """{"app":"Blife","version":2,"tables":{},
                    "assets":[{"path":"images/a.jpg","base64":"!!!not-base64!!!"}]}"""
            )
        }
    }
}
