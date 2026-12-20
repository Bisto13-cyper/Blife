package com.blife_os.bisto.core

/**
 * The markers the notebook offers, and the arithmetic of putting one at the front of a line.
 *
 * Everything here is plain text in, plain text out: no Android, no Compose, so what the editor does
 * while someone types can be tested without a phone.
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

    /** The gap between a marker and the words: this is what pushes the text in from the edge. */
    const val GAP = "  "

    /** A typed "---" becomes this, which draws as one thin long line in the editor. */
    const val DIVIDER = "\u2500"

    private const val DIVIDER_WIDTH = 26

    private val bulletGlyphs = listOf('•', '°', '٭')

    private val markerLine = Regex("^([•°٭]|\\d{1,3}\\.|[IVXLCDM]{1,10}\\.)\\s*$")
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

    fun romanValue(text: String): Int? {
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

    /** The marker text for the [index]th line of a list that starts at [startNumber]. */
    fun marker(style: ListStyle, index: Int, startNumber: Int = 1): String {
        val number = startNumber + index
        return when (style) {
            ListStyle.DOT -> "•$GAP"
            ListStyle.RING -> "°$GAP"
            ListStyle.STAR -> "٭$GAP"
            ListStyle.NUMBER -> "$number.$GAP"
            ListStyle.ROMAN -> "${roman(number)}.$GAP"
        }
    }

    fun hasMarker(line: String): Boolean = existingMarker.containsMatchIn(line)

    fun stripMarker(line: String): String = line.replaceFirst(existingMarker, "")

    fun isDividerLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= 3 && trimmed.all { it == DIVIDER[0] }
    }

    private fun lineStart(text: String, index: Int): Int {
        val clamped = index.coerceIn(0, text.length)
        if (clamped == 0) return 0
        val newline = text.lastIndexOf('\n', clamped - 1)
        return if (newline < 0) 0 else newline + 1
    }

    private fun lineEnd(text: String, index: Int): Int {
        val clamped = index.coerceIn(0, text.length)
        val newline = text.indexOf('\n', clamped)
        return if (newline < 0) text.length else newline
    }

    /**
     * Puts [style] in front of every line the selection touches, replacing any marker already
     * there so switching a list from dots to Roman numerals renumbers it instead of stacking.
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
     * What the editor runs after every keystroke. It returns null when the text should stay exactly
     * as typed, so typing ordinary prose is never touched.
     *
     * Three things happen on their own:
     *  - typing a marker at the start of a line ("1.", "I.", "•", "°", "٭") turns it into a real
     *    list item with the words pushed in from the margin;
     *  - Return inside a list carries the marker to the next line and numbers it on;
     *  - Return on an empty list item takes the marker away, so Return twice leaves a plain line.
     */
    fun autoFormat(previous: String, current: String, cursor: Int): TextEdit? {
        if (current == previous) return null
        val caret = cursor.coerceIn(0, current.length)

        // A newline was just typed.
        if (current.length == previous.length + 1 && caret > 0 && current[caret - 1] == '\n') {
            return onNewline(current, caret)
        }
        return onTyped(current, caret)
    }

    private fun onNewline(text: String, caret: Int): TextEdit? {
        // The line that was just finished runs from its start to the newline before the caret.
        val finishedEnd = caret - 1
        val finishedStart = lineStart(text, finishedEnd)
        val finished = text.substring(finishedStart, finishedEnd)
        val trimmed = finished.trim()
        if (trimmed.isEmpty()) return null

        val markerMatch = existingMarker.find(finished) ?: return null
        val body = stripMarker(finished)

        // Return on an empty item ends the list: take the marker away and leave a plain line.
        if (body.isBlank()) {
            // Drop the whole empty item; the newline slides left with it.
            val removed = finished.length
            val newText = text.substring(0, finishedStart) + text.substring(finishedEnd)
            val newCaret = (caret - removed).coerceAtLeast(finishedStart)
            return TextEdit(newText, newCaret, newCaret)
        }

        val prefix = markerMatch.value
        val nextPrefix = when {
            prefix.trimEnd().endsWith(".") && prefix.trimEnd().dropLast(1).toIntOrNull() != null ->
                "${prefix.trimEnd().dropLast(1).toInt() + 1}.$GAP"
            prefix.trimEnd().endsWith(".") && romanValue(prefix.trimEnd().dropLast(1)) != null ->
                "${roman(romanValue(prefix.trimEnd().dropLast(1))!! + 1)}.$GAP"
            else -> prefix
        }
        val insertion = nextPrefix
        val newText = text.substring(0, caret) + insertion + text.substring(caret)
        return TextEdit(newText, caret + insertion.length, caret + insertion.length)
    }

    private fun onTyped(text: String, caret: Int): TextEdit? {
        val start = lineStart(text, caret)
        val end = lineEnd(text, caret)
        val line = text.substring(start, end)

        // "---" on its own becomes one thin line.
        if (line.trim() == "---" && caret >= end) {
            val drawn = DIVIDER.repeat(DIVIDER_WIDTH)
            val newText = text.substring(0, start) + drawn + text.substring(end)
            return TextEdit(newText, start + drawn.length, start + drawn.length)
        }

        // A marker typed with nothing after it becomes a list item with the gap already there.
        val bare = markerLine.find(line.trim())
        if (bare != null && caret >= end) {
            val canonical = when {
                bare.value.startsWith(".") -> bare.value + GAP
                bare.value.first() in bulletGlyphs -> bare.value + GAP
                bare.value.dropLast(1).toIntOrNull() != null -> bare.value + GAP
                else -> bare.value + GAP
            }
            val newText = text.substring(0, start) + canonical + text.substring(end)
            return TextEdit(newText, start + canonical.length, start + canonical.length)
        }

        // A space typed right after a finished marker must not add a third gap.
        val extraGap = Regex("^([•°٭]|\\d{1,3}\\.|[IVXLCDM]{1,10}\\.)\\s{3,}$")
        if (extraGap.matches(line) && caret >= end) {
            val canonical = line.trim() + GAP
            val newText = text.substring(0, start) + canonical + text.substring(end)
            return TextEdit(newText, start + canonical.length, start + canonical.length)
        }
        return null
    }
}
