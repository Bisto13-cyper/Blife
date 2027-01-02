package com.blife_os.bisto.core

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Sheet views (Phase 5): the same rows read as a grid, a board, a gallery or a
 * timeline. A view never owns rows — it only filters, sorts, groups and picks
 * columns — so every function here returns the very same [SheetRowData]
 * objects it was given, ids untouched. Nothing is copied into a new row.
 *
 * Columns are addressed by their stable [SheetColumn.id]. A config entry that
 * names a column which no longer exists (or a blank id, which legacy columns
 * carry until ids are assigned) is ignored rather than blanking the view: a
 * deleted column must not hide every row. If two columns somehow share an id,
 * the first one wins.
 */
enum class ViewKind { GRID, BOARD, GALLERY, TIMELINE }

/** One sort level. Keys apply in list order: the first key decides first. */
data class SortKey(val columnId: String, val ascending: Boolean = true)

/** One column filter. Every filter must match for a row to stay visible. */
data class ColumnFilter(val columnId: String, val query: String)

data class SheetViewConfig(
    val sort: List<SortKey> = emptyList(),
    val filters: List<ColumnFilter> = emptyList(),
    /** Column the board groups by; blank means no grouping. */
    val groupByColumnId: String = "",
    /** Columns to show, in this order; empty means all columns. */
    val visibleColumnIds: List<String> = emptyList(),
    /** Column a card uses as its title; blank means pick one. */
    val titleColumnId: String = "",
    /** Column a timeline places rows by; blank means pick one. */
    val dateColumnId: String = ""
)

data class SheetViewDef(
    val id: String = "",
    val name: String = "",
    val kind: ViewKind = ViewKind.GRID,
    val config: SheetViewConfig = SheetViewConfig(),
    /** A kind name this build does not know, kept verbatim like unknown cell types. */
    val unknownKind: String = ""
)

/** One stored row as the views see it. [cells] line up with the sheet's columns by index. */
data class SheetRowData(
    val id: Long,
    val position: Int,
    val cells: List<TypedCell>,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val stableId: String = ""
)

object SheetViews {

    fun encodeConfig(config: SheetViewConfig): String = MiniJson.write(
        MiniJson.obj(
            "v" to MiniJson.num(2),
            "sort" to MiniJson.arr(config.sort.map { key ->
                MiniJson.obj(
                    "columnId" to MiniJson.str(key.columnId),
                    "ascending" to MiniJson.bool(key.ascending)
                )
            }),
            "filters" to MiniJson.arr(config.filters.map { filter ->
                MiniJson.obj(
                    "columnId" to MiniJson.str(filter.columnId),
                    "query" to MiniJson.str(filter.query)
                )
            }),
            "groupByColumnId" to MiniJson.str(config.groupByColumnId),
            "visibleColumnIds" to MiniJson.arr(config.visibleColumnIds.map { MiniJson.str(it) }),
            "titleColumnId" to MiniJson.str(config.titleColumnId),
            "dateColumnId" to MiniJson.str(config.dateColumnId)
        )
    )

    /**
     * Tolerant on purpose: blank or corrupt storage, a non-object root, wrongly
     * typed fields and malformed list entries all fall back to defaults piece
     * by piece, and unknown fields are ignored, so a config written by a newer
     * build still opens with everything this build understands.
     */
    fun decodeConfig(json: String?): SheetViewConfig {
        if (json.isNullOrBlank()) return SheetViewConfig()
        val root = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Obj
            ?: return SheetViewConfig()
        fun text(field: String): String =
            (root.values[field] as? JsonValue.Str)?.value.orEmpty()
        fun entries(field: String): List<JsonValue.Obj> =
            (root.values[field] as? JsonValue.Arr)?.values.orEmpty()
                .filterIsInstance<JsonValue.Obj>()
        return SheetViewConfig(
            sort = entries("sort").mapNotNull { entry ->
                val columnId = (entry.values["columnId"] as? JsonValue.Str)?.value
                    ?: return@mapNotNull null
                SortKey(
                    columnId = columnId,
                    ascending = (entry.values["ascending"] as? JsonValue.Bool)?.value ?: true
                )
            },
            filters = entries("filters").mapNotNull { entry ->
                val columnId = (entry.values["columnId"] as? JsonValue.Str)?.value
                    ?: return@mapNotNull null
                ColumnFilter(
                    columnId = columnId,
                    query = (entry.values["query"] as? JsonValue.Str)?.value.orEmpty()
                )
            },
            groupByColumnId = text("groupByColumnId"),
            visibleColumnIds = (root.values["visibleColumnIds"] as? JsonValue.Arr)
                ?.values.orEmpty().mapNotNull { (it as? JsonValue.Str)?.value },
            titleColumnId = text("titleColumnId"),
            dateColumnId = text("dateColumnId")
        )
    }

