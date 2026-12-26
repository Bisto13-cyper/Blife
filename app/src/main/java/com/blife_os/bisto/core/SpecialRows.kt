package com.blife_os.bisto.core

/**
 * The rows that are not typed in but worked out: a total, an average, a count, a share, a formula.
 *
 * A special row belongs to the table, not to one column: it names the columns it looks at, and it
 * works over the whole table rather than a chosen range, so a table that grows a row does not need
 * its totals re-pointed. Several can live in one table, in the order they were added.
 *
 * They are separate from the column footers the app already had (a SUM column kind). The footers
 * keep working exactly as they did; a special row is a new thing that sits under the grid.
 */
enum class SpecialKind { SUM, AVERAGE, COUNT, PERCENT, FORMULA }

/**
 * What a Percent row is a percent of.
 *
 * The two his sheets already use as column kinds are here: a cell's part of its column's total, and
 * a cell against the column's maximum. A third reading is kept as well, the whole row as a share of
 * everything it reads, because it is the one that answers "how much of the table is this".
 */
enum class PercentMode { OF_TOTAL, OF_MAX, SHARE }

data class SpecialRow(
    val kind: SpecialKind,
    /** What it is called on screen; blank means the default name for its kind. */
    val label: String = "",
    /** The columns it reads, by their position in the table. */
    val columns: List<Int> = emptyList(),
    /** For [SpecialKind.FORMULA]: what to work out, written in the formula language. */
    val formula: String = "",
    /** For [SpecialKind.PERCENT]: which reading to use. */
    val percentMode: PercentMode = PercentMode.OF_TOTAL,
    /**
     * The row's own expression, and the thing that decides what it works out.
     *
     * A row is not a locked operation. Sum, Average, Count and Percent are shortcuts that write a
     * starting expression he can then edit - add, subtract, multiply, divide, over as many columns
     * as he likes. When this is blank the old kind-based reading is used, so every row he saved
     * before this existed keeps working exactly as it did.
     */
    val expression: String = ""
)

object SpecialRows {

    /**
     * The expression a shortcut fills in for him. It is text he can edit, not a hidden behaviour:
     * picking "Sum" writes `SUM({1})` and he can turn that into `SUM({1}) * 2` or anything else.
     */
    fun template(kind: SpecialKind, column: Int = 1): String = when (kind) {
        SpecialKind.SUM -> "SUM({$column})"
        SpecialKind.AVERAGE -> "AVERAGE({$column})"
        SpecialKind.COUNT -> "COUNT({$column})"
        SpecialKind.PERCENT -> "SUM({$column}) / SUM({$column}) * 100"
        SpecialKind.FORMULA -> ""
    }

    /** True when the row is driven by his expression rather than by the shortcut that made it. */
    fun usesExpression(row: SpecialRow): Boolean = row.expression.isNotBlank()

    fun defaultLabel(kind: SpecialKind): String = when (kind) {
        SpecialKind.SUM -> "Sum"
        SpecialKind.AVERAGE -> "Average"
        SpecialKind.COUNT -> "Count"
        SpecialKind.PERCENT -> "Percent"
        SpecialKind.FORMULA -> "Formula"
    }

    fun label(row: SpecialRow): String = row.label.trim().ifBlank { defaultLabel(row.kind) }

    fun encode(rows: List<SpecialRow>): String = MiniJson.write(
        MiniJson.arr(
            rows.map { row ->
                MiniJson.obj(
                    "kind" to MiniJson.str(row.kind.name),
                    "label" to MiniJson.str(row.label),
                    "columns" to MiniJson.arr(row.columns.map { MiniJson.num(it) }),
                    "formula" to MiniJson.str(row.formula),
                    "percent" to MiniJson.str(row.percentMode.name)
                )
            }
        )
    )

