package com.blife_os.bisto.core

/**
 * How a sheet's columns, cells and colour bands are stored.
 *
 * A column carries a kind, because a grid needs to know which cells the writer types in and which
 * ones the app works out: the percentage in an Exames sheet is a column like any other on screen,
 * but it has no cell to edit. Old sheets stored a bare list of names; those decode as editable
 * columns, so a sheet made in 0.11.1 opens unchanged.
 */
enum class ColumnKind {
    TEXT, NUMBER, WEIGHT,
    /** This row's mark as a percentage of its own maximum. */
    PERCENT,
    /** This row's share of the column's total. */
    SHARE,
    /** The column's total, printed under it. */
    SUM,
    /** The column's average, printed under it. */
    AVERAGE,
    /** How many rows carry a value in this column, printed under it. */
    COUNT,
    /** A sum of other columns' totals, worked out by an operation he picks. */
    FORMULA
}

/** What a cell in a column is allowed to hold. */
enum class ColumnRule { ANY, NUMBER, TEXT, EMOJI, PERCENT, CHOICES }

/** The operations a formula column can use. */
enum class FormulaOp { PLUS, MINUS, TIMES, DIVIDE }

/** "If the value reaches this, write this word" - a word that appears by itself. */
data class WordRule(val min: Double, val word: String)

data class SheetColumn(
    val name: String,
    val kind: ColumnKind = ColumnKind.TEXT,
    /** What may be typed in it. */
    val rule: ColumnRule = ColumnRule.ANY,
    /** The words he allows when the rule is CHOICES. */
    val choices: List<String> = emptyList(),
    /** The columns a formula reads, by their position in the sheet. */
    val formula: List<Int> = emptyList(),
    val formulaOp: FormulaOp = FormulaOp.PLUS,
    /** A word that appears in the cell when the value reaches [WordRule.min]. */
    val wordRule: WordRule? = null
) {
    /** True when the cell holds a number the app works out, so there is nothing to type in it. */
    val computed: Boolean
        get() = kind == ColumnKind.PERCENT || kind == ColumnKind.SHARE

    /** True when the column prints a value under the last row instead of beside it. */
    val footer: Boolean
        get() = kind == ColumnKind.SUM || kind == ColumnKind.AVERAGE ||
            kind == ColumnKind.COUNT || kind == ColumnKind.FORMULA
}

object SheetCodec {

    fun defaultColumns(
        type: SheetType,
        subject: String,
        exam: String,
        score: String,
        max: String,
        percent: String,
        weight: String = "Weight"
    ): List<SheetColumn> = when (type) {
        // No header row and three plain columns, the way he asked for it.
        SheetType.SIMPLE -> listOf(
            SheetColumn("A", ColumnKind.TEXT),
            SheetColumn("B", ColumnKind.NUMBER),
            SheetColumn("C", ColumnKind.TEXT)
        )
        SheetType.EXAMES -> listOf(
            SheetColumn(subject, ColumnKind.TEXT),
            SheetColumn(exam, ColumnKind.TEXT),
            SheetColumn(score, ColumnKind.NUMBER),
            SheetColumn(max, ColumnKind.NUMBER),
            SheetColumn(percent, ColumnKind.PERCENT)
        )
        SheetType.WEIGHTED -> listOf(
            SheetColumn(subject, ColumnKind.TEXT),
            SheetColumn(score, ColumnKind.NUMBER),
            SheetColumn(max, ColumnKind.NUMBER),
            SheetColumn(weight, ColumnKind.WEIGHT),
            SheetColumn(percent, ColumnKind.PERCENT)
        )
        SheetType.BER -> listOf(
            SheetColumn(exam, ColumnKind.TEXT),
            SheetColumn(score, ColumnKind.NUMBER),
            SheetColumn(percent, ColumnKind.SHARE)
        )
    }

    fun encodeColumns(columns: List<SheetColumn>): String = MiniJson.write(
        MiniJson.arr(
            columns.map { column ->
                MiniJson.obj(
                    "name" to MiniJson.str(column.name),
                    "kind" to MiniJson.str(column.kind.name),
                    "rule" to MiniJson.str(column.rule.name),
                    "choices" to MiniJson.arr(column.choices.map { MiniJson.str(it) }),
                    "formula" to MiniJson.arr(column.formula.map { MiniJson.num(it) }),
                    "op" to MiniJson.str(column.formulaOp.name),
                    "wordMin" to (column.wordRule?.let { MiniJson.num(it.min) } ?: JsonValue.Null),
                    "word" to MiniJson.str(column.wordRule?.word.orEmpty())
                )
            }
        )
    )

