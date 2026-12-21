package com.blife_os.bisto.core

/**
 * The arithmetic behind the three sheet types. Pure functions, so the numbers on screen are
 * tested rather than trusted.
 *
 * SIMPLE  a plain table: no computed column, the cells are what the writer typed.
 * EXAMES  subject, exam, score, out of, and a percentage the app works out itself.
 * BER     a running total of one column, with each row's share of that total beside it.
 */
enum class SheetType { SIMPLE, EXAMES, BER }

/** The colours a percentage band can be drawn in. The theme maps these to real colours. */
enum class BandColor { RED, AMBER, BLUE, GREEN, PURPLE, TEAL }

data class ColorBand(val minPercent: Double, val color: BandColor)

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
        return score / max * 100.0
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

    /** The total at the bottom of a Ber sheet: the sum of everything entered so far. */
    fun total(values: List<Double?>): Double = values.filterNotNull().sum()

    /** The average of everything that has a value. Null when nothing does. */
    fun average(values: List<Double?>): Double? {
        val present = values.filterNotNull()
        if (present.isEmpty()) return null
        return present.sum() / present.size
    }

    /** A row's share of the total. Null when the total is zero, which has no percentage. */
    fun share(value: Double?, total: Double): Double? {
        if (value == null || total == 0.0) return null
        return value / total * 100.0
    }

    /**
     * Reads a cell the way a person types one: spaces, a trailing percent sign, a comma decimal
     * separator, and Arabic-Indic digits all land on the same number.
     */
    fun parseNumber(text: String?): Double? {
        if (text == null) return null
        val cleaned = StringBuilder()
        for (char in text.trim()) {
            when {
                char in '0'..'9' -> cleaned.append(char)
                char in '\u0660'..'\u0669' -> cleaned.append('0' + (char - '\u0660'))
                char in '\u06F0'..'\u06F9' -> cleaned.append('0' + (char - '\u06F0'))
                char == '.' || char == ',' -> cleaned.append('.')
                char == '-' && cleaned.isEmpty() -> cleaned.append('-')
                char == '%' || char == ' ' || char == '\u00A0' -> Unit
            }
        }
        val value = cleaned.toString().toDoubleOrNull() ?: return null
        return if (value.isNaN() || value.isInfinite()) null else value
    }

    /** One decimal place at most, and a dash when there is nothing to show. */
    fun formatPercent(percent: Double?): String {
        if (percent == null) return "—"
        val rounded = Math.round(percent * 10.0) / 10.0
        return if (rounded == Math.floor(rounded)) "${rounded.toInt()}%" else "$rounded%"
    }

    fun formatNumber(value: Double?): String {
        if (value == null) return "—"
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == Math.floor(rounded)) rounded.toInt().toString() else rounded.toString()
    }
}
