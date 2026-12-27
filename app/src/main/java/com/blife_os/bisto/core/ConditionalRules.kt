package com.blife_os.bisto.core

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Conditional formatting rules for typed sheets (Phase 5).
 *
 * This is the one rule engine behind what used to be three separate mechanisms:
 * percentage colour bands ([ColorBand]), per-column word rules ([WordRule]) and
 * any rule the writer adds by hand. Bands and word rules migrate into rules via
 * [ConditionalRules.fromBands] / [ConditionalRules.fromWordRules] as presets, so
 * the grid only ever evaluates one list.
 *
 * Storage is a versioned envelope `{"v":2,"rules":[...]}`; a legacy bare JSON
 * array of rule objects still decodes. A scope or operator this build does not
 * know is kept verbatim in [ConditionalRule.unknownScope] /
 * [ConditionalRule.unknownOperator], re-encoded exactly as read, and skipped at
 * evaluation time — a rule written by a newer build is never silently
 * downgraded, dropped, or misapplied.
 */

/** What a matching rule paints. */
enum class RuleScope {
    /** The condition cell itself. */
    CELL,
    /** Every cell in the condition column (evaluated row by row). */
    COLUMN,
    /** The whole row, when the condition column's cell matches. */
    ROW,
    /** Cells inside a row range; the condition column's cell, or every cell when no column is named. */
    RANGE
}

/** How a rule's condition compares a cell against its value. */
enum class RuleOperator {
    EQ, NEQ, GT, GTE, LT, LTE, CONTAINS,
    /** A date/datetime cell strictly before today. */
    OVERDUE,
    EMPTY, NOT_EMPTY,
    /** This cell's display equals another column's cell display in the same row. */
    MATCHES_COLUMN
}

data class ConditionalRule(
    val id: String = "",
    val scope: RuleScope = RuleScope.CELL,
    /** Stable column id the condition reads (and, except for ROW, the cell painted). */
    val columnId: String = "",
    /** The other column for [RuleOperator.MATCHES_COLUMN]. */
    val otherColumnId: String = "",
    /** Inclusive row bounds for [RuleScope.RANGE]; -1 leaves that end open. */
    val rangeStartRow: Int = -1,
    val rangeEndRow: Int = -1,
    val operator: RuleOperator = RuleOperator.EQ,
    /** The comparison value, as text; read numerically or as a date when both sides allow. */
    val value: String = "",
    val textColor: String = "",
    val fillColor: String = "",
    val bold: Boolean = false,
    val enabled: Boolean = true,
    /** Rules apply in ascending priority; a later rule overrides earlier ones per property. */
    val priority: Int = 0,
    /** Where the rule came from: "band", "word", or blank for a hand-written rule. */
    val preset: String = "",
    /** A word shown with the cell when the rule matches (the old word rules). */
    val word: String = "",
    /** A scope name this build does not know, kept verbatim; such rules never apply. */
    val unknownScope: String = "",
    /** An operator name this build does not know, kept verbatim; such rules never apply. */
    val unknownOperator: String = ""
)

data class RuleStyle(
    val textColor: String = "",
    val fillColor: String = "",
    val bold: Boolean = false,
    val word: String = ""
)

/** The styles one row earned: a row-wide style plus per-column-index cell styles. */
data class RuleEvaluation(
    val row: RuleStyle = RuleStyle(),
    val cells: Map<Int, RuleStyle> = emptyMap()
)

object ConditionalRules {

    /** The named band colours as hex, for migrated band presets. */
    private fun bandHex(color: BandColor): String = when (color) {
        BandColor.RED -> "#E4574F"
        BandColor.AMBER -> "#E7B24B"
        BandColor.BLUE -> "#5B8DEF"
        BandColor.GREEN -> "#4CB782"
        BandColor.PURPLE -> "#9B7BE0"
        BandColor.TEAL -> "#3FB3A6"
    }

    // ------------------------------------------------------------------ codec