    fun decodeColumns(json: String?): List<SheetColumn> {
        if (json.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr ?: return emptyList()
        return parsed.values.mapNotNull { item ->
            when (item) {
                // A column saved before kinds existed.
                is JsonValue.Str -> SheetColumn(item.value, ColumnKind.TEXT)
                is JsonValue.Obj -> {
                    val name = (item.values["name"] as? JsonValue.Str)?.value ?: return@mapNotNull null
                    val kind = (item.values["kind"] as? JsonValue.Str)?.value
                        ?.let { value -> ColumnKind.entries.firstOrNull { it.name == value } }
                        ?: ColumnKind.TEXT
                    val rule = (item.values["rule"] as? JsonValue.Str)?.value
                        ?.let { value -> ColumnRule.entries.firstOrNull { it.name == value } }
                        ?: ColumnRule.ANY
                    val choices = (item.values["choices"] as? JsonValue.Arr)?.values.orEmpty()
                        .mapNotNull { (it as? JsonValue.Str)?.value }
                    val formula = (item.values["formula"] as? JsonValue.Arr)?.values.orEmpty()
                        .mapNotNull { (it as? JsonValue.Num)?.value?.toInt() }
                    val op = (item.values["op"] as? JsonValue.Str)?.value
                        ?.let { value -> FormulaOp.entries.firstOrNull { it.name == value } }
                        ?: FormulaOp.PLUS
                    val wordMin = (item.values["wordMin"] as? JsonValue.Num)?.value
                    val word = (item.values["word"] as? JsonValue.Str)?.value.orEmpty()
                    SheetColumn(
                        name = name,
                        kind = kind,
                        rule = rule,
                        choices = choices,
                        formula = formula,
                        formulaOp = op,
                        wordRule = if (wordMin != null && word.isNotBlank()) WordRule(wordMin, word) else null
                    )
                }
                else -> null
            }
        }
    }

    fun encodeStrings(values: List<String>): String =
        MiniJson.write(MiniJson.arr(values.map { MiniJson.str(it) }))

    fun decodeStrings(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr ?: return emptyList()
        return parsed.values.mapNotNull { (it as? JsonValue.Str)?.value }
    }

    fun encodeBands(bands: List<ColorBand>): String = MiniJson.write(
        MiniJson.arr(
            bands.map { band ->
                MiniJson.obj(
                    "min" to MiniJson.num(band.minPercent),
                    "color" to MiniJson.str(band.color.name),
                    "hex" to MiniJson.str(band.custom.orEmpty())
                )
            }
        )
    )

    fun decodeBands(json: String?): List<ColorBand> {
        if (json.isNullOrBlank()) return SheetMath.defaultBands()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr
            ?: return SheetMath.defaultBands()
        val bands = parsed.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val min = (obj.values["min"] as? JsonValue.Num)?.value ?: return@mapNotNull null
            val color = (obj.values["color"] as? JsonValue.Str)?.value
                ?.let { name -> BandColor.entries.firstOrNull { it.name == name } }
                ?: return@mapNotNull null
            val custom = (obj.values["hex"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
            ColorBand(min, color, custom)
        }
        return bands.ifEmpty { SheetMath.defaultBands() }
    }
}

/**
 * What a column accepts as he types. Each rule keeps the cell to its own kind of answer, and a
 * half-typed number is still allowed through: refusing "1" because it is not yet "12" would make
 * the field impossible to use.
 */
object ColumnRules {

    fun accept(rule: ColumnRule, typed: String, choices: List<String>): String {
        val value = typed
        return when (rule) {
            ColumnRule.ANY -> value
            ColumnRule.NUMBER, ColumnRule.PERCENT -> {
                if (value.isEmpty()) ""
                else {
                    val cleaned = value.replace(",", ".")
                    val allowedChars = cleaned.all { it.isDigit() || it == '.' || it == '-' || it == '%' }
                    if (allowedChars) cleaned else value.dropLast(1)
                }
            }
            ColumnRule.EMOJI -> {
                if (value.isEmpty()) "" else if (value.codePoints().allMatch { it.isEmoji() }) value
                else value.dropLast(Character.charCount(value.codePointBefore(value.length)))
            }
            ColumnRule.TEXT -> {
                // Text only: no digits at all, so a mark cannot slip into a name column.
                if (value.any { it.isDigit() }) value.dropLast(1) else value
            }
            ColumnRule.CHOICES -> value
        }
    }

    /** The choices a cell may end up holding, for the picker shown when a cell is tapped. */
    fun matchingChoices(choices: List<String>, typed: String): List<String> =
        if (typed.isBlank()) choices else choices.filter { it.startsWith(typed, ignoreCase = true) }
}

private fun Int.isEmoji(): Boolean {
    val block = Character.UnicodeBlock.of(this) ?: return false
    return block == Character.UnicodeBlock.EMOTICONS ||
        block == Character.UnicodeBlock.MISCELLANEOUS_SYMBOLS ||
        block == Character.UnicodeBlock.MISCELLANEOUS_SYMBOLS_AND_PICTOGRAPHS ||
        block == Character.UnicodeBlock.TRANSPORT_AND_MAP_SYMBOLS ||
        block == Character.UnicodeBlock.DINGBATS ||
        block == Character.UnicodeBlock.MISCELLANEOUS_SYMBOLS_AND_ARROWS
}
