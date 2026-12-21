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

/** One coloured stretch, in the coordinates of the text as stored (markers included). */
data class InkRun(
    val ink: NoteInk,
    val markerStart: Int,
    val contentStart: Int,
    val contentEnd: Int,
    val markerEnd: Int
)

object NoteInkMarkup {

    private val pattern = Regex("\\[\\[([rgbypoktw])]](.*?)\\[\\[/]]", RegexOption.DOT_MATCHES_ALL)

    fun runs(text: String): List<InkRun> = pattern.findAll(text).mapNotNull { match ->
        val ink = NoteInk.fromKey(match.groupValues[1]) ?: return@mapNotNull null
        val contentStart = match.range.first + 2 + match.groupValues[1].length + 2
        val contentEnd = contentStart + match.groupValues[2].length
        InkRun(ink, match.range.first, contentStart, contentEnd, match.range.last + 1)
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

    /** Wraps the selected words in a colour, or takes the colour away if they already had it. */
    fun paint(text: String, start: Int, end: Int, ink: NoteInk): TextEdit? {
        val from = minOf(start, end).coerceIn(0, text.length)
        val to = maxOf(start, end).coerceIn(0, text.length)
        if (from == to) return null
        val before = text.substring(0, from)
        val chosen = text.substring(from, to)
        val after = text.substring(to)
        val next = before + "[[${ink.key}]]" + chosen + "[[/]]" + after
        return TextEdit(next, from + 2 + ink.key.length + 2, to + 2 + ink.key.length + 2)
    }

    /** A quick read of the colours a note uses, for the shelf. */
    fun inks(text: String): List<NoteInk> = runs(text).map { it.ink }.distinct()
}
