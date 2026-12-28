package com.blife_os.bisto.core

/**
 * Where the caret and selection belong after the text under them changes — the pure
 * arithmetic behind cursor stability, kept out of Compose so it can be regression-tested.
 */
object CaretMapping {

    /**
     * Maps [offset] in [old] to the same logical place in [new], by the common
     * prefix/suffix of the two texts. An edit above the caret shifts it by the edit's
     * size (the caret stays on its own words); an edit below leaves it exactly where it
     * was; an edit through the caret lands it at the end of the inserted text. This is
     * what an external change (undo, toolbar, a lagging save echo) must use instead of
     * clamping the numeric offset, which silently moves the caret onto different words
     * whenever text is inserted or deleted above it.
     */
    fun mapOffset(old: String, new: String, offset: Int): Int {
        val at = offset.coerceIn(0, old.length)
        if (old == new) return at
        var prefix = 0
        val shortest = minOf(old.length, new.length)
        while (prefix < shortest && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < shortest - prefix &&
            old[old.length - 1 - suffix] == new[new.length - 1 - suffix]
        ) suffix++
        val oldEditEnd = old.length - suffix
        val newEditEnd = new.length - suffix
        return when {
            at <= prefix -> at
            at >= oldEditEnd -> at + (new.length - old.length)
            // Inside the replaced stretch: keep the same distance from its start,
            // clamped into the replacement, so deleting the word under the caret
            // leaves the caret where the word was rather than at a line end.
            else -> (prefix + (at - prefix)).coerceIn(prefix, newEditEnd)
        }.coerceIn(0, new.length)
    }

    /** Both ends of a selection, mapped through an external change. */
    fun mapSelection(old: String, new: String, start: Int, end: Int): Pair<Int, Int> {
        val from = mapOffset(old, new, minOf(start, end))
        val to = mapOffset(old, new, maxOf(start, end))
        return from to maxOf(from, to)
    }
}

/**
 * The word a double-tap should select: smart where the text allows it. A recognised
 * URL, email or phone number selects whole; a markdown link selects its label; an
 * ordinary word selects with its internal apostrophes/hyphens/underscores (don't,
 * well-known, snake_case) and Arabic letters count as letters. Tapping the space or
 * punctuation beside a word selects that word; tapping blank space selects nothing.
 */
object WordSelection {

    fun rangeAt(text: String, offset: Int): IntRange? {
        if (text.isEmpty()) return null
        val at = offset.coerceIn(0, text.length)

        Recognize.at(text, at)?.let { return it.start until it.end }

        // Inside [label](target): the label is the word on screen.
        for (match in markdownLink.findAll(text)) {
            if (at in match.range.first..match.range.last + 1) {
                val labelStart = match.range.first + 1
                val labelEnd = labelStart + match.groupValues[1].length
                if (labelEnd > labelStart) return labelStart until labelEnd
            }
        }

        fun wordChar(index: Int): Boolean =
            index in text.indices && (text[index].isLetterOrDigit() || text[index] == '_')

        // The character the tap landed on, or the nearest word character beside it
        // on the same line (a tap on the space after a word still means that word).
        var seed = -1
        for (candidate in listOf(at, at - 1, at + 1)) {
            if (wordChar(candidate)) {
                seed = candidate
                break
            }
            if (candidate in text.indices && text[candidate] == '\n') break
        }
        if (seed < 0) return null

        var start = seed
        while (start > 0) {
            val before = start - 1
            when {
                wordChar(before) -> start = before
                // Internal joiners only: don't / well-known stay one word, but a
                // leading or trailing apostrophe/hyphen is not swallowed.
                text[before] in "'’-" && wordChar(before - 1) -> start = before
                else -> break
            }
        }
        var end = seed + 1
        while (end < text.length) {
            when {
                wordChar(end) -> end++
                text[end] in "'’-" && wordChar(end + 1) -> end++
                else -> break
            }
        }
        return if (end > start) start until end else null
    }

    private val markdownLink = Regex("\\[([^\\]]*)]\\(([^)]*)\\)")
}
