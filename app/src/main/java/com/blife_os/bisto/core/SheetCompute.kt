package com.blife_os.bisto.core

/**
 * What a cell shows when the app works it out: percent/share columns, per-row
 * formula columns, and created/modified timestamps. One evaluator for the
 * grid, board, gallery, timeline, export and conditional rules, so a value
 * can never read differently in two places.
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
    ): Formula.Result {
        return numeric(columns, rows, rowIndex, columnIndex, createdAt, updatedAt, mutableSetOf())
    }

    private fun numeric(
        columns: List<SheetColumn>,
        rows: List<List<TypedCell>>,
        rowIndex: Int,
        columnIndex: Int,
        createdAt: Long,
        updatedAt: Long,
        visiting: MutableSet<Pair<Int, Int>>
    ): Formula.Result {
        val column = columns.getOrNull(columnIndex) ?: return Formula.Result.Error("#REF")
        val cells = rows.getOrNull(rowIndex).orEmpty()
        return when {
            column.kind == ColumnKind.PERCENT -> {
                val numbers = numberIndices(columns)
                val score = cellNumber(columns, rows, rowIndex, numbers.getOrNull(0), visiting)
                val max = cellNumber(columns, rows, rowIndex, numbers.getOrNull(1), visiting)
                SheetMath.percent(score, max)?.let { Formula.Result.Value(it) }
                    ?: Formula.Result.Error("#VALUE")
            }
            column.kind == ColumnKind.SHARE -> {
                val numbers = numberIndices(columns)
                val at = numbers.firstOrNull()
                val value = cellNumber(columns, rows, rowIndex, at, visiting)
                val total = if (at == null) 0.0 else rows.indices.sumOf { r ->
                    cellNumber(columns, rows, r, at, visiting) ?: 0.0
                }
                SheetMath.share(value, total)?.let { Formula.Result.Value(it) }
                    ?: Formula.Result.Error("#VALUE")
            }
            column.effectiveType == CellType.FORMULA -> {
                if (column.formulaExpr.isBlank()) return Formula.Result.Error("#VALUE")
                // A formula reading its own column is a circular reference.
                val selfRef = Regex("\\{([^}]*)}").findAll(column.formulaExpr).any {
                    val ref = it.groupValues[1].trim()
                    ref == column.id || ref.equals(column.name, ignoreCase = true)
                }
                if (selfRef) return Formula.Result.Error("#REF")
                if (!visiting.add(rowIndex to columnIndex)) {
                    return Formula.Result.Error("#REF")
                }
                try {
                    val rowValues = columns.mapIndexed { index, col ->
                        col.id to if (index == columnIndex) {
                            null
                        } else {
                            (numeric(
                                columns, rows, rowIndex, index,
                                createdAt, updatedAt, visiting
                            ) as? Formula.Result.Value)?.value
                        }
                    }.toMap()
                    val columnValues = columns.mapIndexed { index, col ->
                        col.id to rows.indices.mapNotNull { r ->
                            if (r == rowIndex && index == columnIndex) {
                                null
                            } else {
                                (numeric(
                                    columns, rows, r, index,
                                    createdAt, updatedAt, visiting
                                ) as? Formula.Result.Value)?.value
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
                } finally {
                    visiting.remove(rowIndex to columnIndex)
                }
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

    private fun cellNumber(
        columns: List<SheetColumn>,
        rows: List<List<TypedCell>>,
        rowIndex: Int,
        columnIndex: Int?,
        visiting: MutableSet<Pair<Int, Int>>
    ): Double? {
        if (columnIndex == null) return null
        val column = columns.getOrNull(columnIndex) ?: return null
        return if (column.computed) {
            (numeric(columns, rows, rowIndex, columnIndex, 0L, 0L, visiting)
                as? Formula.Result.Value)?.value
        } else {
            SheetTypes.numeric(
                rows.getOrNull(rowIndex)?.getOrNull(columnIndex) ?: TypedCell()
            )
        }
    }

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
    ): Formula.Result {
        val column = columns.getOrNull(columnIndex) ?: return Formula.Result.Error("#REF")
        fun values(at: Int): List<Double> = rows.indices.mapNotNull { r ->
            (numeric(columns, rows, r, at) as? Formula.Result.Value)?.value
        }
        return when (column.kind) {
            ColumnKind.SUM -> Formula.Result.Value(values(columnIndex).sum())
            ColumnKind.AVERAGE -> values(columnIndex).takeIf { it.isNotEmpty() }
                ?.let { Formula.Result.Value(it.average()) }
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
                    // Legacy positional footer formula over source footers.
                    val totals = column.formula.map { source ->
                        columns.getOrNull(source)?.let {
                            (footer(columns, rows, source) as? Formula.Result.Value)?.value
                                ?: values(source).sum().takeIf { v -> values(source).isNotEmpty() }
                        }
                    }
                    SheetMath.formula(totals, column.formulaOp)
                        ?.let { Formula.Result.Value(it) }
                        ?: Formula.Result.Error("#VALUE")
                }
            }
            else -> Formula.Result.Error("#VALUE")
        }
    }
}
