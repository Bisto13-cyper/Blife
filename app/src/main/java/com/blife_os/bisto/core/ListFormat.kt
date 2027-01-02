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
    ROMAN,
    /** a. b. c. ... z. aa. ab. - lower-case letters, spreadsheet-style past z. */
    LOWER_ALPHA,
    /** A. B. C. ... Z. AA. AB. */
    UPPER_ALPHA,
    /** أ. ب. ج. ... in the Arabic alphabet order, doubling past the last letter. */
    ARABIC_ALPHA
}

data class TextEdit(val text: String, val selectionStart: Int, val selectionEnd: Int)

object ListFormat {

    /** The gap between a marker and the words: this is what pushes the text in from the edge. */
    const val GAP = "  "

    /** A typed "---" becomes this, which draws as one thin long line in the editor. */
    const val DIVIDER = "\u2500"

    private const val DIVIDER_WIDTH = 26

    private val bulletGlyphs = listOf('•', '°', '٭', '▪', '◦')

    /** The Arabic alphabet in its usual order, for أ. ب. ج. lists. */
    const val ARABIC_ALPHABET = "أبجدهوزحطيكلمنسعفصقرشتثخذضظغ"

    /** A checklist line: indent, then "- [ ]"/"- [x]" and whatever words follow (maybe none). */
    private val checkLine = Regex("^(\\s*)- \\[[ xX]](?: (.*))?$")

    /** A dash-bullet line: indent, then "- " and whatever words follow (maybe none). */
    private val dashLine = Regex("^(\\s*)- (.*)$")

    private val markerLine = Regex(
        "^\\s*([•°٭▪◦]|\\d{1,3}\\.|[IVXLCDM]{1,10}\\.|[a-z]{1,3}\\.|[A-Z]{1,3}\\.|[$ARABIC_ALPHABET]{1,3}\\.)\\s*$"
    )
    private val existingMarker = Regex(
        "^\\s*(?:[•°٭▪◦]|\\d{1,4}[.)]|[IVXLCDM]{1,12}[.)]|[a-z]{1,3}[.)]|[A-Z]{1,3}[.)]|[$ARABIC_ALPHABET]{1,3}[.)])\\s+"
    )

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

    /**
     * The label for [value] (1-based) in an alphabetic style: a..z then aa, ab (bijective
     * base-26, so there is no zero digit and z is followed by aa, never ba). The Arabic
     * style counts the same way over its 28 letters. Non-alphabetic styles return the
     * decimal number, so callers can ask any style for its label.
     */
    fun alphaLabel(style: ListStyle, value: Int): String {
        val alphabet = when (style) {
            ListStyle.LOWER_ALPHA -> "abcdefghijklmnopqrstuvwxyz"
            ListStyle.UPPER_ALPHA -> "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
            ListStyle.ARABIC_ALPHA -> ARABIC_ALPHABET
            else -> return value.toString()
        }
        if (value <= 0) return value.toString()
        val out = StringBuilder()
        var rest = value
        while (rest > 0) {
            rest -= 1
            out.append(alphabet[rest % alphabet.length])
            rest /= alphabet.length
        }
        return out.reverse().toString()
    }

    /** The 1-based value of an alphabetic label in [style], or null when it is not one. */
    fun alphaValue(style: ListStyle, label: String): Int? {
        val alphabet = when (style) {
            ListStyle.LOWER_ALPHA -> "abcdefghijklmnopqrstuvwxyz"
            ListStyle.UPPER_ALPHA -> "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
            ListStyle.ARABIC_ALPHA -> ARABIC_ALPHABET
            else -> return null
        }
        if (label.isEmpty() || label.any { it !in alphabet }) return null
        var value = 0
        for (ch in label) value = value * alphabet.length + alphabet.indexOf(ch) + 1
        return value
    }