    fun encode(rules: List<ConditionalRule>): String = MiniJson.write(
        MiniJson.obj(
            "v" to MiniJson.num(2),
            "rules" to MiniJson.arr(rules.map { rule ->
                MiniJson.obj(
                    "id" to MiniJson.str(rule.id),
                    // An unknown scope/operator goes back out exactly as it came in.
                    "scope" to MiniJson.str(rule.unknownScope.ifBlank { rule.scope.name }),
                    "columnId" to MiniJson.str(rule.columnId),
                    "otherColumnId" to MiniJson.str(rule.otherColumnId),
                    "rangeStartRow" to MiniJson.num(rule.rangeStartRow),
                    "rangeEndRow" to MiniJson.num(rule.rangeEndRow),
                    "operator" to MiniJson.str(rule.unknownOperator.ifBlank { rule.operator.name }),
                    "value" to MiniJson.str(rule.value),
                    "textColor" to MiniJson.str(rule.textColor),
                    "fillColor" to MiniJson.str(rule.fillColor),
                    "bold" to MiniJson.bool(rule.bold),
                    "enabled" to MiniJson.bool(rule.enabled),
                    "priority" to MiniJson.num(rule.priority),
                    "preset" to MiniJson.str(rule.preset),
                    "word" to MiniJson.str(rule.word)
                )
            })
        )
    )

