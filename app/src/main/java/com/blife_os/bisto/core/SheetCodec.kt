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
    val wordRule: WordRule? = null,
    /**
     * Enum names this build does not know, kept verbatim so a column written by a newer
     * build is never silently downgraded and lost on the next save (Phase 4 codec
     * groundwork; Phase 5 replaces this with the typed envelope).
     */
    val unknownKind: String = "",
    val unknownRule: String = "",
    val unknownOp: String = "",
    /** Stable identity (codec v2). Blank on legacy columns until first load assigns one. */
    val id: String = "",
    /** Typed-cell type; null means derive from kind/rule, as legacy columns do. */
    val type: CellType? = null,
    /** Per-row formula (type FORMULA), stored with {columnId} references. */
    val formulaExpr: String = "",
    /** A cell-type name this build does not know, kept verbatim. */
    val unknownType: String = ""
) {
    /** The type cells in this column hold, deriving the legacy reading when unset. */
    val effectiveType: CellType
        get() = type ?: when {
            rule == ColumnRule.CHOICES -> CellType.SELECT
            kind == ColumnKind.NUMBER || kind == ColumnKind.WEIGHT -> CellType.NUMBER
            kind == ColumnKind.PERCENT || kind == ColumnKind.SHARE -> CellType.PROGRESS
            else -> CellType.TEXT
        }

    /** True when the cell holds a number the app works out, so there is nothing to type in it. */
    val computed: Boolean
        get() = kind == ColumnKind.PERCENT || kind == ColumnKind.SHARE ||
            effectiveType == CellType.FORMULA || effectiveType == CellType.CREATED_TIME ||
            effectiveType == CellType.LAST_MODIFIED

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

    /** Codec version written by this build. Legacy bare arrays still decode. */
    const val CODEC_VERSION = 2

    /** Columns with stable ids: blank/duplicate ids get fresh UUIDs, others keep theirs. */
    fun ensureIds(columns: List<SheetColumn>): List<SheetColumn> {
        val seen = mutableSetOf<String>()
        return columns.map { column ->
            if (column.id.isNotBlank() && seen.add(column.id)) column
            else column.copy(id = java.util.UUID.randomUUID().toString())
                .also { seen.add(it.id) }
        }
    }

    fun encodeColumns(columns: List<SheetColumn>): String = MiniJson.write(
        MiniJson.obj(
            "v" to MiniJson.num(CODEC_VERSION),
            "columns" to MiniJson.arr(
                columns.map { column ->
                    MiniJson.obj(
                        "id" to MiniJson.str(column.id),
                        "name" to MiniJson.str(column.name),
                        "kind" to MiniJson.str(column.unknownKind.ifBlank { column.kind.name }),
                        "rule" to MiniJson.str(column.unknownRule.ifBlank { column.rule.name }),
                        "type" to MiniJson.str(
                            column.unknownType.ifBlank { column.type?.wire.orEmpty() }
                        ),
                        "choices" to MiniJson.arr(column.choices.map { MiniJson.str(it) }),
                        "formula" to MiniJson.arr(column.formula.map { MiniJson.num(it) }),
                        "formulaExpr" to MiniJson.str(column.formulaExpr),
                        "op" to MiniJson.str(column.unknownOp.ifBlank { column.formulaOp.name }),
                        "wordMin" to (column.wordRule?.min?.takeIf { it.isFinite() }
                            ?.let { MiniJson.num(it) } ?: JsonValue.Null),
                        "word" to MiniJson.str(column.wordRule?.word.orEmpty())
                    )
                }
            )
        )
    )

    fun decodeColumns(json: String?): List<SheetColumn> {
        if (json.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(json) }.getOrNull() ?: return emptyList()
        val parsed = when (root) {
            is JsonValue.Arr -> root
            is JsonValue.Obj -> root.values["columns"] as? JsonValue.Arr ?: return emptyList()
            else -> return emptyList()
        }
        // Positions are identity here: cells and formula refs point at columns by index,
        // so a malformed entry becomes a blank placeholder column in its own slot rather
        // than being dropped and shifting every later column against its cells.
        return parsed.values.map { item ->
            when (item) {
                // A column saved before kinds existed.
                is JsonValue.Str -> SheetColumn(item.value, ColumnKind.TEXT)
                is JsonValue.Obj -> {
                    val name = (item.values["name"] as? JsonValue.Str)?.value.orEmpty()
                    val kindName = (item.values["kind"] as? JsonValue.Str)?.value.orEmpty()
                    val kind = ColumnKind.entries.firstOrNull { it.name == kindName }
                    val ruleName = (item.values["rule"] as? JsonValue.Str)?.value.orEmpty()
                    val rule = ColumnRule.entries.firstOrNull { it.name == ruleName }
                    val choices = (item.values["choices"] as? JsonValue.Arr)?.values.orEmpty()
                        .map { (it as? JsonValue.Str)?.value.orEmpty() }
                    val formula = (item.values["formula"] as? JsonValue.Arr)?.values.orEmpty()
                        .mapNotNull { (it as? JsonValue.Num)?.value?.toInt() }
                    val opName = (item.values["op"] as? JsonValue.Str)?.value.orEmpty()
                    val op = FormulaOp.entries.firstOrNull { it.name == opName }
                    val wordMin = (item.values["wordMin"] as? JsonValue.Num)?.value
                        ?.takeIf { it.isFinite() }
                    val word = (item.values["word"] as? JsonValue.Str)?.value.orEmpty()
                    val typeName = (item.values["type"] as? JsonValue.Str)?.value.orEmpty()
                    val cellType = CellType.fromWire(typeName)
                    SheetColumn(
                        name = name,
                        kind = kind ?: ColumnKind.TEXT,
                        rule = rule ?: ColumnRule.ANY,
                        choices = choices,
                        formula = formula,
                        formulaOp = op ?: FormulaOp.PLUS,
                        wordRule = if (wordMin != null && word.isNotBlank()) WordRule(wordMin, word) else null,
                        unknownKind = if (kind == null) kindName else "",
                        unknownRule = if (rule == null) ruleName else "",
                        unknownOp = if (op == null) opName else "",
                        id = (item.values["id"] as? JsonValue.Str)?.value.orEmpty(),
                        type = cellType,
                        formulaExpr = (item.values["formulaExpr"] as? JsonValue.Str)
                            ?.value.orEmpty(),
                        unknownType = if (typeName.isNotBlank() && cellType == null) {
                            typeName
                        } else {
                            ""
                        }
                    )
                }
                else -> SheetColumn("", ColumnKind.TEXT)
            }
        }
    }

    fun encodeStrings(values: List<String>): String =
        MiniJson.write(MiniJson.arr(values.map { MiniJson.str(it) }))

    /** Typed cells, codec v2 envelope. Plain text cells stay plain strings inside it. */
    fun encodeCells(cells: List<TypedCell>): String = MiniJson.write(
        MiniJson.obj(
            "v" to MiniJson.num(CODEC_VERSION),
            "cells" to MiniJson.arr(cells.map { it.toJson() })
        )
    )

    fun decodeCells(json: String?): List<TypedCell> {
        if (json.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(json) }.getOrNull() ?: return emptyList()
        val parsed = when (root) {
            is JsonValue.Arr -> root
            is JsonValue.Obj -> root.values["cells"] as? JsonValue.Arr ?: return emptyList()
            else -> return emptyList()
        }
        // Every entry keeps its slot, typed or not; dropping one would shift the row.
        return parsed.values.map { TypedCell.fromJson(it) }
    }

    /** Display strings for search/export/legacy readers; typed cells show their display. */
    fun decodeStrings(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(json) }.getOrNull() ?: return emptyList()
        val parsed = when (root) {
            is JsonValue.Arr -> root
            is JsonValue.Obj -> root.values["cells"] as? JsonValue.Arr
                ?: root.values["columns"] as? JsonValue.Arr ?: return emptyList()
            else -> return emptyList()
        }
        return parsed.values.map { item ->
            when (item) {
                is JsonValue.Str -> item.value
                is JsonValue.Obj ->
                    if (item.values.containsKey("t")) {
                        SheetTypes.display(TypedCell.fromJson(item))
                    } else {
                        ""
                    }
                // A non-string cell keeps its slot as blank; dropping it would shift the row.
                else -> ""
            }
        }
    }

    fun encodeBands(bands: List<ColorBand>): String = MiniJson.write(
        MiniJson.obj(
            "v" to MiniJson.num(CODEC_VERSION),
            "bands" to MiniJson.arr(
                bands.filter { it.minPercent.isFinite() }.map { band ->
                    MiniJson.obj(
                        "min" to MiniJson.num(band.minPercent),
                        "color" to MiniJson.str(band.color.name),
                        "hex" to MiniJson.str(band.custom.orEmpty())
                    )
                }
            )
        )
    )

    fun decodeBands(json: String?): List<ColorBand> {
        if (json.isNullOrBlank()) return SheetMath.defaultBands()
        val root = runCatching { MiniJson.parse(json) }.getOrNull()
            ?: return SheetMath.defaultBands()
        val parsed = when (root) {
            is JsonValue.Arr -> root
            is JsonValue.Obj -> root.values["bands"] as? JsonValue.Arr
                ?: return SheetMath.defaultBands()
            else -> return SheetMath.defaultBands()
        }
        // An explicit empty list means "no bands" and stays empty; only blank/corrupt
        // legacy storage falls back to the defaults above.
        return parsed.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val min = (obj.values["min"] as? JsonValue.Num)?.value
                ?.takeIf { it.isFinite() } ?: return@mapNotNull null
            val custom = (obj.values["hex"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
            val color = (obj.values["color"] as? JsonValue.Str)?.value
                ?.let { name -> BandColor.entries.firstOrNull { it.name == name } }
                // An unknown colour name with a custom hex still renders from the hex.
                ?: if (custom != null) BandColor.BLUE else return@mapNotNull null
            ColorBand(min, color, custom)
        }
    }
}

