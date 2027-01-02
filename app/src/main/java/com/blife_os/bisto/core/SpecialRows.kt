package com.blife_os.bisto.core

/**
 * The rows that are not typed in but worked out: a total, an average, a count, a share, a formula.
 *
 * A special row belongs to the table, not to one column: it names the columns it looks at, and it
 * works over the whole table rather than a chosen range, so a table that grows a row does not need
 * its totals re-pointed. Several can live in one table, in the order they were added.
 */
enum class SpecialKind { SUM, AVERAGE, COUNT, PERCENT, FORMULA }

enum class PercentMode { OF_TOTAL, OF_MAX, SHARE }

data class SpecialRow(
    val kind: SpecialKind,
    val label: String = "",
    /** Legacy positional columns; [columnIds] is the stable form (codec v2). */
    val columns: List<Int> = emptyList(),
    /** For [SpecialKind.FORMULA]: what to work out, written in the formula language. */
    val formula: String = "",
    val percentMode: PercentMode = PercentMode.OF_TOTAL,
    /**
     * The row's own expression. Shortcuts write a starting expression he can edit.
     * Stored with {columnId} references; displayed with {Column Name}.
     */
    val expression: String = "",
    /** A kind name this build does not know, kept verbatim instead of dropping the row. */
    val unknownKind: String = "",
    /** Stable column ids this row reads, parallel to the legacy [columns]. */
    val columnIds: List<String> = emptyList()
)

object SpecialRows {

    /**
     * The expression a shortcut fills in, by column name — the one reference scheme.
     * It is text he can edit, not a hidden behaviour.
     */
    fun template(kind: SpecialKind, columnName: String): String {
        val ref = if (columnName.isBlank()) "{Column}" else "{$columnName}"
        return when (kind) {
            SpecialKind.SUM -> "SUM($ref)"
            SpecialKind.AVERAGE -> "AVERAGE($ref)"
            SpecialKind.COUNT -> "COUNT($ref)"
            SpecialKind.PERCENT -> "PERCENT(SUM($ref), SUM($ref))"
            SpecialKind.FORMULA -> ""
        }
    }

