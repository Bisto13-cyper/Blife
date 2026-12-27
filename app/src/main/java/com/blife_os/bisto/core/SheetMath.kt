package com.blife_os.bisto.core

/**
 * The arithmetic behind the three sheet types. Pure functions, so the numbers on screen are
 * tested rather than trusted.
 *
 * SIMPLE  a plain table: no computed column, the cells are what the writer typed.
 * EXAMES  subject, exam, score, out of, and a percentage the app works out itself.
 * BER     a running total of one column, with each row's share of that total beside it.
 * WEIGHTED each row carries a mark and a weight, and the final percentage is the marks weighted
 *          against each other, so a heavy subject counts for more than a light one.
 */
enum class SheetType { SIMPLE, EXAMES, BER, WEIGHTED }

/** The colours a percentage band can be drawn in. The theme maps these to real colours. */
enum class BandColor { RED, AMBER, BLUE, GREEN, PURPLE, TEAL }

/**
 * A colour rule: from this percentage upwards, draw it in this colour. [custom] is a colour he
 * picked himself, as #RRGGBB; when it is set it wins over the named [color].
 */
data class ColorBand(val minPercent: Double, val color: BandColor, val custom: String? = null)

object SheetMath {

    /** The default bands, in the order the settings screen lists them. */
    fun defaultBands(): List<ColorBand> = listOf(
        ColorBand(85.0, BandColor.GREEN),
        ColorBand(70.0, BandColor.BLUE),
        ColorBand(50.0, BandColor.AMBER),
        ColorBand(0.0, BandColor.RED)
    )

    /**
     * Score out of a maximum, as a percentage. Null when either side is missing or the maximum is
     * zero, so a blank cell shows a dash instead of a lie. Over-maximum scores are kept: a bonus
     * mark is a real thing and should read as 110 percent, not be clamped to 100.
     */
    fun percent(score: Double?, max: Double?): Double? {
        if (score == null || max == null) return null
        if (max <= 0.0) return null
        return (score / max * 100.0).takeIf { it.isFinite() }
    }

    /** True when a mark is above the maximum it is out of. */
    fun overMaximum(score: Double?, max: Double?): Boolean {
        if (score == null || max == null) return false
        return max > 0.0 && score > max
    }

    /**
     * The mark to keep. With [restrict] on, an Exams sheet refuses anything above the maximum
     * instead of showing 1000 out of 100 as 1000%; with it off, the number is kept as typed,
     * because a bonus mark is a real thing.
     */
    fun acceptMark(score: Double?, max: Double?, restrict: Boolean): Double? {
        if (score == null) return null
        return if (restrict && overMaximum(score, max)) null else score
    }

    /** The band a percentage falls in. Bands are sorted high to low, so the first match wins. */
    fun band(percent: Double?, bands: List<ColorBand>): BandColor? {
        if (percent == null) return null
        val ordered = bands.sortedByDescending { it.minPercent }
        return ordered.firstOrNull { percent >= it.minPercent }?.color
    }

    /**
     * The weighted final percentage: each row's mark as a percentage of its maximum, multiplied by
     * that row's weight, over the sum of the weights. Rows with no weight or no mark are left out
     * rather than counted as zero, so a half-filled sheet still gives a true answer. Null when
     * nothing carries a weight, because a percentage of nothing is not zero - it is unknown.
     */
    fun weightedFinal(rows: List<Pair<Double?, Double?>>): Double? {
        var weighted = 0.0
        var weights = 0.0
        rows.forEach { (percent, weight) ->
            if (percent == null || weight == null || weight <= 0.0) return@forEach
            weighted += percent * weight
            weights += weight
        }
        if (weights <= 0.0) return null
        return (weighted / weights).takeIf { it.isFinite() }
    }

    /** The total at the bottom of a Ber sheet: the sum of everything entered so far. */
    fun total(values: List<Double?>): Double = values.filterNotNull().sum()

    /** The average of everything that has a value. Null when nothing does. */
    fun average(values: List<Double?>): Double? {
        val present = values.filterNotNull()
        if (present.isEmpty()) return null
        return (present.sum() / present.size).takeIf { it.isFinite() }
    }

    /** How many rows actually carry a value in a column. */
    fun count(values: List<Double?>): Int = values.count { it != null }