/**
 * What a column accepts as he types. Each rule keeps the cell to its own kind of answer, and a
 * half-typed number is still allowed through: refusing "1" because it is not yet "12" would make
 * the field impossible to use.
 */
object ColumnRules {

    fun accept(rule: ColumnRule, typed: String, choices: List<String>): String {
        // Paste-safe: invalid characters are filtered out wherever they sit,
        // instead of the old dropLast(1) that kept the bad character and ate a
        // good one ("12a34" into NUMBER used to become "12a3").
        return when (rule) {
            ColumnRule.ANY -> typed
            ColumnRule.NUMBER, ColumnRule.PERCENT ->
                typed.filter { it.isDigit() || it in ".,-%" }
            ColumnRule.EMOJI -> buildString {
                var at = 0
                while (at < typed.length) {
                    val cp = typed.codePointAt(at)
                    if (cp.isEmoji()) appendCodePoint(cp)
                    at += Character.charCount(cp)
                }
            }
            ColumnRule.TEXT -> typed.filter { !it.isDigit() }
            ColumnRule.CHOICES -> {
                // Enforced while typing too: only a prefix of an allowed choice
                // (or the choice itself) survives; the picker is the main path.
                if (choices.isEmpty() || typed.isEmpty()) typed
                else if (choices.any { it.startsWith(typed, ignoreCase = true) }) typed
                else typed.dropLast(1).takeIf { prefix ->
                    choices.any { it.startsWith(prefix, ignoreCase = true) }
                }.orEmpty()
            }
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