    /**
     * Reads the v2 envelope or a legacy bare array. Anything unreadable decodes
     * as no rules rather than crashing a sheet open; entries that are not
     * objects are skipped, object entries always yield a rule (missing fields
     * take their defaults), and unknown scope/operator names are preserved.
     */
    fun decode(json: String?): List<ConditionalRule> {
        if (json.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() ?: return emptyList()
        val entries = when (parsed) {
            is JsonValue.Arr -> parsed.values
            is JsonValue.Obj -> (parsed.values["rules"] as? JsonValue.Arr)?.values ?: return emptyList()
            else -> return emptyList()
        }
        return entries.mapNotNull { entry ->
            val obj = entry as? JsonValue.Obj ?: return@mapNotNull null
            val fields = obj.values
            val scopeName = fields.text("scope")
            val operatorName = fields.text("operator", "op")
            val scope = RuleScope.entries.firstOrNull { it.name == scopeName }
            val operator = RuleOperator.entries.firstOrNull { it.name == operatorName }
            ConditionalRule(
                id = fields.text("id"),
                scope = scope ?: RuleScope.CELL,
                columnId = fields.text("columnId", "column", "col"),
                otherColumnId = fields.text("otherColumnId", "otherColumn", "other"),
                rangeStartRow = fields.int("rangeStartRow", "startRow", default = -1),
                rangeEndRow = fields.int("rangeEndRow", "endRow", default = -1),
                operator = operator ?: RuleOperator.EQ,
                value = fields.text("value"),
                textColor = fields.text("textColor"),
                fillColor = fields.text("fillColor"),
                bold = fields.bool("bold", default = false),
                enabled = fields.bool("enabled", default = true),
                priority = fields.int("priority", default = 0),
                preset = fields.text("preset"),
                word = fields.text("word"),
                unknownScope = if (scope == null) scopeName else "",
                unknownOperator = if (operator == null) operatorName else ""
            )
        }
    }

    private fun Map<String, JsonValue>.text(vararg keys: String): String {
        for (key in keys) {
            when (val value = this[key]) {
                is JsonValue.Str -> return value.value
                is JsonValue.Num -> return SheetTypes.canonicalNumber(value.value)
                is JsonValue.Bool -> return value.value.toString()
                else -> Unit
            }
        }
        return ""
    }

    private fun Map<String, JsonValue>.int(vararg keys: String, default: Int): Int {
        for (key in keys) {
            when (val value = this[key]) {
                is JsonValue.Num -> return value.value.toInt()
                is JsonValue.Str -> value.value.trim().toIntOrNull()?.let { return it }
                else -> Unit
            }
        }
        return default
    }

    private fun Map<String, JsonValue>.bool(key: String, default: Boolean): Boolean =
        when (val value = this[key]) {
            is JsonValue.Bool -> value.value
            is JsonValue.Str -> value.value.trim().lowercase().let {
                if (it == "true") true else if (it == "false") false else default
            }
            else -> default
        }

    // -------------------------------------------------------------- migration

    /**
     * Colour bands as row rules: at or above the band's percentage, paint the
     * row in the band's colour. Priority ascends with the threshold, so the
     * highest band a row reaches is applied last and wins — the same reading
     * [SheetMath.band] gave. A custom hex wins over the named colour.
     */
    fun fromBands(bands: List<ColorBand>, percentColumnId: String): List<ConditionalRule> =
        bands.filter { it.minPercent.isFinite() }
            .sortedBy { it.minPercent }.mapIndexed { index, band ->
            ConditionalRule(
                id = "band-${SheetTypes.canonicalNumber(band.minPercent)}",
                scope = RuleScope.ROW,
                columnId = percentColumnId,
                operator = RuleOperator.GTE,
                value = SheetTypes.canonicalNumber(band.minPercent),
                fillColor = band.custom?.takeIf { it.isNotBlank() } ?: bandHex(band.color),
                priority = index,
                preset = "band"
            )
        }

    /**
     * Per-column word rules as cell rules: at or above the rule's minimum, the
     * word appears with that column's cell.
     */
    fun fromWordRules(columns: List<SheetColumn>): List<ConditionalRule> =
        columns.mapIndexedNotNull { index, column ->
            val wordRule = column.wordRule ?: return@mapIndexedNotNull null
            if (wordRule.word.isBlank() || !wordRule.min.isFinite()) {
                return@mapIndexedNotNull null
            }
            ConditionalRule(
                id = "word-${column.id.ifBlank { index.toString() }}",
                scope = RuleScope.CELL,
                columnId = column.id,
                operator = RuleOperator.GTE,
                value = SheetTypes.canonicalNumber(wordRule.min),
                preset = "word",
                word = wordRule.word
            )
        }

    // ------------------------------------------------------------- evaluation

    /**
     * The styles [rowIndex] earns from [rules]. Disabled rules and rules with
     * an unknown scope/operator are skipped. The rest apply in ascending
     * priority (stable for equal priorities), each overriding earlier rules
     * per property: a non-blank text colour, fill colour or word replaces,
     * bold only ever adds. A rule naming a column that is not in [columns]
     * simply does not match.
     */
    fun evaluate(
        rules: List<ConditionalRule>,
        columns: List<SheetColumn>,
        rowIndex: Int,
        cells: List<TypedCell>,
        today: LocalDate = LocalDate.now()
    ): RuleEvaluation {
        var rowStyle = RuleStyle()
        val cellStyles = mutableMapOf<Int, RuleStyle>()

        fun cellAt(index: Int): TypedCell = cells.getOrElse(index) { TypedCell() }
        fun columnIndex(id: String): Int =
            if (id.isBlank()) -1 else columns.indexOfFirst { it.id == id }
        fun paint(index: Int, rule: ConditionalRule) {
            cellStyles[index] = merge(cellStyles[index] ?: RuleStyle(), rule)
        }

        for (rule in rules.filter { it.enabled && it.unknownScope.isBlank() && it.unknownOperator.isBlank() }
            .sortedBy { it.priority }) {
            when (rule.scope) {
                RuleScope.CELL, RuleScope.COLUMN -> {
                    val index = columnIndex(rule.columnId)
                    if (index < 0) continue
                    if (matches(rule, cellAt(index), columns, cells, today)) paint(index, rule)
                }
                RuleScope.ROW -> {
                    val index = columnIndex(rule.columnId)
                    if (index < 0) continue
                    if (!matches(rule, cellAt(index), columns, cells, today)) continue
                    rowStyle = merge(rowStyle, rule)
                    for (i in 0 until maxOf(columns.size, cells.size)) paint(i, rule)
                }
                RuleScope.RANGE -> {
                    if (rule.rangeStartRow != -1 && rowIndex < rule.rangeStartRow) continue
                    if (rule.rangeEndRow != -1 && rowIndex > rule.rangeEndRow) continue
                    if (rule.columnId.isBlank()) {
                        // No condition column: every cell is tested and painted on its own.
                        for (i in 0 until maxOf(columns.size, cells.size)) {
                            if (matches(rule, cellAt(i), columns, cells, today)) paint(i, rule)
                        }
                    } else {
                        val index = columnIndex(rule.columnId)
                        if (index < 0) continue
                        if (matches(rule, cellAt(index), columns, cells, today)) paint(index, rule)
                    }
                }
            }
        }
        return RuleEvaluation(row = rowStyle, cells = cellStyles)
    }

    private fun merge(base: RuleStyle, rule: ConditionalRule): RuleStyle = RuleStyle(
        textColor = rule.textColor.ifBlank { base.textColor },
        fillColor = rule.fillColor.ifBlank { base.fillColor },
        bold = base.bold || rule.bold,
        word = rule.word.ifBlank { base.word }
    )

    /** Whether [cell] satisfies [rule]'s condition. Never throws. */
    private fun matches(
        rule: ConditionalRule,
        cell: TypedCell,
        columns: List<SheetColumn>,
        cells: List<TypedCell>,
        today: LocalDate
    ): Boolean = when (rule.operator) {
        RuleOperator.EMPTY -> cell.empty
        RuleOperator.NOT_EMPTY -> !cell.empty
        RuleOperator.OVERDUE -> overdue(cell, today)
        RuleOperator.MATCHES_COLUMN -> {
            val otherIndex =
                if (rule.otherColumnId.isBlank()) -1
                else columns.indexOfFirst { it.id == rule.otherColumnId }
            if (otherIndex < 0) {
                false
            } else {
                val mine = SheetTypes.display(cell).trim()
                val theirs = SheetTypes.display(cells.getOrElse(otherIndex) { TypedCell() }).trim()
                mine.isNotEmpty() && theirs.isNotEmpty() && mine == theirs
            }
        }
        RuleOperator.CONTAINS ->
            rule.value.isNotBlank() &&
                SheetTypes.display(cell).contains(rule.value, ignoreCase = true)
        RuleOperator.EQ, RuleOperator.NEQ -> {
            val equal = equal(cell, rule.value)
            if (rule.operator == RuleOperator.EQ) equal else !equal
        }
        RuleOperator.GT, RuleOperator.GTE, RuleOperator.LT, RuleOperator.LTE -> {
            val comparison = compare(cell, rule.value) ?: return false
            when (rule.operator) {
                RuleOperator.GT -> comparison > 0
                RuleOperator.GTE -> comparison >= 0
                RuleOperator.LT -> comparison < 0
                else -> comparison <= 0
            }
        }
    }

    /** Numeric equality when both sides read as numbers, display equality otherwise. */
    private fun equal(cell: TypedCell, value: String): Boolean {
        val cellNumber = SheetTypes.numeric(cell)
        val valueNumber = SheetMath.parseNumber(value)
        return if (cellNumber != null && valueNumber != null) {
            cellNumber == valueNumber
        } else {
            SheetTypes.display(cell).trim().equals(value.trim(), ignoreCase = true)
        }
    }

    /**
     * Ordering for GT/GTE/LT/LTE: numeric when both sides read as numbers,
     * else chronological when both sides look like ISO dates/times, else null
     * (no match — text has no meaningful order here).
     */
    private fun compare(cell: TypedCell, value: String): Int? {
        val cellNumber = SheetTypes.numeric(cell)
        val valueNumber = SheetMath.parseNumber(value)
        if (cellNumber != null && valueNumber != null) return cellNumber.compareTo(valueNumber)

        val cellMoment = moment(cell.value) ?: moment(SheetTypes.display(cell))
        val valueMoment = moment(value)
        if (cellMoment != null && valueMoment != null) return cellMoment.compareTo(valueMoment)

        val cellTime = SheetTypes.parseTime(cell.value.trim())
        val valueTime = SheetTypes.parseTime(value.trim())
        if (cellTime != null && valueTime != null) return cellTime.compareTo(valueTime)

        return null
    }

    /** A date or datetime text as a moment; a bare date reads as its start of day. */
    private fun moment(text: String): LocalDateTime? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null
        SheetTypes.parseDateTime(cleaned)?.let { return it }
        return SheetTypes.parseDate(cleaned)?.atStartOfDay()
    }

    /** A date/datetime cell whose day is strictly before [today]. */
    private fun overdue(cell: TypedCell, today: LocalDate): Boolean {
        if (cell.empty || cell.unknown) return false
        val date = when (cell.type) {
            CellType.DATE -> SheetTypes.parseDate(cell.value)
            CellType.DATETIME -> SheetTypes.parseDateTime(cell.value)?.toLocalDate()
                ?: SheetTypes.parseDate(cell.value.substringBefore('T').substringBefore(' '))
            else -> null
        } ?: return false
        return date.isBefore(today)
    }
}