    /**
     * A formula over other columns' totals, in the order he picked them. Null when a column it
     * reads has no total, or when it would divide by zero: an answer that cannot be worked out is
     * shown as a dash, never as a made-up zero.
     */
    fun formula(totals: List<Double?>, op: FormulaOp): Double? {
        if (totals.isEmpty() || totals.any { it == null }) return null
        val numbers = totals.filterNotNull()
        val result = when (op) {
            FormulaOp.PLUS -> numbers.sum()
            FormulaOp.MINUS -> numbers.drop(1).fold(numbers.first()) { acc, value -> acc - value }
            FormulaOp.TIMES -> numbers.fold(1.0) { acc, value -> acc * value }
            FormulaOp.DIVIDE -> {
                val divisor = numbers.drop(1).fold(1.0) { acc, value -> acc * value }
                if (divisor == 0.0) null else numbers.first() / divisor
            }
        }
        return result?.takeIf { it.isFinite() }
    }

    /**
     * The word a cell shows on its own: the highest rule whose minimum the value reaches, or null
     * when it reaches none. One rule per column here, kept simple on purpose.
     */
    fun wordFor(value: Double?, rule: WordRule?): String? {
        if (value == null || rule == null) return null
        return if (value >= rule.min) rule.word else null
    }

    /** A row's share of the total. Null when the total is zero, which has no percentage. */
    fun share(value: Double?, total: Double): Double? {
        if (value == null || total == 0.0) return null
        return (value / total * 100.0).takeIf { it.isFinite() }
    }

    /**
     * Reads a cell the way a person types one: spaces, a trailing percent sign, a comma decimal
     * separator, and Arabic-Indic digits all land on the same number.
     */
    fun parseNumber(text: String?): Double? {
        if (text == null) return null
        val normalized = buildString {
            for (char in text.trim()) {
                when {
                    char in '0'..'9' -> append(char)
                    char in '\u0660'..'\u0669' -> append('0' + (char - '\u0660'))
                    char in '\u06F0'..'\u06F9' -> append('0' + (char - '\u06F0'))
                    char == '.' || char == ',' || char == '-' -> append(char)
                    char == '%' || char == ' ' || char == '\u00A0' -> Unit
                    char == '\u066B' -> append('.')
                    char == '\u066C' -> append(',')
                    // Anything else (letters included) makes it not a number,
                    // instead of being silently stripped ("12abc34" is not 1234).
                    else -> return null
                }
            }
        }
        if (normalized.isEmpty() || normalized == "-") return null
        val sign = if (normalized.startsWith("-")) -1.0 else 1.0
        val body = normalized.removePrefix("-")
        if (body.contains('-')) return null
        val hasDot = '.' in body
        val hasComma = ',' in body
        val cleaned = when {
            hasDot && hasComma -> {
                // The last separator is the decimal one; the other groups thousands.
                val decimal = if (body.lastIndexOf('.') > body.lastIndexOf(',')) '.' else ','
                val thousands = if (decimal == '.') ',' else '.'
                body.replace(thousands.toString(), "").replace(decimal, '.')
            }
            hasComma -> {
                // "1,000" / "1,000,000" group thousands; "12,5" is a decimal comma.
                if (Regex("^\\d{1,3}(,\\d{3})+$").matches(body)) {
                    body.replace(",", "")
                } else {
                    body.replace(',', '.')
                }
            }
            hasDot && body.count { it == '.' } > 1 -> {
                if (Regex("^\\d{1,3}(\\.\\d{3})+$").matches(body)) {
                    body.replace(".", "")
                } else {
                    return null
                }
            }
            else -> body
        }
        val value = cleaned.toDoubleOrNull() ?: return null
        val signed = sign * value
        return if (signed.isNaN() || signed.isInfinite()) null else signed
    }

    /** One decimal place at most, and a dash when there is nothing to show. */
    fun formatPercent(percent: Double?): String {
        if (percent == null || !percent.isFinite()) return "—"
        val rounded = Math.round(percent * 10.0) / 10.0
        return if (rounded == Math.floor(rounded) && kotlin.math.abs(rounded) < 1e15) {
            "${rounded.toLong()}%"
        } else {
            "$rounded%"
        }
    }

    fun formatNumber(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == Math.floor(rounded) && kotlin.math.abs(rounded) < 1e15) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }
}
