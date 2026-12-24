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

    /** A table in the page, as lines of cells. */
    data class Table(
        val startLine: Int,
        val endLine: Int,
        /** One entry per line: the header first, the `---` line at [separatorIndex]. */
        val lines: List<List<String>>,
        val separatorIndex: Int
    ) {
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
            found += Table(start, end, rows, separator)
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

    /** A cell's text as it is safe to store: one line, and no unescaped bar. */
    fun sanitise(value: String): String =
        value.replace("\r", " ").replace("\n", " ").replace("|", "\\|").trim()

    private class Built(val lines: List<String>, val cellStarts: List<List<Int>>)

    private fun pad(cells: List<String>, columns: Int): List<String> =
        List(columns) { index -> cells.getOrNull(index).orEmpty() }

    /** Draws the table as aligned Markdown, and remembers where each cell's text starts. */
    private fun build(lines: List<List<String>>, separatorIndex: Int, columns: Int): Built {
        val padded = lines.map { pad(it, columns) }
        val widths = IntArray(columns) { column ->
            padded.maxOf { row -> row.getOrNull(column).orEmpty().length }.coerceAtLeast(3)
        }
        val rendered = mutableListOf<String>()
        val starts = mutableListOf<List<Int>>()
        padded.forEachIndexed { lineIndex, row ->
            val lineStart = mutableListOf<Int>()
            val builder = StringBuilder("|")
            row.forEachIndexed { column, cell ->
                builder.append(' ')
                lineStart += builder.length
                val text = if (lineIndex == separatorIndex) "-".repeat(widths[column]) else cell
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
        atEnd: Boolean = true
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
        val built = build(withSeparator, separatorIndex, columns)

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
            caret += text.length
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
        return rebuild(text, table, rows, caretRow = 0, caretColumn = at)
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
        return rebuild(text, table, rows, caretRow = 0, caretColumn = (column - 1).coerceAtLeast(0))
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
