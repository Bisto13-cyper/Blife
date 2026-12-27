package com.blife_os.bisto.core

/**
 * What a cell shows when the app works it out: percent/share columns, per-row
 * formula columns, and created/modified timestamps. One evaluator for the
 * grid, board, gallery, timeline, export and conditional rules, so a value
 * can never read differently in two places.
 *
 * Evaluation is memoised per top-level call and cycle-guarded. The first
 * version recursed into every row of every column for each formula cell with
 * only a visiting set, so one formula column over the default ten rows took
 * factorial time (measured: ~11 s for a single cell) and the sheet froze on
 * open. Legacy footer formulas could also reference themselves or each other
 * (the old column dialog offered a column its own index), which recursed
 * until StackOverflowError on first composition; those now read #REF.
 */
object SheetCompute {

    /** Numeric value of one cell, or an error code for formula cells. */
    fun numeric(
        columns: List<SheetColumn>,
        rows: List<List<TypedCell>>,
        rowIndex: Int,
        columnIndex: Int,
        createdAt: Long = 0L,
        updatedAt: Long = 0L
    ): Formula.Result =
        Evaluator(columns, rows, createdAt, updatedAt).numeric(rowIndex, columnIndex)

    fun numberIndices(columns: List<SheetColumn>): List<Int> {
        val legacy = columns.mapIndexedNotNull { index, column ->
            if (column.kind == ColumnKind.NUMBER) index else null
        }
        if (legacy.size >= 2) return legacy
        val typed = columns.mapIndexedNotNull { index, column ->
            if (column.effectiveType == CellType.NUMBER && !column.computed) index else null
        }
        return (legacy + typed).distinct()
    }

    /** Display text for any cell, computed or typed. Errors stay visible. */
    fun display(
        columns: List<SheetColumn>,
        rows: List<List<TypedCell>>,
        rowIndex: Int,
        columnIndex: Int,
        createdAt: Long = 0L,
        updatedAt: Long = 0L
    ): String {
        val column = columns.getOrNull(columnIndex) ?: return ""
        val cell = rows.getOrNull(rowIndex)?.getOrNull(columnIndex) ?: TypedCell()
        return when {
            column.kind == ColumnKind.PERCENT || column.kind == ColumnKind.SHARE -> {
                val result = numeric(columns, rows, rowIndex, columnIndex, createdAt, updatedAt)
                when (result) {
                    is Formula.Result.Value -> SheetMath.formatPercent(result.value)
                    is Formula.Result.Error -> "—"
                }
            }
            column.effectiveType == CellType.FORMULA ->
                Formula.display(
                    numeric(columns, rows, rowIndex, columnIndex, createdAt, updatedAt)
                )
            column.effectiveType == CellType.CREATED_TIME ->
                SheetTypes.timestampDisplay(createdAt)
            column.effectiveType == CellType.LAST_MODIFIED ->
                SheetTypes.timestampDisplay(updatedAt)
            cell.unknown -> SheetTypes.display(cell) + " (?)"
            else -> SheetTypes.display(cell)
        }
    }

    /** Footer value under a SUM/AVERAGE/COUNT/FORMULA column. */
    fun footer(
        columns: List<SheetColumn>,
        rows: List<List<TypedCell>>,
        columnIndex: Int
    ): Formula.Result = footer(columns, rows, columnIndex, Evaluator(columns, rows, 0L, 0L), mutableSetOf())

