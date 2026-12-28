package com.blife_os.bisto.core

/**
 * Tables, edited as tables rather than as rows of bars.
 *
 * A table is still plain Markdown in the page - `| a | b |` lines with a `---` line under the
 * header - so it saves, exports and reloads as text and nothing about it is special-cased in
 * storage. This object is the model behind the table sheet: it reads the block around the caret,
 * lets a row or a column be added or taken away, and writes the block back padded so the columns
 * line up and the file stays readable.
 *
 * Two rules keep a broken table from swallowing the rest of the page: every rebuilt block is
 * padded to a rectangle and always carries its `---` line, and a bar typed inside a cell is
 * escaped so it can never open a new column.
 */
object Tables {

    /** Column alignment as stored in the separator line (`:---`, `:---:`, `---:`). */
    enum class ColumnAlign { DEFAULT, LEFT, CENTER, RIGHT }

    /** A table in the page, as lines of cells. */
    data class Table(
        val startLine: Int,
        val endLine: Int,
        /** One entry per line: the header first, the `---` line at [separatorIndex]. */
        val lines: List<List<String>>,
        val separatorIndex: Int,
        /** Per-column alignment read from the separator; DEFAULT when it says nothing. */
        val alignments: List<ColumnAlign> = emptyList()
    ) {
        fun alignment(column: Int): ColumnAlign =
            alignments.getOrNull(column) ?: ColumnAlign.DEFAULT

        val columns: Int get() = lines.maxOfOrNull { it.size } ?: 0

        /** Editable rows: the header counts, the `---` line does not. */
        val rowCount: Int get() = if (separatorIndex < 0) lines.size else lines.size - 1

        fun cell(row: Int, column: Int): String = lines.getOrNull(lineOfRow(row))?.getOrNull(column).orEmpty()

        /** Which entry of [lines] draws this editable row. */
        fun lineOfRow(row: Int): Int =
            if (separatorIndex >= 0 && row >= separatorIndex) row + 1 else row
    }

    // ---------- reading ----------

