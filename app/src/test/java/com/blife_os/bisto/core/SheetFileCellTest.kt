package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** File cells: stored copy + original name, export/import honesty. */
class SheetFileCellTest {

    private val fileCell = TypedCell(
        CellType.FILE, "attachments/uuid-report.pdf", "report.pdf"
    )

    private fun payload(
        assets: List<BcsvAsset> = emptyList()
    ) = SheetPayload(
        title = "Docs",
        type = SheetType.SIMPLE,
        columns = listOf(
            SheetColumn("Name"),
            SheetColumn("File", type = CellType.FILE)
        ),
        bands = emptyList(),
        restrictScores = false,
        rows = listOf(listOf("Report", "report.pdf")),
        typedRows = listOf(listOf(TypedCell.text("Report"), fileCell)),
        assets = assets
    )

    @Test
    fun displayShowsNameNeverStoredPath() {
        assertEquals("report.pdf", SheetTypes.display(fileCell))
        assertEquals(
            "uuid-report.pdf",
            SheetTypes.display(fileCell.copy(label = ""))
        )
        assertNull(SheetTypes.numeric(fileCell))
    }

    @Test
    fun parseKeepsStoredPathAndLabel() {
        val column = SheetColumn("File", type = CellType.FILE)
        val parsed = SheetTypes.parse(
            column, "attachments/uuid-report.pdf", "report.pdf"
        )
        val cell = (parsed as SheetTypes.Parsed.Ok).cell
        assertEquals(CellType.FILE, cell.type)
        assertEquals("attachments/uuid-report.pdf", cell.value)
        assertEquals("report.pdf", cell.label)
    }

    @Test
    fun attachmentsAreSafeAssetPaths() {
        assertTrue(
            SheetExchange.isSafeAssetPath("attachments/uuid-report.pdf")
        )
        assertFalse(SheetExchange.isSafeAssetPath("attachments/../x.pdf"))
        assertFalse(SheetExchange.isSafeAssetPath("/attachments/x.pdf"))
        assertFalse(SheetExchange.isSafeAssetPath("files/x.pdf"))
    }

    @Test
    fun csvWarnsFileItselfIsNotCarried() {
        val warnings = SheetExchange.exportWarnings(
            payload(), SheetExchange.Kind.CSV
        )
        assertTrue(warnings.any { it.contains("File cells") })
        assertTrue(SheetExchange.toCsv(payload()).contains("report.pdf"))
        assertFalse(
            SheetExchange.toCsv(payload()).contains("attachments/")
        )
    }

    @Test
    fun bcsvWarnsWhenFileNotEmbeddedAndNotWhenItIs() {
        val missing = SheetExchange.exportWarnings(
            payload(), SheetExchange.Kind.BCSV
        )
        assertTrue(missing.any { it.contains("file cell") })
        val embedded = SheetExchange.exportWarnings(
            payload(
                assets = listOf(
                    BcsvAsset(
                        path = "attachments/uuid-report.pdf",
                        bytes = byteArrayOf(1, 2, 3),
                        mime = "application/pdf"
                    )
                )
            ),
            SheetExchange.Kind.BCSV
        )
        assertFalse(embedded.any { it.contains("file cell") })
    }

    @Test
    fun importRemapsFileAssetsIntoAttachments() {
        val bytes = "pdf-bytes".toByteArray()
        val remapped = SheetImport.remapAssets(
            payload(
                assets = listOf(
                    BcsvAsset(
                        path = "attachments/uuid-report.pdf",
                        bytes = bytes,
                        mime = "application/pdf"
                    )
                )
            )
        )
        val hash = SheetExchange.sha256Hex(bytes)
        assertEquals(
            "attachments/$hash.pdf", remapped.assets.single().path
        )
        val cell = remapped.typedRows.single()[1]
        assertEquals("attachments/$hash.pdf", cell.value)
        assertEquals("report.pdf", cell.label)
    }
}