    private fun footer(
        columns: List<SheetColumn>,
        rows: List<List<TypedCell>>,
        columnIndex: Int,
        evaluator: Evaluator,
        visiting: MutableSet<Int>
    ): Formula.Result {
        val column = columns.getOrNull(columnIndex) ?: return Formula.Result.Error("#REF")
        fun values(at: Int): List<Double> = rows.indices.mapNotNull { r ->
            (evaluator.numeric(r, at) as? Formula.Result.Value)?.value
        }
        fun finite(value: Double): Formula.Result =
            if (value.isFinite()) Formula.Result.Value(value)
            else Formula.Result.Error("#VALUE")
        return when (column.kind) {
            ColumnKind.SUM -> finite(values(columnIndex).sum())
            ColumnKind.AVERAGE -> values(columnIndex).takeIf { it.isNotEmpty() }
                ?.let { finite(it.average()) }
                ?: Formula.Result.Error("#VALUE")
            ColumnKind.COUNT -> Formula.Result.Value(values(columnIndex).size.toDouble())
            ColumnKind.FORMULA -> {
                if (column.formulaExpr.isNotBlank()) {
                    val columnValues = columns.mapIndexed { index, col ->
                        col.id to values(index)
                    }.toMap()
                    Formula.evaluate(
                        column.formulaExpr,
                        Formula.Context(columns = columns, columnValues = columnValues)
                    )
                } else {
                    // Legacy positional footer formula over source footers. A
                    // source that is this column itself, or part of a cycle
                    // back to it, is a circular reference: #REF, never a
                    // stack overflow. (The pre-Phase-5 grid showed a dash for
                    // the same sheet; the column dialog let a formula pick
                    // its own index.)
                    if (!visiting.add(columnIndex)) return Formula.Result.Error("#REF")
                    try {
                        val totals = column.formula.map { source ->
                            if (source in visiting) {
                                // Circular source: no total, so the whole
                                // footer reads as an error instead of
                                // quietly falling back to stored cells.
                                null
                            } else columns.getOrNull(source)?.let { sourceColumn ->
                                (footer(columns, rows, source, evaluator, visiting)
                                    as? Formula.Result.Value)?.value
                                    // A plain source with no footer of its
                                    // own contributes its column total; a
                                    // formula source that errored (cycle,
                                    // bad expression) contributes nothing,
                                    // so the error stays visible.
                                    ?: if (sourceColumn.kind == ColumnKind.FORMULA) null
                                    else values(source).takeIf { v -> v.isNotEmpty() }?.sum()
                            }
                        }
                        SheetMath.formula(totals, column.formulaOp)
                            ?.let { Formula.Result.Value(it) }
                            ?: Formula.Result.Error("#VALUE")
                    } finally {
                        visiting.remove(columnIndex)
                    }
                }
            }
            else -> Formula.Result.Error("#VALUE")
        }
    }