    private fun isTableLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 3 || !trimmed.startsWith("|") || !trimmed.endsWith("|")) return false
        return cellsOf(trimmed).size >= 1
    }

    private fun isSeparator(cells: List<String>): Boolean =
        cells.isNotEmpty() && cells.all { cell ->
            val trimmed = cell.trim()
            trimmed.isNotEmpty() && trimmed.all { it == '-' || it == ':' } && trimmed.count { it == '-' } >= 1
        }

    private fun alignmentOf(cell: String): ColumnAlign {
        val trimmed = cell.trim()
        val left = trimmed.startsWith(":")
        val right = trimmed.endsWith(":") && trimmed.length > 1
        return when {
            left && right -> ColumnAlign.CENTER
            left -> ColumnAlign.LEFT
            right -> ColumnAlign.RIGHT
            else -> ColumnAlign.DEFAULT
        }
    }

    private fun separatorCell(align: ColumnAlign, width: Int): String {
        val w = width.coerceAtLeast(3)
        return when (align) {
            ColumnAlign.DEFAULT -> "-".repeat(w)
            ColumnAlign.LEFT -> ":" + "-".repeat(w - 1)
            ColumnAlign.CENTER -> ":" + "-".repeat(w - 2) + ":"
            ColumnAlign.RIGHT -> "-".repeat(w - 1) + ":"
        }
    }

    /** The cells of one line, with `\|` read back as a bar inside the cell. */
    fun cellsOf(line: String): List<String> {
        val trimmed = line.trim().removePrefix("|").removeSuffix("|")
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < trimmed.length) {
            val ch = trimmed[index]
            when {
                ch == '\\' && index + 1 < trimmed.length && trimmed[index + 1] == '|' -> {
                    current.append('|')
                    index += 2
                }
                ch == '|' -> {
                    cells += current.toString().trim()
                    current.clear()
                    index++
                }
                else -> {
                    current.append(ch)
                    index++
                }
            }
        }
        cells += current.toString().trim()
        return cells
    }

    /** Every table in the page, in order. */
    fun tables(text: String): List<Table> {
        val all = text.split("\n")
        val found = mutableListOf<Table>()
        var index = 0
        while (index < all.size) {
            if (!isTableLine(all[index])) {
                index++
                continue
            }
            val start = index
            var end = index
            while (end + 1 < all.size && isTableLine(all[end + 1])) end++
            val rows = (start..end).map { cellsOf(all[it]) }
            val separator = rows.indexOfFirst { isSeparator(it) }
            val alignments = if (separator >= 0) {
                rows[separator].map { alignmentOf(it) }
            } else {
                emptyList()
            }
            found += Table(start, end, rows, separator, alignments)
            index = end + 1
        }
        return found
    }

    /** The table the caret is inside, if any. */
    fun tableAt(text: String, offset: Int): Table? {
        val line = Toggles.lineOfOffset(text, offset)
        return tables(text).firstOrNull { line in it.startLine..it.endLine }
    }

    // ---------- writing ----------

    /**
     * A cell's model text: one line, trimmed. Bars stay raw in the model and are
     * escaped exactly once, in [build], when the table is written back — escaping
     * here as well double-escaped the edited cell, and not escaping in [build]
     * split every *other* cell containing a bar into two columns on re-read.
     */
    fun sanitise(value: String): String =
        value.replace("\r", " ").replace("\n", " ").trim()

    /** A cell as stored: a bar inside it is escaped so it opens no new column. */
    private fun escapeCell(value: String): String = value.replace("|", "\\|")

    private class Built(val lines: List<String>, val cellStarts: List<List<Int>>)

    private fun pad(cells: List<String>, columns: Int): List<String> =
        List(columns) { index -> cells.getOrNull(index).orEmpty() }

    /** Draws the table as aligned Markdown, and remembers where each cell's text starts. */
    private fun build(
        lines: List<List<String>>,
        separatorIndex: Int,
        columns: Int,
        alignments: List<ColumnAlign> = emptyList()
    ): Built {
        val padded = lines.map { pad(it, columns) }
        val widths = IntArray(columns) { column ->
            padded.maxOf { row ->
                escapeCell(row.getOrNull(column).orEmpty()).length
            }.coerceAtLeast(3)
        }
        val rendered = mutableListOf<String>()
        val starts = mutableListOf<List<Int>>()
        padded.forEachIndexed { lineIndex, row ->
            val lineStart = mutableListOf<Int>()
            val builder = StringBuilder("|")
            row.forEachIndexed { column, cell ->
                builder.append(' ')
                lineStart += builder.length
                val text = if (lineIndex == separatorIndex) {
                    separatorCell(alignments.getOrNull(column) ?: ColumnAlign.DEFAULT, widths[column])
                } else {
                    escapeCell(cell)
                }
                builder.append(text)
                if (lineIndex != separatorIndex) {
                    repeat((widths[column] - text.length).coerceAtLeast(0)) { builder.append(' ') }
                }
                builder.append(" |")
            }
            rendered += builder.toString()
            starts += lineStart
        }
        return Built(rendered, starts)
    }

    /**
     * Writes a changed table back into [document] and leaves the caret in [caretRow], in the cell
     * the user is working in.
     */
    private fun rebuild(
        document: String,
        table: Table,
        lines: List<List<String>>,
        caretRow: Int,
        caretColumn: Int,
        atEnd: Boolean = true,
        alignments: List<ColumnAlign> = table.alignments
    ): TextEdit {
        val columns = lines.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        // The separator always sits directly under the header: a table without one is not a table.
        val withSeparator = if (lines.size >= 2 && lines.getOrNull(1)?.let { isSeparator(it) } == true) {
            lines
        } else if (lines.isEmpty()) {
            listOf(List(columns) { "" })
        } else {
            listOf(lines.first()) + listOf(List(columns) { "---" }) + lines.drop(1)
        }
        val separatorIndex = if (withSeparator.size >= 2) 1 else -1
        val built = build(withSeparator, separatorIndex, columns, alignments)

        val all = document.split("\n").toMutableList()
        val start = table.startLine.coerceIn(0, all.size)
        val end = table.endLine.coerceIn(start, all.size - 1)
        val replaced = all.subList(0, start) + built.lines + all.subList(end + 1, all.size)
        val next = replaced.joinToString("\n")

        val blockStart = Toggles.offsetOfLineStart(document, start)
        val lineIndex = if (separatorIndex >= 0 && caretRow >= separatorIndex) caretRow + 1 else caretRow
        var caret = blockStart
        for (index in 0 until lineIndex.coerceAtMost(built.lines.size)) {
            caret += built.lines[index].length + 1
        }
        val cellStart = built.cellStarts.getOrNull(lineIndex)?.getOrNull(caretColumn)
        caret += cellStart ?: 0
        if (atEnd) {
            val text = withSeparator.getOrNull(lineIndex)?.getOrNull(caretColumn).orEmpty()
            caret += escapeCell(text).length
        }
        val safe = caret.coerceIn(0, next.length)
        return TextEdit(next, safe, safe)
    }

    // ---------- what the sheet asks for ----------

    /** A table of [rows] by [columns], header included, written as its own block at the caret. */
    fun create(text: String, offset: Int, rows: Int, columns: Int): TextEdit {
        val rowCount = rows.coerceIn(1, 30)
        val columnCount = columns.coerceIn(1, 12)
        val at = offset.coerceIn(0, text.length)
        val lineStart = Toggles.offsetOfLineStart(text, Toggles.lineOfOffset(text, at))
        val before = text.substring(lineStart, at)
        val needsBreakBefore = before.isNotBlank()
        val header = List(columnCount) { "" }
        val lines = mutableListOf(header)
        lines += List(columnCount) { "---" }
        repeat((rowCount - 1).coerceAtLeast(0)) { lines += List(columnCount) { "" } }
        val built = build(lines, 1, columnCount)
        val block = built.lines.joinToString("\n")

        val prefix = if (needsBreakBefore) "\n\n" else ""
        val suffix = if (at < text.length && text[at] != '\n') "\n\n" else "\n"
        val insertion = prefix + block + suffix
        val next = text.substring(0, at) + insertion + text.substring(at)
        val blockStart = at + prefix.length
        val firstCell = blockStart + built.cellStarts.first().first()
        val caret = firstCell.coerceIn(0, next.length)
        return TextEdit(next, caret, caret)
    }

    /** A new empty row after [afterRow]. */
    fun addRow(text: String, table: Table, afterRow: Int): TextEdit {
        val rows = table.lines.toMutableList()
        val firstFree = if (table.separatorIndex >= 0) table.separatorIndex + 1 else 1
        val line = (table.lineOfRow(afterRow.coerceIn(0, (table.rowCount - 1).coerceAtLeast(0))) + 1)
            .coerceIn(firstFree, rows.size)
        rows.add(line, List(table.columns) { "" })
        return rebuild(text, table, rows, caretRow = afterRow.coerceAtLeast(0) + 1, caretColumn = 0)
    }

    /** A new empty column after [afterColumn]. */
    fun addColumn(text: String, table: Table, afterColumn: Int): TextEdit {
        val at = (afterColumn + 1).coerceIn(0, table.columns)
        val rows = table.lines.map { row ->
            val padded = pad(row, table.columns).toMutableList()
            padded.add(at, "")
            padded.toList()
        }
        val alignments = table.alignments.toMutableList()
        while (alignments.size < table.columns) alignments += ColumnAlign.DEFAULT
        if (at in 0..alignments.size) alignments.add(at, ColumnAlign.DEFAULT)
        return rebuild(
            text, table, rows, caretRow = 0, caretColumn = at, alignments = alignments
        )
    }

    /** Takes a row away. The header row stays, because a table without one is not a table. */
    fun removeRow(text: String, table: Table, row: Int): TextEdit? {
        if (row <= 0 || table.rowCount <= 1) return null
        val rows = table.lines.toMutableList()
        val line = table.lineOfRow(row)
        if (line !in rows.indices) return null
        rows.removeAt(line)
        return rebuild(text, table, rows, caretRow = (row - 1).coerceAtLeast(0), caretColumn = 0)
    }

    /** Takes a column away, unless it is the last one. */
    fun removeColumn(text: String, table: Table, column: Int): TextEdit? {
        if (table.columns <= 1 || column !in 0 until table.columns) return null
        val rows = table.lines.map { row -> pad(row, table.columns).filterIndexed { index, _ -> index != column } }
        val alignments = List(table.columns) { table.alignment(it) }
            .filterIndexed { index, _ -> index != column }
        return rebuild(
            text, table, rows, caretRow = 0,
            caretColumn = (column - 1).coerceAtLeast(0), alignments = alignments
        )
    }

    /** Rewrites one cell. */
    fun setCell(text: String, table: Table, row: Int, column: Int, value: String): TextEdit? {
        val line = table.lineOfRow(row)
        if (line !in table.lines.indices) return null
        if (column !in 0 until table.columns) return null
        val rows = table.lines.map { it.toMutableList() }
        val target = rows[line]
        while (target.size <= column) target += ""
        target[column] = sanitise(value)
        return rebuild(text, table, rows.map { it.toList() }, caretRow = row, caretColumn = column)
    }

    /** Sets one column's alignment; it is stored in the separator line, so Markdown
     *  export and backup carry it with no extra format. */
    fun setAlignment(
        text: String,
        table: Table,
        column: Int,
        align: ColumnAlign
    ): TextEdit? {
        if (column !in 0 until table.columns) return null
        val alignments = List(table.columns) { table.alignment(it) }.toMutableList()
        alignments[column] = align
        return rebuild(
            text, table, table.lines, caretRow = 0, caretColumn = column,
            alignments = alignments
        )
    }

    /** The next alignment in the cycle a tap on the align button walks. */
    fun nextAlignment(align: ColumnAlign): ColumnAlign = when (align) {
        ColumnAlign.DEFAULT -> ColumnAlign.LEFT
        ColumnAlign.LEFT -> ColumnAlign.CENTER
        ColumnAlign.CENTER -> ColumnAlign.RIGHT
        ColumnAlign.RIGHT -> ColumnAlign.DEFAULT
    }

    // ---------- column widths (layout only, kept in the block's data) ----------

    const val DEFAULT_COLUMN_WIDTH_DP = 132
    const val MIN_COLUMN_WIDTH_DP = 72
    const val MAX_COLUMN_WIDTH_DP = 360

    /**
     * Column widths in dp from the block's data field (`tableWidths=120-160-96`),
     * padded/truncated to [columns] so adding or removing a column elsewhere can
     * never break the layout. Widths are presentation only: the pipe text (and so
     * Markdown export) is untouched, and backup carries the data field as it
     * already carries an image's width.
     */
    fun parseWidths(data: String, columns: Int): List<Int> {
        val stored = data.split(",")
            .firstOrNull { it.startsWith("tableWidths=") }
            ?.removePrefix("tableWidths=")
            ?.split("-")
            ?.mapNotNull { it.toIntOrNull() }
            .orEmpty()
        return List(columns.coerceAtLeast(0)) { index ->
            (stored.getOrNull(index) ?: DEFAULT_COLUMN_WIDTH_DP)
                .coerceIn(MIN_COLUMN_WIDTH_DP, MAX_COLUMN_WIDTH_DP)
        }
    }

    /** [data] with the widths set, every other part (alignment etc.) kept. */
    fun encodeWidths(data: String, widths: List<Int>): String {
        val kept = data.split(",").filter {
            it.isNotEmpty() && !it.startsWith("tableWidths=")
        }
        val clamped = widths.map { it.coerceIn(MIN_COLUMN_WIDTH_DP, MAX_COLUMN_WIDTH_DP) }
        val parts = if (clamped.isEmpty() ||
            clamped.all { it == DEFAULT_COLUMN_WIDTH_DP }
        ) {
            kept
        } else {
            kept + ("tableWidths=" + clamped.joinToString("-"))
        }
        return parts.joinToString(",")
    }

    /** Widths after a column is inserted at [at] / removed at [at]. */
    fun widthsAfterAdd(widths: List<Int>, at: Int): List<Int> =
        widths.toMutableList().apply {
            add(at.coerceIn(0, size), DEFAULT_COLUMN_WIDTH_DP)
        }

    fun widthsAfterRemove(widths: List<Int>, at: Int): List<Int> =
        if (at in widths.indices && widths.size > 1) {
            widths.filterIndexed { index, _ -> index != at }
        } else {
            widths
        }

    // ---------- table colours (spec §6, layout only, kept in the block's data) ----------

    /**
     * The colours of one table, each `#RRGGBB` or null for the app's own.
     * Stored in the block's data field beside the column widths
     * (`tableBg=#…`, `tableHeader=#…`, `tableBorder=#…`, `tableText=#…`),
     * so changing a colour never rebuilds the table, touches its cells or
     * its dimensions, and backup carries it with the data field it already
     * carries. Markdown export stays pipe text, as widths already do.
     */
    data class TableColors(
        val background: String? = null,
        val header: String? = null,
        val border: String? = null,
        val text: String? = null
    ) {
        val any: Boolean
            get() = background != null || header != null || border != null || text != null
    }

    fun parseColors(data: String): TableColors {
        fun value(key: String): String? = data.split(",")
            .firstOrNull { it.startsWith("$key=") }
            ?.removePrefix("$key=")
            ?.let { BlifeColor.normalize(it) }
        return TableColors(
            background = value("tableBg"),
            header = value("tableHeader"),
            border = value("tableBorder"),
            text = value("tableText")
        )
    }

    /** [data] with the table colours set, every other part (widths etc.) kept. */
    fun encodeColors(data: String, colors: TableColors): String {
        val keys = listOf("tableBg", "tableHeader", "tableBorder", "tableText")
        val kept = data.split(",").filter { part ->
            part.isNotEmpty() && keys.none { part.startsWith("$it=") }
        }
        val parts = kept + listOfNotNull(
            BlifeColor.normalize(colors.background)?.let { "tableBg=$it" },
            BlifeColor.normalize(colors.header)?.let { "tableHeader=$it" },
            BlifeColor.normalize(colors.border)?.let { "tableBorder=$it" },
            BlifeColor.normalize(colors.text)?.let { "tableText=$it" }
        )
        return parts.joinToString(",")
    }

    /** Where the next cell is, wrapping to the next row and back to the first cell. */
    fun nextCell(table: Table, row: Int, column: Int): Pair<Int, Int> {
        if (column + 1 < table.columns) return row to (column + 1)
        val nextRow = row + 1
        return if (nextRow < table.rowCount) nextRow to 0 else 0 to 0
    }

    /** Where the previous cell is, wrapping back to the last cell. */
    fun previousCell(table: Table, row: Int, column: Int): Pair<Int, Int> {
        if (column > 0) return row to (column - 1)
        val previousRow = row - 1
        return if (previousRow >= 0) previousRow to (table.columns - 1)
        else (table.rowCount - 1).coerceAtLeast(0) to (table.columns - 1).coerceAtLeast(0)
    }
}
