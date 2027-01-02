package com.blife_os.bisto.core

/**
 * Colouring words inside a note. The note stays plain text, so it survives export and search; a
 * coloured stretch is written as `[[r]]these words[[/]]`, and the editor hides the markers while
 * you write so all you see is coloured words.
 */
enum class NoteInk(val key: String, val argb: Long) {
    RED("r", 0xFFE4574FL),
    GREEN("g", 0xFF4CB782L),
    BLUE("b", 0xFF5B8DEFL),
    AMBER("y", 0xFFE7B24BL),
    PURPLE("p", 0xFF9B7BE0L),
    ORANGE("o", 0xFFE8863CL),
    PINK("k", 0xFFF07EA8L),
    TEAL("t", 0xFF35C7C0L),
    WHITE("w", 0xFFFFFFFFL);

    companion object {
        fun fromKey(key: String): NoteInk? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One coloured stretch, in the coordinates of the text as stored (markers
 * included). A run wears either a palette [ink] (`[[r]]…[[/]]`) or an exact
 * colour from the shared Color Picker (`[[#RRGGBB]]…[[/]]`); [argb] is the
 * colour either way, and [marker] is what is written between the brackets.
 */
data class InkRun(
    val ink: NoteInk?,
    val hex: String?,
    val markerStart: Int,
    val contentStart: Int,
    val contentEnd: Int,
    val markerEnd: Int
) {
    val marker: String get() = hex ?: ink?.key.orEmpty()
    val argb: Long get() = hex?.let { BlifeColor.argb(it) } ?: ink?.argb ?: Contrast.BLACK
}

object NoteInkMarkup {

    private val pattern = Regex(
        "\\[\\[([rgbypoktw]|#[0-9A-Fa-f]{6})]](.*?)\\[\\[/]]",
        RegexOption.DOT_MATCHES_ALL
    )

    fun runs(text: String): List<InkRun> = pattern.findAll(text).mapNotNull { match ->
        val token = match.groupValues[1]
        val hex = BlifeColor.normalize(token)
        val ink = if (hex == null) NoteInk.fromKey(token) ?: return@mapNotNull null else null
        val contentStart = match.range.first + 2 + token.length + 2
        val contentEnd = contentStart + match.groupValues[2].length
        InkRun(ink, hex, match.range.first, contentStart, contentEnd, match.range.last + 1)
    }.toList()

    /** The note without its markers: what a search or a preview should look at. */
    fun visible(text: String): String {
        val out = StringBuilder()
        var index = 0
        for (run in runs(text)) {
            out.append(text, index, run.markerStart)
            out.append(text, run.contentStart, run.contentEnd)
            index = run.markerEnd
        }
        out.append(text, index, text.length)
        return out.toString()
    }

    /**
     * Colours exactly the selected words — never the block, never the page. Painting the
     * colour the selection already wears takes it off; painting a different colour over a
     * coloured selection recolours it in place instead of nesting markers. The selection
     * stays on the same words either way. An empty selection paints nothing (see
     * [paintCaret] for colouring what is typed next).
     */
    fun paint(text: String, start: Int, end: Int, ink: NoteInk): TextEdit? =
        paintMarker(text, start, end, ink.key)

    /** [paint] with an exact colour from the shared Color Picker. */
    fun paintHex(text: String, start: Int, end: Int, hex: String): TextEdit? =
        BlifeColor.normalize(hex)?.let { paintMarker(text, start, end, it) }

    private fun paintMarker(text: String, start: Int, end: Int, marker: String): TextEdit? {
        val from = minOf(start, end).coerceIn(0, text.length)
        val to = maxOf(start, end).coerceIn(0, text.length)
        if (from == to) return null
        val run = runs(text).firstOrNull { run ->
            (from == run.contentStart && to == run.contentEnd) ||
                (from == run.markerStart && to == run.markerEnd)
        }
        if (run != null) {
            val words = text.substring(run.contentStart, run.contentEnd)
            return if (run.marker == marker) {
                val next = text.substring(0, run.markerStart) + words +
                    text.substring(run.markerEnd)
                TextEdit(next, run.markerStart, run.markerStart + words.length)
            } else {
                val next = text.substring(0, run.markerStart) + "[[$marker]]" + words +
                    "[[/]]" + text.substring(run.markerEnd)
                val contentStart = run.markerStart + 2 + marker.length + 2
                TextEdit(next, contentStart, contentStart + words.length)
            }
        }
        val before = text.substring(0, from)
        val chosen = text.substring(from, to)
        val after = text.substring(to)
        val next = before + "[[$marker]]" + chosen + "[[/]]" + after
        return TextEdit(next, from + 2 + marker.length + 2, to + 2 + marker.length + 2)
    }

    /**
     * Colour for what is typed next, with nothing selected: an empty marker pair at the
     * caret, caret between the halves, so the next words land inside the colour and nothing
     * already written changes. Inside a different colour the run is closed, the new colour
     * opened and the old one resumed after it, so the markers never nest into a tangle the
     * reader would misread. Already in this colour: nothing to do.
     */
    fun paintCaret(text: String, caret: Int, ink: NoteInk): TextEdit =
        paintCaretMarker(text, caret, ink.key)

    /** [paintCaret] with an exact colour from the shared Color Picker. */
    fun paintCaretHex(text: String, caret: Int, hex: String): TextEdit {
        val marker = BlifeColor.normalize(hex) ?: return TextEdit(text, caret, caret)
        return paintCaretMarker(text, caret, marker)
    }

    private fun paintCaretMarker(text: String, caret: Int, marker: String): TextEdit {
        val at = caret.coerceIn(0, text.length)
        val run = runs(text).firstOrNull { at in it.contentStart..it.contentEnd }
        if (run != null && run.marker == marker) return TextEdit(text, at, at)
        val open = "[[$marker]]"
        val inserted = if (run == null) {
            open + "[[/]]"
        } else {
            "[[/]]" + open + "[[/]]" + "[[${run.marker}]]"
        }
        val next = text.substring(0, at) + inserted + text.substring(at)
        val inside = at + inserted.indexOf(open) + open.length
        return TextEdit(next, inside, inside)
    }

    /**
     * Back to default ink. With a selection, the markers of every coloured run the selection
     * touches come off and the words stay; with a caret inside a colour, the run closes at
     * the caret and resumes after it, so what is typed next is default ink and what was
     * already coloured keeps its colour. Outside any colour this changes nothing.
     */
    fun clear(text: String, start: Int, end: Int): TextEdit {
        val from = minOf(start, end).coerceIn(0, text.length)
        val to = maxOf(start, end).coerceIn(0, text.length)
        if (from == to) {
            val run = runs(text).firstOrNull { from in it.contentStart..it.contentEnd }
                ?: return TextEdit(text, from, from)
            if (from == run.contentStart || from == run.contentEnd) {
                // At the very edge, typing already lands outside the colour.
                return TextEdit(text, from, from)
            }
            val inserted = "[[/]]" + "[[${run.marker}]]"
            val next = text.substring(0, from) + inserted + text.substring(from)
            val caret = from + "[[/]]".length
            return TextEdit(next, caret, caret)
        }
        val touched = runs(text).filter { it.markerStart < to && from < it.markerEnd }
        if (touched.isEmpty()) return TextEdit(text, from, to)
        var next = text
        var shift = 0
        for (run in touched) {
            val words = text.substring(run.contentStart, run.contentEnd)
            next = next.substring(0, run.markerStart - shift) + words +
                next.substring(run.markerEnd - shift)
            shift += (run.markerEnd - run.markerStart) - words.length
        }
        // Map an offset past the removed markers: an offset inside a run's words shifts by
        // its opening marker, one past the whole run by both markers.
        fun mapped(offset: Int): Int {
            var result = offset
            for (run in touched) {
                if (offset >= run.contentStart) result -= run.contentStart - run.markerStart
                if (offset >= run.markerEnd) result -= run.markerEnd - run.contentEnd
            }
            return result
        }
        val newFrom = mapped(from)
        val newTo = mapped(to).coerceAtLeast(newFrom)
        return TextEdit(next, newFrom.coerceIn(0, next.length), newTo.coerceIn(0, next.length))
    }

    /** A quick read of the palette colours a note uses, for the shelf. */
    fun inks(text: String): List<NoteInk> = runs(text).mapNotNull { it.ink }.distinct()
}