    /** Legacy positional template, kept so old saved expressions still compare equal. */
    fun template(kind: SpecialKind, column: Int = 1): String = when (kind) {
        SpecialKind.SUM -> "SUM({$column})"
        SpecialKind.AVERAGE -> "AVERAGE({$column})"
        SpecialKind.COUNT -> "COUNT({$column})"
        SpecialKind.PERCENT -> "SUM({$column}) / SUM({$column}) * 100"
        SpecialKind.FORMULA -> ""
    }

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
        MiniJson.obj(
            "v" to MiniJson.num(SheetCodec.CODEC_VERSION),
            "rows" to MiniJson.arr(
                rows.map { row ->
                    MiniJson.obj(
                        "kind" to MiniJson.str(row.unknownKind.ifBlank { row.kind.name }),
                        "label" to MiniJson.str(row.label),
                        "columns" to MiniJson.arr(row.columns.map { MiniJson.num(it) }),
                        "columnIds" to MiniJson.arr(row.columnIds.map { MiniJson.str(it) }),
                        "formula" to MiniJson.str(row.formula),
                        "expression" to MiniJson.str(row.expression),
                        "percent" to MiniJson.str(row.percentMode.name)
                    )
                }
            )
        )
    )

    fun decode(json: String?): List<SpecialRow> {
        if (json.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(json) }.getOrNull() ?: return emptyList()
        val parsed = when (root) {
            is JsonValue.Arr -> root
            is JsonValue.Obj -> root.values["rows"] as? JsonValue.Arr ?: return emptyList()
            else -> return emptyList()
        }
        return parsed.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val kindName = (obj.values["kind"] as? JsonValue.Str)?.value.orEmpty()
            val kind = SpecialKind.entries.firstOrNull { it.name == kindName }
            SpecialRow(
                kind = kind ?: SpecialKind.FORMULA,
                label = (obj.values["label"] as? JsonValue.Str)?.value.orEmpty(),
                columns = (obj.values["columns"] as? JsonValue.Arr)?.values.orEmpty()
                    .mapNotNull { (it as? JsonValue.Num)?.value?.toInt() },
                formula = (obj.values["formula"] as? JsonValue.Str)?.value.orEmpty(),
                percentMode = (obj.values["percent"] as? JsonValue.Str)?.value
                    ?.let { name -> PercentMode.entries.firstOrNull { it.name == name } }
                    ?: PercentMode.OF_TOTAL,
                expression = (obj.values["expression"] as? JsonValue.Str)?.value.orEmpty(),
                unknownKind = if (kind == null) kindName else "",
                columnIds = (obj.values["columnIds"] as? JsonValue.Arr)?.values.orEmpty()
                    .mapNotNull { (it as? JsonValue.Str)?.value }
            )
        }
    }

    /**
     * What a special row reads out of the table, as text. Formula errors are
     * visible (#REF/#VALUE/#DIV0), never a silent zero. A non-formula row with
     * nothing to read draws nothing rather than a made-up zero.
     */
    fun value(
        row: SpecialRow,
        table: List<List<String>>,
        columns: List<SheetColumn> = emptyList()
    ): String {
        if (row.unknownKind.isNotBlank()) return ""
        val context = Formula.Context.fromTable(table, columns)
        if (usesExpression(row)) {
            return Formula.display(Formula.evaluate(row.expression, context))
        }
        if (row.kind == SpecialKind.FORMULA) {
            if (row.formula.isBlank()) return ""
            return Formula.display(Formula.evaluate(row.formula, context))
        }
        val indices = columnIndices(row, columns)
        val numbers = indices.map { column ->
            table.mapNotNull { cells -> SheetMath.parseNumber(cells.getOrNull(column).orEmpty()) }
        }
        val all = numbers.flatten()
        return when (row.kind) {
            SpecialKind.SUM -> if (all.isEmpty()) "" else trim(all.sum())
            SpecialKind.AVERAGE -> if (all.isEmpty()) "" else trim(all.average())
            SpecialKind.COUNT -> all.size.toString()
            SpecialKind.PERCENT -> when (row.percentMode) {
                PercentMode.OF_TOTAL -> {
                    val whole = table.flatMap { cells ->
                        cells.mapNotNull { SheetMath.parseNumber(it) }
                    }.sum()
                    if (whole == 0.0) ""
                    else numbers.map { column ->
                        trim(column.sum() / whole * 100.0) + "%"
                    }.joinToString(" · ")
                }
                PercentMode.OF_MAX -> {
                    numbers.map { column ->
                        val best = column.maxOrNull() ?: 0.0
                        val possible = best * table.size
                        if (possible == 0.0) "—" else trim(column.sum() / possible * 100.0) + "%"
                    }.joinToString(" · ")
                }
                PercentMode.SHARE -> {
                    val total = all.sum()
                    if (total == 0.0) "" else trim(all.sum() / total * 100.0) + "%"
                }
            }
            SpecialKind.FORMULA -> ""
        }
    }

    /** Column positions a row reads: stable ids first, legacy positions as fallback. */
    fun columnIndices(row: SpecialRow, columns: List<SheetColumn>): List<Int> {
        if (row.columnIds.isNotEmpty() && columns.isNotEmpty()) {
            return row.columnIds.mapNotNull { id ->
                columns.indexOfFirst { it.id == id }.takeIf { it >= 0 }
            }
        }
        return row.columns
    }

    private fun trim(value: Double): String =
        if (!value.isFinite()) "#VALUE"
        else if (value == value.toLong().toDouble() && kotlin.math.abs(value) < 1e15) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value)
        }
}

