package com.blife_os.bisto.core

/**
 * Merged table cells: the span model behind the grid.
 *
 * The stored table stays plain pipe Markdown — every row keeps every
 * cell, including the cells a merge covers, so nothing is ever deleted
 * by merging and unmerging brings the covered words back exactly as
 * they were. The spans themselves are layout, like column widths and
 * table colours, and live in the block's data field:
 *
 *     tableMerge=0.0.1.2;2.1.2.1
 *
 * one `row.column.rowSpan.columnSpan` per merged region, `;`-joined.
 * Backup carries the data field as it already carries widths/colours;
 * Markdown export embeds the spans in the same `blife:table-style`
 * comment as the colours (see MarkdownFile) and import restores them,
 * while other tools see the plain pipe table underneath. A table with
 * no `tableMerge` key — every table written before this existed —
 * parses to no spans and renders exactly as before.
 *
 * Everything here is pure and defensive: malformed, out-of-bounds or
 * overlapping spans are dropped or clamped by [sanitise], never
 * trusted, so a hand-edited or future-version data field can at worst
 * lose a merge, never break the document.
 */

/** One merged region, anchored at its top-left cell. */
data class CellSpan(
    val row: Int,
    val column: Int,
    val rowSpan: Int,
    val columnSpan: Int
) {
    val bottom: Int get() = row + rowSpan - 1
    val right: Int get() = column + columnSpan - 1

    /** A span of one cell merges nothing and is never stored. */
    val isMerged: Boolean get() = rowSpan > 1 || columnSpan > 1

    fun contains(row: Int, column: Int): Boolean =
        row in this.row..bottom && column in this.column..right

    fun isAnchor(row: Int, column: Int): Boolean =
        row == this.row && column == this.column

    fun overlaps(other: CellSpan): Boolean =
        row <= other.bottom && other.row <= bottom &&
            column <= other.right && other.column <= right
}

object TableMerge {

    const val KEY = "tableMerge"

    /** The spans stored in a block's data, raw (call [sanitise] with
     *  the table's real size before drawing or editing). */
    fun parse(data: String): List<CellSpan> {
        val value = data.split(",")
            .firstOrNull { it.startsWith("$KEY=") }
            ?.removePrefix("$KEY=")
            ?: return emptyList()
        return value.split(";").mapNotNull { part ->
            val numbers = part.split(".").map { it.toIntOrNull() }
            if (numbers.size != 4 || numbers.any { it == null }) {
                null
            } else {
                CellSpan(numbers[0]!!, numbers[1]!!, numbers[2]!!, numbers[3]!!)
            }
        }
    }

    /** [data] with the spans set, every other part (widths, colours)
     *  kept. No spans removes the key, so an unmerged table's data is
     *  byte-identical to one that never merged. */
    fun encode(data: String, spans: List<CellSpan>): String {
        val kept = data.split(",").filter {
            it.isNotEmpty() && !it.startsWith("$KEY=")
        }
        val merged = spans.filter { it.isMerged }
            .sortedWith(compareBy({ it.row }, { it.column }))
        val parts = if (merged.isEmpty()) {
            kept
        } else {
            kept + (KEY + "=" + merged.joinToString(";") {
                "${it.row}.${it.column}.${it.rowSpan}.${it.columnSpan}"
            })
        }
        return parts.joinToString(",")
    }

    /**
     * Spans that are safe to draw on a [rows] × [columns] table:
     * anchors inside the table, spans clamped to its edges, 1×1 spans
     * dropped, and overlaps resolved first-wins in reading order (the
     * stored order our own encoder writes). A span that clamping
     * shrinks to one cell is dropped too.
     */
    fun sanitise(
        spans: List<CellSpan>,
        rows: Int,
        columns: Int
    ): List<CellSpan> {
        if (rows <= 0 || columns <= 0) return emptyList()
        val kept = mutableListOf<CellSpan>()
        val ordered = spans.sortedWith(compareBy({ it.row }, { it.column }))
        for (span in ordered) {
            if (span.row !in 0 until rows || span.column !in 0 until columns) {
                continue
            }
            if (span.rowSpan < 1 || span.columnSpan < 1) continue
            val clamped = span.copy(
                rowSpan = minOf(span.rowSpan, rows - span.row),
                columnSpan = minOf(span.columnSpan, columns - span.column)
            )
            if (!clamped.isMerged) continue
            if (kept.any { it.overlaps(clamped) }) continue
            kept += clamped
        }
        return kept
    }

    /** The span anchored exactly at this cell, if any. */
    fun anchorAt(spans: List<CellSpan>, row: Int, column: Int): CellSpan? =
        spans.firstOrNull { it.isAnchor(row, column) }

    /** The span covering this cell (its anchor included), if any. */
    fun covering(spans: List<CellSpan>, row: Int, column: Int): CellSpan? =
        spans.firstOrNull { it.contains(row, column) }

    /** True when the cell is hidden under another cell's merge. */
    fun isCovered(spans: List<CellSpan>, row: Int, column: Int): Boolean =
        covering(spans, row, column)?.let { !it.isAnchor(row, column) } == true