    /**
     * Which ordered style a marker token (without its dot) belongs to, and its value.
     * Read on its own, upper-case Roman wins over upper-case alpha for tokens made only of
     * Roman letters (I. V. X. stay Roman, as they always have); A. B. E. and friends are
     * alpha. A token inside a list is read with its context instead: see the overloads below.
     */
    fun orderedStyleOf(token: String): Pair<ListStyle, Int>? {
        token.toIntOrNull()?.let { return ListStyle.NUMBER to it }
        if (token.isNotEmpty() && token.all { it in "IVXLCDM" }) {
            romanValue(token)?.let { return ListStyle.ROMAN to it }
        }
        alphaValue(ListStyle.LOWER_ALPHA, token)?.let { return ListStyle.LOWER_ALPHA to it }
        alphaValue(ListStyle.UPPER_ALPHA, token)?.let { return ListStyle.UPPER_ALPHA to it }
        alphaValue(ListStyle.ARABIC_ALPHA, token)?.let { return ListStyle.ARABIC_ALPHA to it }
        return null
    }

    /**
     * The marker token (without its dot) at the start of [line], or null when the line does
     * not start with an ordered marker. A bare marker ("C." with nothing after it) counts.
     */
    fun markerTokenOf(line: String): String? =
        Regex(
            "^\\s*(\\d{1,4}|[IVXLCDM]{1,12}|[a-z]{1,3}|[A-Z]{1,3}|[$ARABIC_ALPHABET]{1,3})" +
                "[.)](?:\\s+.*)?$"
        ).matchEntire(line)?.groupValues?.get(1)

    /**
     * [orderedStyleOf] read in the context of the contiguous list line above it.
     *
     * C, D, I, L, M, V and X are both Roman numerals and letters, so the line above decides:
     * after B. the next item is C. the letter (3), not C the Roman hundred, and Return then
     * carries on to D. instead of switching script to CI. A token is read as UPPER_ALPHA when
     * the previous line is an upper-alpha item and the token is a single letter (the next
     * letter, a skipped one, or a repeat left by an insertion), the expected next label, or
     * that same label again; it is also alpha when it is exactly the alphabetic successor of
     * the previous token (D after C, M after L, CI after CH), which is how a list whose
     * previous line is itself ambiguous (C. read alone is Roman) still continues as letters.
     * A genuine Roman run never meets either test - II is not the letter after I, V is not
     * the letter after IV - so I. II. III. IV. V. stays Roman, as does a lone C. with no
     * alpha list above it. Lower-case, Arabic and decimal tokens are never ambiguous and
     * are read exactly as before.
     */
    fun orderedStyleOf(token: String, previousLine: String?): Pair<ListStyle, Int>? {
        val previousToken = previousLine?.let { markerTokenOf(it) }
        val previous = previousToken?.let { orderedStyleOf(it) }
        return orderedStyleOf(token, previousToken, previous)
    }

    /**
     * The context rule with the previous line already resolved by the caller, for walking a
     * whole run top-down: [previous] is the style and value the line above was read as in
     * its own context, [previousToken] its bare token.
     */
    internal fun orderedStyleOf(
        token: String,
        previousToken: String?,
        previous: Pair<ListStyle, Int>?
    ): Pair<ListStyle, Int>? {
        val alpha = alphaValue(ListStyle.UPPER_ALPHA, token)
        if (alpha != null) {
            val followsAlpha = previous?.first == ListStyle.UPPER_ALPHA &&
                (token.length == 1 || alpha == previous.second + 1 || alpha == previous.second)
            val previousAlpha = previousToken?.let { alphaValue(ListStyle.UPPER_ALPHA, it) }
            val isSuccessor = previousAlpha != null && alpha == previousAlpha + 1
            if (followsAlpha || isSuccessor) return ListStyle.UPPER_ALPHA to alpha
        }
        return orderedStyleOf(token)
    }