/**
 * The one formula language (Phase 5).
 *
 * References are written `{Column Name}` and stored as `{columnId}`, so a
 * rename never breaks a formula; legacy `{1}` (1-based) and `{0}` (0-based,
 * only when a {0} is present) still evaluate for old saved rows. The checker
 * and the evaluator share one parser, so they cannot disagree.
 *
 * Semantics, exactly as the help says:
 * - In a per-row formula column, `{Column}` is that row's cell.
 * - In a special/footer row (no current row), a bare `{Column}` is the
 *   column's total.
 * - `SUM/AVG/AVERAGE/COUNT/MIN/MAX({Column})` aggregate the whole column's
 *   numeric cells (real aggregation, not identity). With several arguments
 *   they aggregate those values.
 * - `IF(condition, a, b)`, comparisons `= <> < <= > >=`, `ROUND(x[, digits])`,
 *   `PERCENT(part, whole)` = part/whole*100.
 * - Errors are visible: `#REF` unknown column, `#VALUE` missing/non-numeric
 *   operand or bad syntax, `#DIV0` division by zero. Never a silent 0.
 */
object Formula {

    sealed interface Check {
        data object Ok : Check
        data class Problem(val reason: Issue, val detail: String = "") : Check
    }

    enum class Issue { UNKNOWN_COLUMN, MISSING_BRACKET, UNKNOWN_FUNCTION, EMPTY, BAD_NUMBER, WRONG_ARGUMENTS }

    sealed interface Result {
        data class Value(val value: Double) : Result
        data class Error(val code: String) : Result
    }

    /**
     * What a formula can read. [rowValues] is the current row by column id
     * (null entry = empty/non-numeric); [columnValues] is every numeric cell
     * per column id. [legacyTotals] serves old positional references.
     */
    data class Context(
        val columns: List<SheetColumn> = emptyList(),
        val rowValues: Map<String, Double?>? = null,
        val columnValues: Map<String, List<Double>> = emptyMap(),
        val legacyColumns: List<List<Double>> = emptyList()
    ) {
        companion object {
            fun fromTable(
                table: List<List<String>>,
                columns: List<SheetColumn> = emptyList()
            ): Context {
                val width = maxOf(columns.size, table.maxOfOrNull { it.size } ?: 0)
                val legacy = (0 until width).map { index ->
                    table.mapNotNull { SheetMath.parseNumber(it.getOrNull(index).orEmpty()) }
                }
                val byId = columns.mapIndexed { index, column ->
                    column.id to legacy.getOrElse(index) { emptyList() }
                }.toMap()
                return Context(columns = columns, columnValues = byId, legacyColumns = legacy)
            }
        }
    }

    private val functions = listOf("SUM", "AVG", "AVERAGE", "COUNT", "MIN", "MAX", "IF", "ROUND", "PERCENT")
    private val aggregates = setOf("SUM", "AVG", "AVERAGE", "COUNT", "MIN", "MAX")

    fun functions(): List<String> = functions

    /** Converts user text `{Name}` / legacy `{1}` to stored `{columnId}` form. */
    fun toStored(text: String, columns: List<SheetColumn>): String {
        val legacyBase = if (Regex("\\{\\s*0\\s*}").containsMatchIn(text)) 0 else 1
        return Regex("\\{([^}]*)}").replace(text) { match ->
            val ref = match.groupValues[1].trim()
            val byId = columns.firstOrNull { it.id == ref }
            val byName = columns.firstOrNull { it.name.equals(ref, ignoreCase = true) }
            val numeric = ref.toIntOrNull()
            val byIndex = numeric?.let { columns.getOrNull(it - legacyBase) }
            val column = byId ?: byName ?: byIndex
            if (column != null && column.id.isNotBlank()) "{${column.id}}" else match.value
        }
    }

    /** Converts stored `{columnId}` back to `{Current Name}` for display/editing. */
    fun toDisplay(text: String, columns: List<SheetColumn>): String =
        Regex("\\{([^}]*)}").replace(text) { match ->
            val ref = match.groupValues[1].trim()
            val column = columns.firstOrNull { it.id == ref }
            if (column != null) "{${column.name}}" else match.value
        }

    fun check(formula: String, columnNames: List<String>): Check =
        checkColumns(formula, columnNames.map { SheetColumn(it) })

