package com.blife_os.bisto.ui.notes

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.blife_os.bisto.core.PdfLayout
import com.blife_os.bisto.core.RichText
import java.io.ByteArrayOutputStream

/**
 * A note as a PDF.
 *
 * The note is read through the same renderer the editor uses, so what lands on the sheet is what he
 * sees: markers gone, a closed toggle's body not printed, a table drawn in a monospaced face so its
 * columns line up. Lines are wrapped and pages are filled by [PdfLayout], which never splits a line
 * and never lets one run past the bottom of the sheet.
 */
object NotePdf {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 42f
    private const val LINE_HEIGHT = 15f

    fun build(title: String, markdown: String): ByteArray {
        val document = PdfDocument()
        val body = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 11f
        }
        val heading = Paint(body).apply {
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val mono = Paint(body).apply {
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
        }
        val usable = PAGE_WIDTH - MARGIN * 2
        val firstPageRoom = PAGE_HEIGHT - MARGIN * 2 - 34f
        val laterPageRoom = PAGE_HEIGHT - MARGIN * 2

        val rows = mutableListOf<PdfLayout.Row>()
        RichText.render(markdown).text.split("\n").forEach { line ->
            val isTable = line.trimStart().startsWith("|")
            val paint = if (isTable) mono else body
            if (line.isBlank()) {
                rows += PdfLayout.Row("", LINE_HEIGHT)
                return@forEach
            }
            PdfLayout.wrap(line, usable) { text -> paint.measureText(text) }.forEach { wrapped ->
                rows += PdfLayout.Row(wrapped, LINE_HEIGHT, isTable)
            }
        }

        // The title takes room on the first page only, so a long note does not lose a line to it.
        val pages = mutableListOf<List<PdfLayout.Row>>()
        var index = 0
        var room = firstPageRoom
        while (index < rows.size) {
            var used = 0f
            val page = mutableListOf<PdfLayout.Row>()
            while (index < rows.size && used + rows[index].height <= room) {
                page += rows[index]
                used += rows[index].height
                index++
            }
            pages += page
            room = laterPageRoom
            if (page.isEmpty()) break
        }
        if (pages.isEmpty()) pages.add(emptyList())

        pages.forEachIndexed { pageIndex, pageRows ->
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            val page = document.startPage(info)
            val canvas = page.canvas
            var y = MARGIN
            if (pageIndex == 0) {
                canvas.drawText(title.ifBlank { " " }, MARGIN, y + 12f, heading)
                y += 34f
            }
            pageRows.forEach { row ->
                val paint = if (row.monospace) mono else body
                if (row.text.isNotEmpty()) canvas.drawText(row.text, MARGIN, y + 11f, paint)
                y += row.height
            }
            document.finishPage(page)
        }

        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }
}
