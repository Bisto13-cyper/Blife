package com.blife_os.bisto.ui.notes

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.blife_os.bisto.core.PdfLayout
import com.blife_os.bisto.core.PdfRowKind
import java.io.ByteArrayOutputStream

/**
 * A document as a PDF: every page, pictures included.
 *
 * Core's [PdfLayout.assemble] decides what each line is (title, heading, checklist, table,
 * image, attachment, page break); this drawer only styles and paginates those rows. Text is
 * wrapped to the sheet, headings are bold and larger, checklist boxes are drawn as glyphs,
 * tables stay monospaced so their columns line up, and a picture is decoded sampled and drawn
 * at page width — or named by its alt text when its file is gone, never silently skipped.
 */
object NotePdf {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 42f
    private const val MAX_IMAGE_HEIGHT = 340f

    /** All pages of a document, with images resolved against the app's own copies. */
    fun build(
        context: Context,
        title: String,
        pages: List<String>,
        mentionLabel: (com.blife_os.bisto.core.EntityRef) -> String? = { null }
    ): ByteArray {
        val usable = PAGE_WIDTH - MARGIN * 2
        val paints = Paints()
        val rows = mutableListOf<PdfLayout.Row>()
        PdfLayout.assemble(title, pages, mentionLabel).forEach { row ->
            when (row.kind) {
                PdfRowKind.PAGE_BREAK -> rows += row
                PdfRowKind.IMAGE -> {
                    val file = row.target?.let { NoteImages.resolve(context, it) }
                    val bitmap = file?.let { NoteImages.decodeSampled(it, 1024) }
                    if (bitmap != null && bitmap.width > 0) {
                        val height = (usable * bitmap.height / bitmap.width)
                            .coerceAtMost(MAX_IMAGE_HEIGHT)
                        rows += row.copy(height = height + 8f)
                    } else {
                        // Missing picture: its description is printed where it would have sat.
                        val label = row.text.ifBlank { row.target.orEmpty() }
                        rows += PdfLayout.Row(
                            "[image: $label]", PdfLayout.LINE_HEIGHT,
                            kind = PdfRowKind.TEXT
                        )
                    }
                }
                PdfRowKind.BLANK, PdfRowKind.DIVIDER -> rows += row
                else -> {
                    val paint = paints.forRow(row)
                    val prefix = when (row.kind) {
                        PdfRowKind.BULLET -> "•  "
                        PdfRowKind.CHECK -> if (row.checked) "☑  " else "☐  "
                        PdfRowKind.ATTACHMENT -> "📎  "
                        else -> ""
                    }
                    val indent = if (row.kind == PdfRowKind.QUOTE) 14f else 0f
                    val wrapped = PdfLayout.wrap(prefix + row.text, usable - indent) {
                        paint.measureText(it)
                    }
                    wrapped.forEach { line ->
                        rows += row.copy(text = line, height = row.height.coerceAtLeast(14f))
                    }
                }
            }
        }
        return draw(context, rows, paints)
    }

    /** One markdown text as a PDF, for callers that have no page list. */
    fun build(
        title: String,
        markdown: String,
        mentionLabel: (com.blife_os.bisto.core.EntityRef) -> String? = { null }
    ): ByteArray {
        val paints = Paints()
        val usable = PAGE_WIDTH - MARGIN * 2
        val rows = mutableListOf<PdfLayout.Row>()
        PdfLayout.assemble(title, listOf(markdown), mentionLabel).forEach { row ->
            if (row.kind == PdfRowKind.BLANK || row.kind == PdfRowKind.DIVIDER ||
                row.kind == PdfRowKind.PAGE_BREAK
            ) {
                rows += row
            } else {
                val paint = paints.forRow(row)
                PdfLayout.wrap(row.text, usable) { paint.measureText(it) }.forEach { line ->
                    rows += row.copy(text = line, height = row.height.coerceAtLeast(14f))
                }
            }
        }
        return draw(null, rows, paints)
    }

    private class Paints {
        val body = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 11f
        }
        val title = Paint(body).apply {
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val heading1 = Paint(body).apply {
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val heading2 = Paint(body).apply {
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val heading3 = Paint(body).apply {
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mono = Paint(body).apply {
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
        }
        val quote = Paint(body).apply {
            color = Color.DKGRAY
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val rule = Paint().apply {
            color = Color.GRAY
            strokeWidth = 0.8f
        }

        fun forRow(row: PdfLayout.Row): Paint = when (row.kind) {
            PdfRowKind.TITLE -> title
            PdfRowKind.HEADING -> when (row.level) {
                1 -> heading1
                2 -> heading2
                else -> heading3
            }
            PdfRowKind.TABLE -> mono
            PdfRowKind.QUOTE -> quote
            else -> if (row.monospace) mono else body
        }
    }

    private fun draw(
        context: Context?, rows: List<PdfLayout.Row>, paints: Paints
    ): ByteArray {
        val document = PdfDocument()
        val usable = PAGE_WIDTH - MARGIN * 2
        val room = PAGE_HEIGHT - MARGIN * 2

        // Hand rows out to sheets: a page break always starts a sheet, and no row is split.
        val sheets = mutableListOf<List<PdfLayout.Row>>()
        var sheet = mutableListOf<PdfLayout.Row>()
        var used = 0f
        rows.forEach { row ->
            when {
                row.kind == PdfRowKind.PAGE_BREAK -> {
                    sheets += sheet
                    sheet = mutableListOf()
                    used = 0f
                }
                used + row.height > room && sheet.isNotEmpty() -> {
                    sheets += sheet
                    sheet = mutableListOf(row)
                    used = row.height
                }
                else -> {
                    sheet += row
                    used += row.height
                }
            }
        }
        if (sheet.isNotEmpty() || sheets.isEmpty()) sheets += sheet

        sheets.forEachIndexed { sheetIndex, sheetRows ->
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, sheetIndex + 1)
                .create()
            val page = document.startPage(info)
            val canvas = page.canvas
            var y = MARGIN
            sheetRows.forEach { row ->
                when (row.kind) {
                    PdfRowKind.DIVIDER -> {
                        val mid = y + row.height / 2f
                        canvas.drawLine(MARGIN, mid, MARGIN + usable, mid, paints.rule)
                    }
                    PdfRowKind.IMAGE -> {
                        val bitmap = if (context != null && row.target != null) {
                            NoteImages.resolve(context, row.target!!)
                                ?.let { NoteImages.decodeSampled(it, 1024) }
                        } else {
                            null
                        }
                        if (bitmap != null) {
                            val height = (row.height - 8f).coerceAtLeast(20f)
                            val width = (height * bitmap.width / bitmap.height)
                                .coerceAtMost(usable)
                            val left = MARGIN + (usable - width) / 2f
                            canvas.drawBitmap(
                                bitmap, null,
                                RectF(left, y + 4f, left + width, y + 4f + height), paints.body
                            )
                        }
                    }
                    PdfRowKind.BLANK, PdfRowKind.PAGE_BREAK -> Unit
                    else -> {
                        if (row.text.isNotEmpty()) {
                            val paint = paints.forRow(row)
                            val indent = if (row.kind == PdfRowKind.QUOTE) 14f else 0f
                            canvas.drawText(
                                row.text, MARGIN + indent,
                                y + paint.textSize, paint
                            )
                        }
                    }
                }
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