    fun checkColumns(formula: String, columns: List<SheetColumn>): Check {
        val text = formula.trim()
        if (text.isEmpty()) return Check.Problem(Issue.EMPTY)
        if (text.count { it == '{' } != text.count { it == '}' } ||
            text.count { it == '(' } != text.count { it == ')' }
        ) {
            return Check.Problem(Issue.MISSING_BRACKET)
        }
        val legacyBase = if (Regex("\\{\\s*0\\s*}").containsMatchIn(text)) 0 else 1
        Regex("\\{([^}]*)}").findAll(text).forEach { match ->
            val ref = match.groupValues[1].trim()
            val numeric = ref.toIntOrNull()
            val known = when {
                columns.any { it.id == ref && ref.isNotBlank() } -> true
                columns.any { it.name.equals(ref, ignoreCase = true) } -> true
                numeric != null -> numeric - legacyBase in columns.indices ||
                    // Without column metadata a positional ref is accepted here
                    // and judged by the evaluator against the actual table.
                    columns.isEmpty()
                else -> false
            }
            if (!known) return Check.Problem(Issue.UNKNOWN_COLUMN, ref)
        }
        Regex("([A-Za-z]+)\\s*\\(").findAll(text).forEach { match ->
            val name = match.groupValues[1].uppercase()
            if (name !in functions) return Check.Problem(Issue.UNKNOWN_FUNCTION, name)
        }
        return try {
            Parser(text, Context(columns = columns), checkOnly = true).parseAll()
            Check.Ok
        } catch (e: FormulaException) {
            Check.Problem(e.issue, e.detail)
        } catch (e: StackOverflowError) {
            // Belt and braces behind the parser depth limit: malformed or
            // legacy text degrades to a visible problem, never a crash.
            Check.Problem(Issue.BAD_NUMBER)
        }
    }

    fun evaluate(formula: String, context: Context): Result {
        if (formula.isBlank()) return Result.Error("#VALUE")
        return try {
            val value = Parser(formula, context, checkOnly = false).parseAll()
            if (value.isFinite()) Result.Value(value) else Result.Error("#VALUE")
        } catch (e: FormulaException) {
            Result.Error(e.code)
        } catch (e: StackOverflowError) {
            Result.Error("#VALUE")
        }
    }

    fun display(result: Result): String = when (result) {
        is Result.Error -> result.code
        is Result.Value -> {
            val value = result.value
            if (!value.isFinite()) "#VALUE"
            else if (value == value.toLong().toDouble() && kotlin.math.abs(value) < 1e15) {
                value.toLong().toString()
            } else {
                String.format(java.util.Locale.US, "%.2f", value)
            }
        }
    }

    /** Legacy entry: totals keyed by the index written in the formula. */
    fun value(formula: String, totals: Map<Int, Double>): String {
        if (formula.isBlank()) return ""
        val width = (totals.keys.maxOrNull() ?: -1) + 1
        val legacy = (0 until width).map { index ->
            listOfNotNull(totals[index] ?: totals[index + 1])
        }
        // Bare refs read totals; aggregates over a single total stay honest
        // only for SUM — with no table, AVG/COUNT/MIN/MAX of one total is
        // that total, which is what the legacy caller can support.
        return display(evaluate(formula, Context(legacyColumns = legacy)))
    }

    /** Deepest nesting a formula may use; far past anything hand-written. */
    private const val MAX_DEPTH = 100

    private class FormulaException(
        val code: String,
        val issue: Issue = Issue.BAD_NUMBER,
        val detail: String = ""
    ) : Exception(code)