    /**
     * Merge the cell at ([row], [column]) — or the region it already
     * anchors — one column to the right. Refused (null) when there is
     * no column to the right or any cell being absorbed belongs to a
     * different merged region: merges never steal half of another
     * region, so the model can never overlap.
     */
    fun mergeRight(
        spans: List<CellSpan>,
        row: Int,
        column: Int,
        rows: Int,
        columns: Int
    ): List<CellSpan>? {
        val clean = sanitise(spans, rows, columns)
        val anchor = covering(clean, row, column) ?: CellSpan(row, column, 1, 1)
        if (anchor.row !in 0 until rows || anchor.column !in 0 until columns) {
            return null
        }
        val newColumn = anchor.right + 1
        if (newColumn >= columns) return null
        val blocked = (anchor.row..anchor.bottom).any { r ->
            covering(clean, r, newColumn)?.let { it != anchor } == true
        }
        if (blocked) return null
        val grown = anchor.copy(columnSpan = anchor.columnSpan + 1)
        return sanitise(clean.filter { it != anchor } + grown, rows, columns)
    }

    /** Merge one row down; the same refusal rules as [mergeRight]. */
    fun mergeDown(
        spans: List<CellSpan>,
        row: Int,
        column: Int,
        rows: Int,
        columns: Int
    ): List<CellSpan>? {
        val clean = sanitise(spans, rows, columns)
        val anchor = covering(clean, row, column) ?: CellSpan(row, column, 1, 1)
        if (anchor.row !in 0 until rows || anchor.column !in 0 until columns) {
            return null
        }
        val newRow = anchor.bottom + 1
        if (newRow >= rows) return null
        val blocked = (anchor.column..anchor.right).any { c ->
            covering(clean, newRow, c)?.let { it != anchor } == true
        }
        if (blocked) return null
        val grown = anchor.copy(rowSpan = anchor.rowSpan + 1)
        return sanitise(clean.filter { it != anchor } + grown, rows, columns)
    }

    fun canMergeRight(
        spans: List<CellSpan>, row: Int, column: Int, rows: Int, columns: Int
    ): Boolean = mergeRight(spans, row, column, rows, columns) != null

    fun canMergeDown(
        spans: List<CellSpan>, row: Int, column: Int, rows: Int, columns: Int
    ): Boolean = mergeDown(spans, row, column, rows, columns) != null

    /**
     * Split the merged region covering ([row], [column]) back into
     * single cells. The covered cells' stored words reappear; nothing
     * was deleted when they were covered. Null when the cell is not
     * part of any merge.
     */
    fun unmerge(
        spans: List<CellSpan>,
        row: Int,
        column: Int,
        rows: Int,
        columns: Int
    ): List<CellSpan>? {
        val clean = sanitise(spans, rows, columns)
        val anchor = covering(clean, row, column) ?: return null
        return clean.filter { it != anchor }
    }

    // ---------- structure changes keep spans pointing at their cells ----------

    /**
     * Spans after a row is inserted at [insertedAt]: regions below
     * shift down, a region the new row lands inside grows to cover
     * it, a region ending exactly above it is untouched.
     */
    fun afterAddRow(spans: List<CellSpan>, insertedAt: Int): List<CellSpan> =
        spans.map { span ->
            when {
                insertedAt <= span.row -> span.copy(row = span.row + 1)
                insertedAt <= span.bottom ->
                    span.copy(rowSpan = span.rowSpan + 1)
                else -> span
            }
        }.filter { it.isMerged }

    /**
     * Spans after row [removed] is deleted: regions below shift up, a
     * region losing a row shrinks (deleting the anchor row makes the
     * row that slides up the new anchor — its words are what the
     * region then shows, as the deleted row's words are gone with
     * the row), and a region shrunk to one cell stops being a merge.
     */
    fun afterRemoveRow(spans: List<CellSpan>, removed: Int): List<CellSpan> =
        spans.map { span ->
            when {
                removed < span.row -> span.copy(row = span.row - 1)
                removed <= span.bottom ->
                    span.copy(rowSpan = span.rowSpan - 1)
                else -> span
            }
        }.filter { it.rowSpan >= 1 && it.isMerged }

    /** Spans after a column is inserted at [insertedAt]. */
    fun afterAddColumn(spans: List<CellSpan>, insertedAt: Int): List<CellSpan> =
        spans.map { span ->
            when {
                insertedAt <= span.column -> span.copy(column = span.column + 1)
                insertedAt <= span.right ->
                    span.copy(columnSpan = span.columnSpan + 1)
                else -> span
            }
        }.filter { it.isMerged }

    /** Spans after column [removed] is deleted. */
    fun afterRemoveColumn(spans: List<CellSpan>, removed: Int): List<CellSpan> =
        spans.map { span ->
            when {
                removed < span.column -> span.copy(column = span.column - 1)
                removed <= span.right ->
                    span.copy(columnSpan = span.columnSpan - 1)
                else -> span
            }
        }.filter { it.columnSpan >= 1 && it.isMerged }

    /**
     * Where the keyboard's Next/Previous goes from ([row], [column]),
     * skipping cells hidden under a merge and wrapping like
     * [Tables.nextCell] / [Tables.previousCell]. A table whose every
     * other cell is covered stays where it is.
     */
    fun nextVisibleCell(
        spans: List<CellSpan>,
        rows: Int,
        columns: Int,
        row: Int,
        column: Int,
        forward: Boolean
    ): Pair<Int, Int> {
        if (rows <= 0 || columns <= 0) return 0 to 0
        val total = rows * columns
        val start = row.coerceIn(0, rows - 1) * columns +
            column.coerceIn(0, columns - 1)
        for (step in 1..total) {
            val index = if (forward) {
                (start + step) % total
            } else {
                ((start - step) % total + total) % total
            }
            val r = index / columns
            val c = index % columns
            if (!isCovered(spans, r, c)) return r to c
        }
        return row to column
    }
}