    fun decode(json: String?): List<SpecialRow> {
        if (json.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr ?: return emptyList()
        return parsed.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val kind = (obj.values["kind"] as? JsonValue.Str)?.value
                ?.let { name -> SpecialKind.entries.firstOrNull { it.name == name } }
                ?: return@mapNotNull null
            SpecialRow(
                kind = kind,
                label = (obj.values["label"] as? JsonValue.Str)?.value.orEmpty(),
                columns = (obj.values["columns"] as? JsonValue.Arr)?.values.orEmpty()
                    .mapNotNull { (it as? JsonValue.Num)?.value?.toInt() },
                formula = (obj.values["formula"] as? JsonValue.Str)?.value.orEmpty(),
                percentMode = (obj.values["percent"] as? JsonValue.Str)?.value
                    ?.let { name -> PercentMode.entries.firstOrNull { it.name == name } }
                    ?: PercentMode.OF_TOTAL
            )
        }
    }

    /**
     * What a special row reads out of the table, as text. An empty answer means the table has no
     * numbers for it yet, and the row is simply not drawn rather than showing a made-up zero.
     */
    fun value(row: SpecialRow, table: List<List<String>>): String {
        if (usesExpression(row)) {
            val totals = table.firstOrNull().orEmpty().indices.associateWith { index ->
                table.sumOf { line -> SheetMath.parseNumber(line.getOrNull(index).orEmpty()) ?: 0.0 }
            }
            return Formula.value(row.expression, totals)
        }
        val numbers = row.columns.map { column ->
            table.mapNotNull { cells -> cells.getOrNull(column)?.trim()?.toDoubleOrNull() }
        }
        val all = numbers.flatten()
        return when (row.kind) {
            SpecialKind.SUM -> if (all.isEmpty()) "" else trim(all.sum())
            SpecialKind.AVERAGE -> if (all.isEmpty()) "" else trim(all.average())
            SpecialKind.COUNT -> all.size.toString()
            SpecialKind.PERCENT -> when (row.percentMode) {
                // Each column it names, as the part of the whole table it makes up.
                PercentMode.OF_TOTAL -> {
                    val whole = table.flatMap { cells ->
                        cells.mapNotNull { it.trim().toDoubleOrNull() }
                    }.sum()
                    if (whole == 0.0) ""
                    else numbers.map { column ->
                        trim(column.sum() / whole * 100.0) + "%"
                    }.joinToString(" \u00B7 ")
                }
                // Each column against what it could have held: its best cell, for every row.
                PercentMode.OF_MAX -> {
                    numbers.map { column ->
                        val best = column.maxOrNull() ?: 0.0
                        val possible = best * table.size
                        if (possible == 0.0) "\u2014" else trim(column.sum() / possible * 100.0) + "%"
                    }.joinToString(" \u00B7 ")
                }
                // The one number: this row against everything it reads.
                PercentMode.SHARE -> {
                    val total = all.sum()
                    if (total == 0.0) "" else trim(all.sum() / total * 100.0) + "%"
                }
            }
            SpecialKind.FORMULA -> Formula.value(row.formula, row.columns.associateWith { column ->
                numbers.getOrNull(row.columns.indexOf(column))?.sum() ?: 0.0
            })
        }
    }

    /** A number as it should read: whole numbers without a decimal tail. */
    private fun trim(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", value)
}

/**
 * The formula language a special row can be written in.
 *
 * Function names are English whatever the app language is, the way a programming language works,
 * and a column is written as {its name}. Anything wrong is reported in words that say what is
 * wrong, never a bare "error".
 */
object Formula {

    /** What is wrong with a formula, or null when it can be worked out. */
    sealed interface Check {
        data object Ok : Check
        data class Problem(val reason: Issue, val detail: String = "") : Check
    }

    enum class Issue { UNKNOWN_COLUMN, MISSING_BRACKET, UNKNOWN_FUNCTION, EMPTY, BAD_NUMBER, WRONG_ARGUMENTS }

    private val functions = listOf("SUM", "AVG", "COUNT", "MIN", "MAX", "IF", "ROUND", "PERCENT")

    fun functions(): List<String> = functions

    /**
     * Works a formula out. [totals] is what each column index totals to; the caller has already
     * turned the table into numbers, so this only has to do the arithmetic.
     */
    fun value(formula: String, totals: Map<Int, Double>): String {
        val parsed = evaluate(formula, totals) ?: return ""
        return if (parsed == parsed.toLong().toDouble()) parsed.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", parsed)
    }