    private class Parser(
        private val text: String,
        private val context: Context,
        private val checkOnly: Boolean
    ) {
        private var at = 0
        private var depth = 0
        private val legacyBase =
            if (Regex("\\{\\s*0\\s*}").containsMatchIn(text)) 0 else 1

        fun parseAll(): Double {
            val value = comparison()
            skipSpace()
            if (at < text.length) throw FormulaException("#VALUE")
            return value
        }

        private fun comparison(): Double {
            var value = expression()
            while (true) {
                skipSpace()
                val op = when {
                    take("<=") -> "<="
                    take(">=") -> ">="
                    take("<>") -> "<>"
                    take("=") -> "="
                    take("<") -> "<"
                    take(">") -> ">"
                    else -> return value
                }
                val right = expression()
                value = when (op) {
                    "=" -> if (value == right) 1.0 else 0.0
                    "<>" -> if (value != right) 1.0 else 0.0
                    "<" -> if (value < right) 1.0 else 0.0
                    "<=" -> if (value <= right) 1.0 else 0.0
                    ">" -> if (value > right) 1.0 else 0.0
                    else -> if (value >= right) 1.0 else 0.0
                }
            }
        }

        private fun expression(): Double {
            var value = term()
            while (true) {
                skipSpace()
                when {
                    take("+") -> value += term()
                    take("-") -> value -= term()
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                skipSpace()
                when {
                    take("*") -> value *= factor()
                    take("/") -> {
                        val divisor = factor()
                        if (divisor == 0.0 && !checkOnly) {
                            throw FormulaException("#DIV0")
                        }
                        value = if (divisor == 0.0) 0.0 else value / divisor
                    }
                    take("%") -> {
                        val divisor = factor()
                        if (divisor == 0.0 && !checkOnly) {
                            throw FormulaException("#DIV0")
                        }
                        value = if (divisor == 0.0) 0.0 else value % divisor
                    }
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            // "((((…" or "----…" thousands deep (typed, pasted or legacy)
            // used to recurse until StackOverflowError and crash the sheet
            // on open. Past this depth it is simply a bad formula.
            if (++depth > MAX_DEPTH) throw FormulaException("#VALUE", Issue.BAD_NUMBER)
            try {
                return factorInner()
            } finally {
                depth--
            }
        }

        private fun factorInner(): Double {
            skipSpace()
            if (at >= text.length) throw FormulaException("#VALUE")
            when {
                take("(") -> {
                    val value = comparison()
                    skipSpace()
                    if (!take(")")) {
                        throw FormulaException("#VALUE", Issue.MISSING_BRACKET)
                    }
                    return value
                }
                take("-") -> return -factor()
                take("+") -> return factor()
                text[at] == '{' -> return referenceValue(readReference())
            }
            val word = peekWord()
            if (word != null) {
                val name = word.uppercase()
                if (name !in functions) {
                    throw FormulaException("#VALUE", Issue.UNKNOWN_FUNCTION, word)
                }
                at += word.length
                skipSpace()
                if (!take("(")) throw FormulaException("#VALUE", Issue.MISSING_BRACKET)
                return callFunction(name)
            }
            val start = at
            while (at < text.length && (text[at].isDigit() || text[at] == '.')) at++
            if (start == at) throw FormulaException("#VALUE")
            return text.substring(start, at).toDoubleOrNull()
                ?: throw FormulaException("#VALUE", Issue.BAD_NUMBER)
        }

        private fun callFunction(name: String): Double {
            // Aggregate over a whole column: SUM({Column}).
            skipSpace()
            if (name in aggregates && at < text.length && text[at] == '{') {
                val ref = readReference()
                skipSpace()
                if (take(")")) {
                    return aggregate(name, columnNumbers(ref))
                }
                // Otherwise it is an expression starting with a reference;
                // rewind is complex, so evaluate it as a value argument.
                val first = referenceValue(ref)
                val rest = mutableListOf(first)
                while (take(",")) rest += comparison()
                if (!take(")")) throw FormulaException("#VALUE", Issue.MISSING_BRACKET)
                return aggregate(name, rest)
            }
            val args = mutableListOf<Double>()
            skipSpace()
            if (!take(")")) {
                args += comparison()
                while (take(",")) args += comparison()
                if (!take(")")) throw FormulaException("#VALUE", Issue.MISSING_BRACKET)
            }
            return when (name) {
                in aggregates -> aggregate(name, args)
                "IF" -> {
                    if (args.size != 3) {
                        throw FormulaException("#VALUE", Issue.WRONG_ARGUMENTS, name)
                    }
                    if (args[0] != 0.0) args[1] else args[2]
                }
                "ROUND" -> {
                    if (args.size !in 1..2) {
                        throw FormulaException("#VALUE", Issue.WRONG_ARGUMENTS, name)
                    }
                    val digits = args.getOrNull(1)?.toInt() ?: 0
                    val factor = Math.pow(10.0, digits.toDouble())
                    Math.round(args[0] * factor) / factor
                }
                "PERCENT" -> {
                    if (args.size != 2) {
                        throw FormulaException("#VALUE", Issue.WRONG_ARGUMENTS, name)
                    }
                    if (args[1] == 0.0 && !checkOnly) throw FormulaException("#DIV0")
                    if (args[1] == 0.0) 0.0 else args[0] / args[1] * 100.0
                }
                else -> throw FormulaException("#VALUE", Issue.UNKNOWN_FUNCTION, name)
            }
        }

        private fun aggregate(name: String, values: List<Double>): Double = when (name) {
            "SUM" -> values.sum()
            "COUNT" -> values.size.toDouble()
            "AVG", "AVERAGE" -> {
                if (values.isEmpty()) {
                    if (checkOnly) 0.0 else throw FormulaException("#VALUE")
                } else {
                    values.average()
                }
            }
            "MIN" -> values.minOrNull()
                ?: if (checkOnly) 0.0 else throw FormulaException("#VALUE")
            "MAX" -> values.maxOrNull()
                ?: if (checkOnly) 0.0 else throw FormulaException("#VALUE")
            else -> throw FormulaException("#VALUE", Issue.UNKNOWN_FUNCTION, name)
        }

        private fun readReference(): String {
            // Caller has verified text[at] == '{'.
            val close = text.indexOf('}', at)
            if (close < 0) throw FormulaException("#VALUE", Issue.MISSING_BRACKET)
            val ref = text.substring(at + 1, close).trim()
            at = close + 1
            return ref
        }

        private fun resolveColumn(ref: String): SheetColumn? {
            context.columns.firstOrNull { it.id == ref && ref.isNotBlank() }?.let { return it }
            context.columns.firstOrNull { it.name.equals(ref, ignoreCase = true) }?.let { return it }
            val numeric = ref.toIntOrNull() ?: return null
            return context.columns.getOrNull(numeric - legacyBase)
        }

        private fun columnNumbers(ref: String): List<Double> {
            val column = resolveColumn(ref)
            if (column != null) {
                return context.columnValues[column.id].orEmpty()
            }
            val numeric = ref.toIntOrNull()
            if (numeric != null) {
                val index = numeric - legacyBase
                if (index in context.legacyColumns.indices) {
                    return context.legacyColumns[index]
                }
            }
            if (checkOnly) return emptyList()
            throw FormulaException("#REF", Issue.UNKNOWN_COLUMN, ref)
        }

        private fun referenceValue(ref: String): Double {
            val column = resolveColumn(ref)
            if (column != null) {
                val row = context.rowValues
                if (row != null) {
                    val value = row[column.id]
                    if (value == null) {
                        if (checkOnly) return 0.0
                        throw FormulaException("#VALUE")
                    }
                    return value
                }
                // No current row: a bare reference is the column total.
                return context.columnValues[column.id].orEmpty().sum()
            }
            val numeric = ref.toIntOrNull()
            if (numeric != null) {
                val index = numeric - legacyBase
                if (index in context.legacyColumns.indices) {
                    return context.legacyColumns[index].sum()
                }
            }
            if (checkOnly) return 0.0
            throw FormulaException("#REF", Issue.UNKNOWN_COLUMN, ref)
        }

        private fun peekWord(): String? {
            var end = at
            while (end < text.length && text[end].isLetter()) end++
            return if (end == at) null else text.substring(at, end)
        }

        private fun skipSpace() {
            while (at < text.length && text[at].isWhitespace()) at++
        }

        private fun take(token: String): Boolean {
            skipSpace()
            if (text.startsWith(token, at)) {
                at += token.length
                return true
            }
            return false
        }
    }
}
