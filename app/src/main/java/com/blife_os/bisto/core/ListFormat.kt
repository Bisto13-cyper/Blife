package com.blife_os.bisto.core

/**
 * The markers the notebook offers, and the arithmetic of putting one at the front of a line.
 *
 * Everything here is plain text in, plain text out: no Android, no Compose, so the editor's
 * behaviour can be tested without a phone.
 */
enum class ListStyle {
    /** The round bullet: • */
    DOT,
    /** The small open bullet: ° */
    RING,
    /** The Arabic five-pointed star: ٭ */
    STAR,
    /** 1. 2. 3. - the first number is the writer's choice, so a list can start at 3. */
    NUMBER,
    /** I. II. III. - Roman numerals, up to the thousands. */
    ROMAN
}

data class TextEdit(val text: String, val selectionStart: Int, val selectionEnd: Int)

object ListFormat {

    private val existingMarker = Regex("^\\s*(?:[•°٭▪◦]|\\d{1,4}[.)]|[IVXLCDM]{1,12}[.)])\\s+")

    /** Roman numeral for 1..3999; anything else falls back to the decimal number. */
    fun roman(value: Int): String {
        if (value <= 0 || value > 3999) return value.toString()
        val table = listOf(
            1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
            100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
            10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
        )
        val out = StringBuilder()
        var rest = value
        for ((amount, glyph) in table) {
            while (rest >= amount) {
                out.append(glyph)
                rest -= amount
            }
        }
        return out.toString()
    }

    /** The marker text for the [index]th line of a list that starts at [startNumber]. */
    fun marker(style: ListStyle, index: Int, startNumber: Int = 1): String {
        val number = startNumber + index
        return when (style) {
            ListStyle.DOT -> "• "
            ListStyle.RING -> "° "
            ListStyle.STAR -> "٭ "
            ListStyle.NUMBER -> "$number. "
            ListStyle.ROMAN -> "${roman(number)}. "
        }
    }

    /** True when the line already carries a marker of any of the supported kinds. */
    fun hasMarker(line: String): Boolean = existingMarker.containsMatchIn(line)

    fun stripMarker(line: String): String = line.replaceFirst(existingMarker, "")

    private fun lineStart(text: String, index: Int): Int {
        val clamped = index.coerceIn(0, text.length)
        val newline = text.lastIndexOf('\n', (clamped - 1).coerceAtLeast(0))
        return if (clamped == 0) 0 else if (newline < 0) 0 else newline + 1
    }

    private fun lineEnd(text: String, index: Int): Int {
        val clamped = index.coerceIn(0, text.length)
        val newline = text.indexOf('\n', clamped)
        return if (newline < 0) text.length else newline
    }

    /**
     * Puts [style] in front of every line the selection touches, replacing any marker already
     * there so switching a list from dots to Roman numerals renumbers it instead of stacking.
     * The returned selection covers the whole touched block, which is what an editor wants after
     * a toolbar tap.
     */
    fun apply(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        style: ListStyle,
        startNumber: Int = 1
    ): TextEdit {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val to = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val blockStart = lineStart(text, from)
        val blockEnd = lineEnd(text, to)
        val block = text.substring(blockStart, blockEnd)
        val lines = block.split("\n")
        val rebuilt = lines.mapIndexed { index, line ->
            val body = stripMarker(line)
            if (body.isBlank()) body else marker(style, index, startNumber) + body
        }.joinToString("\n")
        val next = text.substring(0, blockStart) + rebuilt + text.substring(blockEnd)
        return TextEdit(next, blockStart, blockStart + rebuilt.length)
    }

    /**
     * What a Return key inside a list should produce: the same marker, one number further.
     * Returns null when the caret is not on a marked line, so the editor inserts a plain newline.
     */
    fun continueList(text: String, caret: Int): TextEdit? {
        val start = lineStart(text, caret)
        val end = lineEnd(text, caret)
        val line = text.substring(start, end)
        val match = existingMarker.find(line) ?: return null
        val body = stripMarker(line)
        if (body.isBlank()) return null
        val prefix = match.value.trimEnd()
        val nextPrefix = when {
            prefix.endsWith(".") && prefix.dropLast(1).toIntOrNull() != null ->
                "${prefix.dropLast(1).toInt() + 1}. "
            prefix.endsWith(".") && romanValue(prefix.dropLast(1)) != null ->
                "${roman(romanValue(prefix.dropLast(1))!! + 1)}. "
            else -> match.value
        }
        val insertion = "\n$nextPrefix"
        return TextEdit(
            text.substring(0, end) + insertion + text.substring(end),
            end + insertion.length,
            end + insertion.length
        )
    }

    private fun romanValue(text: String): Int? {
        val upper = text.uppercase()
        if (upper.isEmpty() || upper.any { it !in "IVXLCDM" }) return null
        var total = 0
        var previous = 0
        for (glyph in upper.reversed()) {
            val value = when (glyph) {
                'I' -> 1; 'V' -> 5; 'X' -> 10; 'L' -> 50
                'C' -> 100; 'D' -> 500; 'M' -> 1000
                else -> return null
            }
            total += if (value < previous) -value else value
            previous = maxOf(previous, value)
        }
        return total
    }
}