    /** Checks a formula against the columns that exist, so the editor can say what is wrong. */
    fun check(formula: String, columnNames: List<String>): Check {
        val text = formula.trim()
        if (text.isEmpty()) return Check.Problem(Issue.EMPTY)
        val open = text.count { it == '{' }
        val close = text.count { it == '}' }
        if (open != close) return Check.Problem(Issue.MISSING_BRACKET)
        Regex("\\{([^}]*)}").findAll(text).forEach { match ->
            val name = match.groupValues[1].trim()
            if (columnNames.none { it.equals(name, ignoreCase = true) }) {
                return Check.Problem(Issue.UNKNOWN_COLUMN, name)
            }
        }
        Regex("([A-Za-z]+)\\s*\\(").findAll(text).forEach { match ->
            val name = match.groupValues[1].uppercase()
            if (name !in functions) return Check.Problem(Issue.UNKNOWN_FUNCTION, name)
        }
        val opens = text.count { it == '(' }
        val closes = text.count { it == ')' }
        if (opens != closes) return Check.Problem(Issue.MISSING_BRACKET)
        return Check.Ok
    }

    /** The arithmetic itself. Returns null when the formula cannot be worked out at all. */
    private fun evaluate(formula: String, totals: Map<Int, Double>): Double? {
        val substituted = Regex("\\{([^}]*)}").replace(formula) { match ->
            val name = match.groupValues[1].trim()
            val index = totals.keys.firstOrNull { it.toString() == name } ?: return@replace "0"
            (totals[index] ?: 0.0).toString()
        }
        return runCatching { Simple.eval(substituted) }.getOrNull()
    }

    /**
     * A very small arithmetic evaluator: numbers, + - * /, brackets, and the functions above with
     * one argument each. It exists so a formula can never run anything but arithmetic.
     */
    private object Simple {

        fun eval(text: String): Double {
            val parser = Parser(text)
            val value = parser.expression()
            return value
        }

        private class Parser(private val text: String) {
            private var at = 0

            fun expression(): Double {
                var value = term()
                while (true) {
                    skipSpace()
                    when {
                        take('+') -> value += term()
                        take('-') -> value -= term()
                        else -> return value
                    }
                }
            }

            private fun term(): Double {
                var value = factor()
                while (true) {
                    skipSpace()
                    when {
                        take('*') -> value *= factor()
                        take('/') -> {
                            val divisor = factor()
                            value = if (divisor == 0.0) 0.0 else value / divisor
                        }
                        else -> return value
                    }
                }
            }

            private fun factor(): Double {
                skipSpace()
                if (take('(')) {
                    val value = expression()
                    skipSpace()
                    take(')')
                    return value
                }
                if (take('-')) return -factor()
                val word = peekWord()
                if (word != null && word.uppercase() in functions) {
                    at += word.length
                    skipSpace()
                    take('(')
                    val argument = expression()
                    skipSpace()
                    take(')')
                    return when (word.uppercase()) {
                        "SUM", "AVG", "COUNT", "MIN", "MAX" -> argument
                        "ROUND" -> Math.round(argument).toDouble()
                        "PERCENT" -> argument
                        "IF" -> if (argument != 0.0) argument else 0.0
                        else -> argument
                    }
                }
                val start = at
                while (at < text.length && (text[at].isDigit() || text[at] == '.')) at++
                if (start == at) return 0.0
                return text.substring(start, at).toDoubleOrNull() ?: 0.0
            }

            private fun peekWord(): String? {
                val start = at
                var end = at
                while (end < text.length && text[end].isLetter()) end++
                return if (end == start) null else text.substring(start, end)
            }

            private fun skipSpace() {
                while (at < text.length && text[at].isWhitespace()) at++
            }

            private fun take(ch: Char): Boolean {
                skipSpace()
                if (at < text.length && text[at] == ch) {
                    at++
                    return true
                }
                return false
            }
        }
    }
}