    /** The kind a stored name means, case-insensitively; null when this build does not know it. */
    fun kindFromWire(name: String): ViewKind? =
        ViewKind.entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    /**
     * Filters first, then a stable multi-sort. Empty cells sort last in both
     * directions at every key level; when both rows are empty at one key the
     * next key still decides between them. Full ties keep their original
     * order, and with no (resolvable) sort keys the filtered order is the
     * original order.
     */
    fun apply(
        rows: List<SheetRowData>,
        columns: List<SheetColumn>,
        config: SheetViewConfig
    ): List<SheetRowData> {
        val filtered = filterRows(rows, columns, config)
        val indexById = columnIndexById(columns)
        val keys = config.sort.mapNotNull { key ->
            indexById[key.columnId]?.let { it to key.ascending }
        }
        if (keys.isEmpty()) return filtered
        // The original index is the final tie-break, so stability does not
        // depend on the platform sort being stable.
        return filtered.withIndex()
            .sortedWith { a, b ->
                var result = 0
                for ((columnIndex, ascending) in keys) {
                    val cellA = effectiveCell(a.value, columns, columnIndex)
                    val cellB = effectiveCell(b.value, columns, columnIndex)
                    val emptyA = SheetTypes.isEmptyForSort(cellA)
                    val emptyB = SheetTypes.isEmptyForSort(cellB)
                    result = when {
                        emptyA && emptyB -> 0
                        emptyA -> 1 // Empty is last whichever way the key points.
                        emptyB -> -1
                        else -> {
                            val compared = compareSortKeys(
                                SheetTypes.sortKey(cellA), SheetTypes.sortKey(cellB)
                            )
                            if (ascending) compared else -compared
                        }
                    }
                    if (result != 0) break
                }
                if (result != 0) result else a.index.compareTo(b.index)
            }
            .map { it.value }
    }

    /**
     * [apply] first, then group by the display value of the group-by column.
     * Groups keep first-appearance order, except the blank group (key ""),
     * which always comes last. A blank or missing group-by column yields a
     * single "" group holding every row; a real group-by column with no rows
     * yields no groups at all.
     */
    fun group(
        rows: List<SheetRowData>,
        columns: List<SheetColumn>,
        config: SheetViewConfig
    ): LinkedHashMap<String, List<SheetRowData>> {
        val applied = apply(rows, columns, config)
        val columnIndex = config.groupByColumnId.takeIf { it.isNotBlank() }
            ?.let { columnIndexById(columns)[it] }
            ?: return linkedMapOf("" to applied)
        val groups = LinkedHashMap<String, MutableList<SheetRowData>>()
        val blank = mutableListOf<SheetRowData>()
        for (row in applied) {
            val key = SheetTypes.display(effectiveCell(row, columns, columnIndex))
            if (key.isBlank()) blank += row
            else groups.getOrPut(key) { mutableListOf() } += row
        }
        val result = LinkedHashMap<String, List<SheetRowData>>()
        groups.forEach { (key, groupRows) -> result[key] = groupRows }
        if (blank.isNotEmpty()) result[""] = blank
        return result
    }

    /**
     * Filters apply, sort keys do not: rows are ordered by the date column's
     * value ascending, with undated or unparseable values last in their
     * original order. When there is no date column at all, this is just
     * [apply] — sort keys included — so the timeline still shows something
     * deliberate instead of an arbitrary order.
     */
    fun timeline(
        rows: List<SheetRowData>,
        columns: List<SheetColumn>,
        config: SheetViewConfig
    ): List<SheetRowData> {
        val columnIndex = dateColumnIndex(columns, config)
            ?: return apply(rows, columns, config)
        return filterRows(rows, columns, config).withIndex()
            .sortedWith { a, b ->
                val atA = timelineValue(a.value, columns, columnIndex)
                val atB = timelineValue(b.value, columns, columnIndex)
                val result = when {
                    atA == null && atB == null -> 0
                    atA == null -> 1 // Undated rows go last, never first.
                    atB == null -> -1
                    else -> atA.compareTo(atB)
                }
                if (result != 0) result else a.index.compareTo(b.index)
            }
            .map { it.value }
    }

    /**
     * The configured columns in the configured order, skipping ids that no
     * longer exist and repeats. An empty configuration means all columns; a
     * configuration naming only deleted columns means none.
     */
    fun visibleColumns(
        columns: List<SheetColumn>,
        config: SheetViewConfig
    ): List<SheetColumn> {
        if (config.visibleColumnIds.isEmpty()) return columns.toList()
        val indexById = columnIndexById(columns)
        return config.visibleColumnIds.distinct()
            .mapNotNull { id -> indexById[id]?.let { columns[it] } }
    }

    /**
     * The configured title column when it exists, else the first text, select
     * or status column, else the first column, else null for a column-less sheet.
     */
    fun titleColumn(columns: List<SheetColumn>, config: SheetViewConfig): SheetColumn? {
        columnById(columns, config.titleColumnId)?.let { return it }
        return columns.firstOrNull {
            it.effectiveType == CellType.TEXT ||
                it.effectiveType == CellType.SELECT ||
                it.effectiveType == CellType.STATUS
        } ?: columns.firstOrNull()
    }

