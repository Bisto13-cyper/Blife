package com.blife_os.bisto.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The BLR file has to survive a round trip, carry its pictures, and refuse a damaged file. */
class BlrTest {

    private fun sample(progress: Boolean = true) = Blr.File(
        withProgress = progress,
        blueprint = Blr.Blueprint(
            name = "Learn to draw",
            tag = "2027",
            note = "a note",
            workMode = false,
            outerColor = 0xFF1E2230,
            innerColor = 0xFFF7F7FA,
            innerImage = "inner.png",
            blocks = listOf(
                Blr.Block(localId = 1L, kind = "BLOCK", title = "Start", position = 0),
                Blr.Block(
                    localId = 2L, kind = "NOTE", title = "Idea", size = "SMALL",
                    xPercent = 0.25, yPercent = 0.5, imageName = "level.png", position = 1
                )
            ),
            items = listOf(
                Blr.Item(
                    localId = 10L, blockLocalId = 1L, title = "Buy a pencil",
                    kind = "TODO", done = true, doneAt = 1_700_000_000_000L, position = 0
                ),
                Blr.Item(
                    localId = 11L, blockLocalId = 1L, title = "Draw 10 faces",
                    kind = "REQUIRED", target = 10.0, current = 4.0, confirmed = false, position = 1
                ),
                Blr.Item(
                    localId = 12L, blockLocalId = 2L, title = "Table", kind = "SHEET",
                    sheetLocalId = 100L, body = "words", position = 0
                )
            ),
            edges = listOf(Blr.Edge(1L, 2L, "STRAIGHT", "AND")),
            sheets = listOf(Blr.Sheet(100L, "Faces", "[\"Day\",\"Count\"]")),
            rows = listOf(Blr.SheetRow(100L, 0, "[\"Mon\",\"3\"]")),
            assets = mapOf(
                "inner.png" to byteArrayOf(1, 2, 3, 4),
                "level.png" to byteArrayOf(9, 8, 7)
            )
        )
    )

    @Test
    fun `a file survives the round trip`() {
        val result = Blr.decode(Blr.encode(sample()))
        assertTrue(result.ok)
        val file = result.file!!
        assertTrue(file.withProgress)
        val blueprint = file.blueprint
        assertEquals("Learn to draw", blueprint.name)
        assertEquals(0xFF1E2230, blueprint.outerColor)
        assertEquals(0xFFF7F7FA, blueprint.innerColor)
        assertEquals("inner.png", blueprint.innerImage)
        assertEquals(2, blueprint.blocks.size)
        assertEquals(3, blueprint.items.size)
        assertEquals(1, blueprint.edges.size)
        assertEquals(1, blueprint.sheets.size)
        assertEquals(1, blueprint.rows.size)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), blueprint.assets["inner.png"])
        assertArrayEquals(byteArrayOf(9, 8, 7), blueprint.assets["level.png"])
    }

    @Test
    fun `the file starts with the magic bytes and a version`() {
        val bytes = Blr.encode(sample())
        assertTrue(Blr.looksLikeBlr(bytes))
        assertEquals('B'.code.toByte(), bytes[0])
        assertEquals(Blr.FORMAT_VERSION, bytes[4].toInt())
    }

    @Test
    fun `progress is left out when the file is a blueprint only`() {
        val result = Blr.decode(Blr.encode(sample(progress = false)))
        assertTrue(result.ok)
        val file = result.file!!
        assertFalse(file.withProgress)
        val first = file.blueprint.items.first()
        assertFalse(first.done)
        assertNull(first.doneAt)
        assertEquals(0.0, first.current, 0.001)
        // What is not progress is still there: the target and the titles survive.
        assertEquals(10.0, file.blueprint.items[1].target, 0.001)
        assertEquals("Draw 10 faces", file.blueprint.items[1].title)
    }

    @Test
    fun `a picture is carried inside the file, not pointed at`() {
        val blueprint = Blr.decode(Blr.encode(sample())).file!!.blueprint
        // The names in the roadmap resolve inside the archive itself.
        assertTrue(blueprint.assets.containsKey(blueprint.innerImage))
        blueprint.blocks.mapNotNull { it.imageName }.forEach { name ->
            assertTrue("missing asset $name", blueprint.assets.containsKey(name))
        }
    }

    @Test
    fun `something that is not a BLR file is refused`() {
        val result = Blr.decode("{\"name\":\"a roadmap\"}".toByteArray())
        assertFalse(result.ok)
        assertTrue(result.error is Blr.Error.NotBlr)
    }

    @Test
    fun `a newer version is refused by name`() {
        val bytes = Blr.encode(sample())
        bytes[4] = 9
        val result = Blr.decode(bytes)
        assertFalse(result.ok)
        assertTrue(result.error is Blr.Error.UnsupportedVersion)
    }

    @Test
    fun `a damaged byte is caught by the checksum`() {
        val bytes = Blr.encode(sample())
        // Flip a byte in the middle of the payload: the file still looks like BLR, but it is not.
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 0xFF).toByte()
        val result = Blr.decode(bytes)
        assertFalse(result.ok)
        assertTrue(result.error is Blr.Error.Corrupt)
    }

    @Test
    fun `a truncated file is refused instead of half read`() {
        val bytes = Blr.encode(sample())
        val result = Blr.decode(bytes.copyOfRange(0, bytes.size - 6))
        assertFalse(result.ok)
    }

    @Test
    fun `a roadmap with no name is refused`() {
        val empty = Blr.File(true, Blr.Blueprint(name = ""))
        val result = Blr.decode(Blr.encode(empty))
        assertFalse(result.ok)
    }
}