    /**
     * One evaluation pass over a fixed table. Results are cached by
     * (row, column), so each cell is worked out at most once however many
     * formula columns read it.
     */
    private class Evaluator(
        private val columns: List<SheetColumn>,
        private val rows: List<List<TypedCell>>,
        private val createdAt: Long,
        private val updatedAt: Long
    ) {
        private val cache = mutableMapOf<Pair<Int, Int>, Formula.Result>()
        private val visiting = mutableSetOf<Pair<Int, Int>>()

        /**
         * Columns whose value depends on themselves, directly or through
         * other computed columns (formula references by id, name or legacy
         * position; percent/share reading their number columns). Every cell
         * in such a column reads #REF. Detecting this on the column graph,
         * once, is what keeps indirect cycles (F reads G, G reads F) from
         * recursing through every row permutation before the visiting set
         * notices.
         */
        private val cyclicColumns: Set<Int> = run {
            val deps: List<Set<Int>> = columns.mapIndexed { index, column ->
                when {
                    column.kind == ColumnKind.PERCENT ->
                        numberIndices(columns).take(2).toSet()
                    column.kind == ColumnKind.SHARE ->
                        numberIndices(columns).take(1).toSet()
                    column.effectiveType == CellType.FORMULA -> {
                        val legacyBase =
                            if (Regex("\\{\\s*0\\s*}").containsMatchIn(column.formulaExpr)) 0 else 1
                        Regex("\\{([^}]*)}").findAll(column.formulaExpr)
                            .flatMap { match ->
                                val ref = match.groupValues[1].trim()
                                val byIdOrName = columns.mapIndexedNotNull { at, other ->
                                    if ((ref.isNotBlank() && other.id == ref) ||
                                        other.name.equals(ref, ignoreCase = true)
                                    ) at else null
                                }
                                val positional = ref.toIntOrNull()
                                    ?.let { it - legacyBase }
                                    ?.takeIf { it in columns.indices }
                                (byIdOrName + listOfNotNull(positional)).asSequence()
                            }.toSet()
                    }
                    else -> emptySet()
                }
            }
            columns.indices.filter { start ->
                // Can this column reach itself again?
                val seen = mutableSetOf<Int>()
                val stack = ArrayDeque(deps[start])
                var cyclic = false
                while (stack.isNotEmpty() && !cyclic) {
                    val at = stack.removeLast()
                    if (at == start) cyclic = true
                    else if (seen.add(at)) stack.addAll(deps.getOrElse(at) { emptySet() })
                }
                cyclic
            }.toSet()
        }

        fun numeric(rowIndex: Int, columnIndex: Int): Formula.Result {
            val column = columns.getOrNull(columnIndex)
                ?: return Formula.Result.Error("#REF")
            val key = rowIndex to columnIndex
            cache[key]?.let { return it }
            if (columnIndex in cyclicColumns) {
                return Formula.Result.Error("#REF").also { cache[key] = it }
            }
            if (key in visiting) return Formula.Result.Error("#REF")
            visiting += key
            val result = try {
                compute(column, rowIndex, columnIndex)
            } finally {
                visiting -= key
            }
            cache[key] = result
            return result
        }

        private fun compute(
            column: SheetColumn,
            rowIndex: Int,
            columnIndex: Int
        ): Formula.Result {
            val cells = rows.getOrNull(rowIndex).orEmpty()
            return when {
                column.kind == ColumnKind.PERCENT -> {
                    val numbers = numberIndices(columns)
                    val score = cellNumber(rowIndex, numbers.getOrNull(0))
                    val max = cellNumber(rowIndex, numbers.getOrNull(1))
                    SheetMath.percent(score, max)?.let { Formula.Result.Value(it) }
                        ?: Formula.Result.Error("#VALUE")
                }
                column.kind == ColumnKind.SHARE -> {
                    val numbers = numberIndices(columns)
                    val at = numbers.firstOrNull()
                    val value = cellNumber(rowIndex, at)
                    val total = if (at == null) 0.0 else rows.indices.sumOf { r ->
                        cellNumber(r, at) ?: 0.0
                    }
                    SheetMath.share(value, total)?.let { Formula.Result.Value(it) }
                        ?: Formula.Result.Error("#VALUE")
                }
                column.effectiveType == CellType.FORMULA -> {
                    if (column.formulaExpr.isBlank()) {
                        return Formula.Result.Error("#VALUE")
                    }
                    // A formula reading its own column is a circular reference.
                    val selfRef = Regex("\\{([^}]*)}").findAll(column.formulaExpr).any {
                        val ref = it.groupValues[1].trim()
                        ref == column.id || ref.equals(column.name, ignoreCase = true)
                    }
                    if (selfRef) return Formula.Result.Error("#REF")
                    val rowValues = columns.mapIndexed { index, col ->
                        col.id to if (index == columnIndex) {
                            null
                        } else {
                            (numeric(rowIndex, index) as? Formula.Result.Value)?.value
                        }
                    }.toMap()
                    val columnValues = columns.mapIndexed { index, col ->
                        col.id to rows.indices.mapNotNull { r ->
                            if (r == rowIndex && index == columnIndex) {
                                null
                            } else {
                                (numeric(r, index) as? Formula.Result.Value)?.value
                            }
                        }
                    }.toMap()
                    Formula.evaluate(
                        column.formulaExpr,
                        Formula.Context(
                            columns = columns,
                            rowValues = rowValues,
                            columnValues = columnValues
                        )
                    )
                }
                column.effectiveType == CellType.CREATED_TIME ->
                    if (createdAt > 0L) Formula.Result.Value(createdAt.toDouble())
                    else Formula.Result.Error("#VALUE")
                column.effectiveType == CellType.LAST_MODIFIED ->
                    if (updatedAt > 0L) Formula.Result.Value(updatedAt.toDouble())
                    else Formula.Result.Error("#VALUE")
                else -> SheetTypes.numeric(cells.getOrNull(columnIndex) ?: TypedCell())
                    ?.let { Formula.Result.Value(it) } ?: Formula.Result.Error("#VALUE")
            }
        }

        private fun cellNumber(rowIndex: Int, columnIndex: Int?): Double? {
            if (columnIndex == null) return null
            val column = columns.getOrNull(columnIndex) ?: return null
            return if (column.computed) {
                (numeric(rowIndex, columnIndex) as? Formula.Result.Value)?.value
            } else {
                SheetTypes.numeric(
                    rows.getOrNull(rowIndex)?.getOrNull(columnIndex) ?: TypedCell()
                )
            }
        }
    }
}