    /** The bare label (no dot, no gap) of the [value]th item in [style]. */
    fun label(style: ListStyle, value: Int): String = when (style) {
        ListStyle.NUMBER -> value.toString()
        ListStyle.ROMAN -> roman(value)
        ListStyle.LOWER_ALPHA, ListStyle.UPPER_ALPHA, ListStyle.ARABIC_ALPHA ->
            alphaLabel(style, value)
        ListStyle.DOT -> "•"
        ListStyle.RING -> "°"
        ListStyle.STAR -> "٭"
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
            ListStyle.LOWER_ALPHA, ListStyle.UPPER_ALPHA, ListStyle.ARABIC_ALPHA ->
                "${alphaLabel(style, number)}.$GAP"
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
            // Keep the line's own indent: applying a style to a nested list must not
            // flatten it to the margin. stripMarker eats the indent with the marker,
            // so read it back off the line first.
            val indent = line.takeWhile { it == ' ' || it == '\t' }
            val stripped = stripMarker(line)
            val body = if (stripped == line) line.removePrefix(indent) else stripped
            if (body.isBlank()) body else indent + marker(style, index, startNumber) + body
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

        // Checklist and dash-bullet lines carry their marker on, always as an open box.
        // Return on an empty one takes the marker away, leaving a plain line.
        val check = checkLine.matchEntire(finished)
        val dash = if (check == null) dashLine.matchEntire(finished) else null
        if (check != null || dash != null) {
            val indent = (check ?: dash)!!.groupValues[1]
            val body = (check ?: dash)!!.groupValues[2]
            if (body.isBlank()) {
                val newText = text.substring(0, finishedStart) + text.substring(finishedEnd)
                val newCaret = (caret - finished.length).coerceAtLeast(finishedStart)
                return TextEdit(newText, newCaret, newCaret)
            }
            val insertion = indent + if (check != null) "- [ ] " else "- "
            val newText = text.substring(0, caret) + insertion + text.substring(caret)
            val newCaret = caret + insertion.length
            return TextEdit(newText, newCaret, newCaret)
        }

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
        // Read the finished item in the context of the run above it, so C. under A. B.
        // counts on to D. instead of being read as the Roman hundred and giving CI.
        val ordered = markersOf(text.substring(0, finishedEnd).split("\n")).lastOrNull()
            ?.let { it.style to it.value }
        val indent = prefix.takeWhile { it == ' ' || it == '\t' }
        val nextPrefix = if (ordered != null) {
            indent + label(ordered.first, ordered.second + 1) + "." + GAP
        } else prefix
        val insertion = nextPrefix
        val newText = text.substring(0, caret) + insertion + text.substring(caret)
        val newCaret = caret + insertion.length
        // A line added in the middle of a numbered list renumbers the rest of it. Without this,
        // going back to item 1 and pressing Return produced 1 2 2 3 instead of 1 2 3 4.
        return renumber(newText, newCaret) ?: TextEdit(newText, newCaret, newCaret)
    }

    private data class MarkerInfo(
        val style: ListStyle,
        val value: Int,
        val length: Int,
        val token: String
    )

    private fun markerAt(
        line: String,
        previousToken: String? = null,
        previous: Pair<ListStyle, Int>? = null
    ): MarkerInfo? {
        val match = existingMarker.find(line) ?: return null
        val token = match.value.trim()
        if (token.isEmpty()) return null
        val last = token.last()
        if (last != '.' && last != ')') return null
        val core = token.dropLast(1)
        val ordered = orderedStyleOf(core, previousToken, previous) ?: return null
        return MarkerInfo(ordered.first, ordered.second, match.value.length, core)
    }

    private fun indentLength(line: String): Int =
        line.takeWhile { it == ' ' || it == '\t' }.length

    /**
     * The index in [above] of the contiguous list line that gives a line at [indent] its
     * context: the nearest ordered item at the same indent, skipping deeper-indented
     * (nested) lines. A blank line, a shallower line, or a same-indent line that is not an
     * ordered item breaks the run and leaves the line to be read on its own.
     */
    private fun contextIndexAbove(above: List<String>, indent: Int): Int? {
        for (index in above.indices.reversed()) {
            val line = above[index]
            if (line.isBlank()) return null
            val lineIndent = indentLength(line)
            if (lineIndent > indent) continue
            if (lineIndent < indent) return null
            return if (markerAt(line) != null) index else null
        }
        return null
    }

