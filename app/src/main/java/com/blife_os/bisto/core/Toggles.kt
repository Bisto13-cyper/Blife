package com.blife_os.bisto.core

/**
 * Collapsible blocks.
 *
 * A toggle is written as a quote whose first line carries a marker, so it survives as plain text,
 * exports as a documented Markdown form, and comes back unchanged:
 *
 *     > [!toggle]+ Title
 *     > body line
 *
 * `+` means open and `-` means closed, which is what makes the state persist: it is part of the
 * document, not a screen setting that a reload would forget.
 */
object Toggles {

    const val MARKER = "[!toggle]"
    const val OPEN = "+"
    const val CLOSED = "-"

    data class Block(
        /** Line index of the toggle's header. */
        val startLine: Int,
        /** Last line that belongs to the toggle, header included. */
        val endLine: Int,
        val title: String,
        val collapsed: Boolean
    )

    private fun lines(text: String): List<String> = text.split("\n")

    private fun isQuoteLine(line: String): Boolean = line.trimStart().startsWith(">")

    /** True when this line starts a toggle, and the title it carries. */
    fun header(line: String): Pair<Boolean, String>? = headerOf(line)

    private fun headerOf(line: String): Pair<Boolean, String>? {
        val trimmed = line.trimStart().removePrefix(">").trimStart()
        if (!trimmed.startsWith(MARKER)) return null
        val rest = trimmed.removePrefix(MARKER)
        val collapsed = rest.startsWith(CLOSED)
        val title = rest.removePrefix(OPEN).removePrefix(CLOSED).trim()
        return collapsed to title
    }

    /** Every toggle in the text, in order. */
    fun blocks(text: String): List<Block> {
        val all = lines(text)
        val found = mutableListOf<Block>()
        var index = 0
        while (index < all.size) {
            val header = headerOf(all[index])
            if (header == null) {
                index++
                continue
            }
            var end = index
            while (end + 1 < all.size && isQuoteLine(all[end + 1])) end++
            found += Block(startLine = index, endLine = end, title = header.second, collapsed = header.first)
            index = end + 1
        }
        return found
    }

    /** The toggle whose header or body the caret is in, if any. */
    fun blockAt(text: String, offset: Int): Block? {
        val line = lineOfOffset(text, offset)
        return blocks(text).firstOrNull { line in it.startLine..it.endLine }
    }

    /** Opens or closes the toggle at [startLine] by rewriting its marker character. */
    fun setCollapsed(text: String, startLine: Int, collapsed: Boolean): TextEdit? {
        val all = lines(text).toMutableList()
        val line = all.getOrNull(startLine) ?: return null
        if (headerOf(line) == null) return null
        val markerIndex = line.indexOf(MARKER)
        val afterMarker = markerIndex + MARKER.length
        val stateChar = line.getOrNull(afterMarker)?.toString()
        val nextLine = when {
            stateChar == OPEN || stateChar == CLOSED ->
                line.substring(0, afterMarker) + (if (collapsed) CLOSED else OPEN) + line.substring(afterMarker + 1)
            else -> line.substring(0, afterMarker) + (if (collapsed) CLOSED else OPEN) + line.substring(afterMarker)
        }
        all[startLine] = nextLine
        val next = all.joinToString("\n")
        val caret = offsetOfLineStart(next, startLine)
        return TextEdit(next, caret, caret)
    }

    /** A toggle with an empty body, written at the caret and opened. */
    fun insert(text: String, offset: Int, title: String): TextEdit {
        val at = offset.coerceIn(0, text.length)
        val lineStart = offsetOfLineStart(text, lineOfOffset(text, at))
        val needsBreak = lineStart > 0 && !text.substring(lineStart, at).isBlank()
        val prefix = if (needsBreak) "\n" else ""
        val block = prefix + "> " + MARKER + OPEN + " " + title.trim().ifBlank { "…" } + "\n> "
        val next = text.substring(0, at) + block + text.substring(at)
        val caret = at + block.length
        return TextEdit(next, caret, caret)
    }

    /** The body lines of a toggle, without their quote markers. */
    fun bodyLines(text: String, block: Block): List<String> =
        lines(text).subList(block.startLine + 1, block.endLine + 1)
            .map { it.trimStart().removePrefix(">").trimStart() }

    // ---------- small text helpers ----------

    fun lineOfOffset(text: String, offset: Int): Int {
        val at = offset.coerceIn(0, text.length)
        var line = 0
        for (index in 0 until at) if (text[index] == '\n') line++
        return line
    }

    fun offsetOfLineStart(text: String, line: Int): Int {
        if (line <= 0) return 0
        var seen = 0
        for (index in text.indices) {
            if (text[index] == '\n') {
                seen++
                if (seen == line) return index + 1
            }
        }
        return text.length
    }
}
