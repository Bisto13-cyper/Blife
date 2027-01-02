package com.blife_os.bisto.core

/**
 * The arithmetic of a grid: how many rows a new sheet starts with, what an empty row looks like,
 * and what moving a row or a column means. Pure list work, so the drag can be tested.
 */
object SheetGrid {

    /** A new sheet opens with ten rows, like a fresh spreadsheet. */
    const val DEFAULT_ROWS = 10

    fun emptyCells(width: Int): List<String> = List(width.coerceAtLeast(0)) { "" }

    /** A row of cells widened or trimmed to [width], keeping what was typed. */
    fun fit(cells: List<String>, width: Int): List<String> {
        if (width <= 0) return emptyList()
        return if (cells.size == width) cells
        else if (cells.size > width) cells.take(width)
        else cells + List(width - cells.size) { "" }
    }

    /** A list with the item at [from] moved to [to]. Out of range moves return the list as it was. */
    fun <T> moved(items: List<T>, from: Int, to: Int): List<T> {
        if (from !in items.indices) return items
        if (to !in items.indices) return items
        if (from == to) return items
        val mutable = items.toMutableList()
        val item = mutable.removeAt(from)
        mutable.add(to, item)
        return mutable
    }

    /**
     * Where a drag of [delta] pixels lands, given a row height. One row per full height dragged,
     * so a slow drag moves one step and a fast one moves several.
     */
    /** Half a row is enough to move one place, so a drag keeps up with the finger. */
    const val STEP_FRACTION = 0.5f

    fun steps(delta: Float, sizePx: Float): Int {
        if (sizePx <= 0f) return 0
        return (delta / (sizePx * STEP_FRACTION)).toInt()
    }

    /** The value a row shows in a computed column, or null when it has nothing to compute. */
    fun computed(kind: ColumnKind, cells: List<String>, numbers: List<Int>, total: Double): Double? =
        when (kind) {
            ColumnKind.PERCENT -> SheetMath.percent(
                SheetMath.parseNumber(cells.getOrNull(numbers.getOrNull(0) ?: -1)),
                SheetMath.parseNumber(cells.getOrNull(numbers.getOrNull(1) ?: -1))
            )
            ColumnKind.SHARE -> SheetMath.share(
                SheetMath.parseNumber(cells.getOrNull(numbers.getOrNull(0) ?: -1)),
                total
            )
            else -> null
        }

    /** The value printed under a column, or null when the column has no footer. */
    fun footer(column: SheetColumn, values: List<String>): Double? = when (column.kind) {
        ColumnKind.SUM -> SheetMath.total(values.map { SheetMath.parseNumber(it) })
        ColumnKind.AVERAGE -> SheetMath.average(values.map { SheetMath.parseNumber(it) })
        ColumnKind.COUNT -> SheetMath.count(values.map { SheetMath.parseNumber(it) }).toDouble()
        else -> null
    }
}