    /**
     * Every line's ordered marker, read top-down so each item is resolved in the context of
     * the run above it (A. B. C. reads as letters all the way down, I. II. III. as Roman).
     */
    private fun markersOf(lines: List<String>): List<MarkerInfo?> {
        val markers = mutableListOf<MarkerInfo?>()
        for (index in lines.indices) {
            val context = contextIndexAbove(lines.subList(0, index), indentLength(lines[index]))
            val previous = context?.let { markers[it] }
            markers += markerAt(
                lines[index], previous?.token, previous?.let { it.style to it.value }
            )
        }
        return markers
    }

    /**
     * Rewrites the numbers of the run of list lines around [caret], counting on from the run's own
     * first number. Bullets are left alone, and so is a line that is not in a list at all.
     */
    fun renumber(text: String, caret: Int): TextEdit? {
        val caretAt = caret.coerceIn(0, text.length)
        val starts = mutableListOf<Int>()
        val ends = mutableListOf<Int>()
        var index = 0
        while (true) {
            val end = lineEnd(text, index)
            starts += index
            ends += end
            if (end >= text.length) break
            index = end + 1
        }
        // A caret sitting on a newline belongs to the line it just ended.
        val caretLine = starts.indices.lastOrNull { starts[it] <= caretAt } ?: 0
        // The whole text read top-down, so an A. B. C. D. run is one alpha run (C and D
        // included) and an I. II. III. run is one Roman run, never a mix of the two.
        val markers = markersOf(starts.indices.map { text.substring(starts[it], ends[it]) })
        val marker = markers[caretLine] ?: return null

        var top = caretLine
        while (top > 0) {
            val previous = markers[top - 1] ?: break
            if (previous.style != marker.style) break
            top -= 1
        }
        var bottom = caretLine
        while (bottom < starts.size - 1) {
            val next = markers[bottom + 1] ?: break
            if (next.style != marker.style) break
            bottom += 1
        }
        if (top == bottom) return null

        val startNumber = markers[top]?.value ?: 1
        val builder = StringBuilder()
        var newCaret = caretAt
        for (line in starts.indices) {
            if (line > 0) builder.append('\n')
            val lineStartAt = builder.length
            val body = text.substring(starts[line], ends[line])
            if (line < top || line > bottom) {
                builder.append(body)
                continue
            }
            val old = markers[line] ?: continue
            val number = startNumber + (line - top)
            val indent = body.takeWhile { it == ' ' || it == '\t' }
            val written = indent + label(old.style, number) + "." + GAP
            builder.append(written).append(body.substring(old.length))
            if (line == caretLine) {
                val offsetInLine = caretAt - starts[line]
                newCaret = lineStartAt + (offsetInLine - old.length + written.length)
                    .coerceIn(0, written.length + body.length - old.length)
            }
        }
        val next = builder.toString()
        if (next == text) return null
        return TextEdit(next, newCaret, newCaret)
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
            // Keep the indent: a nested item typed behind spaces stays nested.
            val indent = line.takeWhile { it == ' ' || it == '\t' }
            val canonical = indent + bare.value.trim() + GAP
            val newText = text.substring(0, start) + canonical + text.substring(end)
            return TextEdit(newText, start + canonical.length, start + canonical.length)
        }

        // A space typed right after a finished marker must not add a third gap.
        val extraGap = Regex(
            "^\\s*([•°٭▪◦]|\\d{1,3}\\.|[IVXLCDM]{1,10}\\.|[a-z]{1,3}\\.|[A-Z]{1,3}\\.|[$ARABIC_ALPHABET]{1,3}\\.)\\s{3,}$"
        )
        if (extraGap.matches(line) && caret >= end) {
            val indent = line.takeWhile { it == ' ' || it == '\t' }
            val canonical = indent + line.trim() + GAP
            val newText = text.substring(0, start) + canonical + text.substring(end)
            return TextEdit(newText, start + canonical.length, start + canonical.length)
        }
        return null
    }
}