    /**
     * The configured date column when it exists (whatever its type — the user
     * chose it), else the first date, datetime or created-time column in
     * sheet order, else null.
     */
    fun dateColumn(columns: List<SheetColumn>, config: SheetViewConfig): SheetColumn? =
        dateColumnIndex(columns, config)?.let { columns[it] }

    private fun dateColumnIndex(columns: List<SheetColumn>, config: SheetViewConfig): Int? {
        columnIndexById(columns)[config.dateColumnId]?.let { return it }
        val index = columns.indexOfFirst {
            it.effectiveType == CellType.DATE ||
                it.effectiveType == CellType.DATETIME ||
                it.effectiveType == CellType.CREATED_TIME
        }
        return index.takeIf { it >= 0 }
    }

    private fun columnById(columns: List<SheetColumn>, id: String): SheetColumn? =
        columnIndexById(columns)[id]?.let { columns[it] }

    /** Stable id to column index; blank ids are unaddressable and the first duplicate wins. */
    private fun columnIndexById(columns: List<SheetColumn>): Map<String, Int> {
        val indexById = LinkedHashMap<String, Int>()
        columns.forEachIndexed { index, column ->
            if (column.id.isNotBlank() && column.id !in indexById) {
                indexById[column.id] = index
            }
        }
        return indexById
    }

    private fun filterRows(
        rows: List<SheetRowData>,
        columns: List<SheetColumn>,
        config: SheetViewConfig
    ): List<SheetRowData> {
        val indexById = columnIndexById(columns)
        // A filter on a deleted column is ignored, so removing a column can
        // never silently hide the whole sheet behind a stale filter.
        val filters = config.filters.mapNotNull { filter ->
            indexById[filter.columnId]?.let { it to filter.query }
        }
        if (filters.isEmpty()) return rows.toList()
        return rows.filter { row ->
            filters.all { (columnIndex, query) ->
                SheetTypes.matchesFilter(effectiveCell(row, columns, columnIndex), query)
            }
        }
    }

    /**
     * The cell a view reads. A short row reads as empty past its last cell.
     * Created/modified columns store no cell of their own, so an empty one
     * reads as the row's timestamp — the same value the grid displays —
     * which is what makes sorting, filtering and grouping by them work.
     */
    private fun effectiveCell(
        row: SheetRowData,
        columns: List<SheetColumn>,
        columnIndex: Int
    ): TypedCell {
        val cell = row.cells.getOrElse(columnIndex) { TypedCell() }
        if (!cell.empty) return cell
        return when (columns[columnIndex].effectiveType) {
            CellType.CREATED_TIME ->
                if (row.createdAt > 0L) {
                    TypedCell(CellType.CREATED_TIME, SheetTypes.timestampDisplay(row.createdAt))
                } else {
                    cell
                }
            CellType.LAST_MODIFIED ->
                if (row.updatedAt > 0L) {
                    TypedCell(CellType.LAST_MODIFIED, SheetTypes.timestampDisplay(row.updatedAt))
                } else {
                    cell
                }
            else -> cell
        }
    }

    /**
     * Sort keys are Doubles for numeric cells and Strings for the rest, and a
     * column should only ever hold one kind — but a mixed column (a typed
     * number beside a legacy text cell) must still sort instead of crashing,
     * so numbers order before text within a key.
     */
    private fun compareSortKeys(a: Comparable<*>, b: Comparable<*>): Int = when {
        a is Double && b is Double -> a.compareTo(b)
        a is String && b is String -> a.compareTo(b)
        a is Double -> -1
        b is Double -> 1
        else -> a.toString().compareTo(b.toString())
    }

    /**
     * When a row sits on the timeline, or null when it has no readable date.
     * Created/modified columns use the row timestamp itself, at full
     * precision; other columns parse their stored value, accepting ISO dates
     * and datetimes (with or without an offset) and the d-M-yyyy form
     * [SheetTypes.parseDate] already understands.
     */
    private fun timelineValue(
        row: SheetRowData,
        columns: List<SheetColumn>,
        columnIndex: Int
    ): LocalDateTime? {
        val cell = row.cells.getOrElse(columnIndex) { TypedCell() }
        if (cell.empty) {
            val millis = when (columns[columnIndex].effectiveType) {
                CellType.CREATED_TIME -> row.createdAt
                CellType.LAST_MODIFIED -> row.updatedAt
                else -> 0L
            }
            if (millis > 0L) {
                return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC)
            }
        }
        val text = cell.value.trim()
        if (text.isEmpty()) return null
        return SheetTypes.parseDateTime(text)
            ?: SheetTypes.parseDate(text)?.atStartOfDay()
            ?: runCatching {
                LocalDateTime.ofInstant(Instant.parse(text), ZoneOffset.UTC)
            }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toLocalDateTime() }.getOrNull()
    }
}
