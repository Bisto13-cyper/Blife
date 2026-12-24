package com.blife_os.bisto.core

/**
 * Pictures in a page.
 *
 * An image is stored as one Markdown line of its own, `![what it shows](where it is)`, which keeps
 * it inside the same text everything else lives in: it saves, exports and reloads like any other
 * block, and it can sit between two paragraphs because a block is a block.
 *
 * The address it carries is the app's own copy of the picture, not the picker's temporary one: a
 * picker address stops working the moment the phone is restarted, and a note that loses its photos
 * is worse than one that never had them.
 */
object Images {

    /** What an image line says: its description and where the file is. */
    data class Ref(val alt: String, val target: String)

    fun isImageLine(line: String): Boolean = line.trimStart().startsWith("![")

    /** Reads `![alt](target)`, or null when the line is not one. */
    fun parse(line: String): Ref? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("![")) return null
        val close = trimmed.indexOf("](", 2)
        if (close < 0) return null
        val end = trimmed.lastIndexOf(')')
        if (end <= close + 2) return null
        val alt = trimmed.substring(2, close)
        val target = trimmed.substring(close + 2, end)
        if (target.isBlank()) return null
        return Ref(alt, target)
    }

    /** The block an image becomes: its own line, with the blank line that follows it. */
    fun block(target: String, alt: String = ""): String = "![" + alt.trim() + "](" + target + ")\n\n"

    /**
     * A picture as its own block at [offset]: on its own line, with blank lines around it so it
     * never lands in the middle of a sentence.
     */
    fun insert(text: String, offset: Int, target: String, alt: String = ""): TextEdit {
        val at = offset.coerceIn(0, text.length)
        val lineStart = Toggles.offsetOfLineStart(text, Toggles.lineOfOffset(text, at))
        val before = text.substring(lineStart, at)
        val prefix = when {
            before.isNotBlank() -> "\n\n"
            lineStart > 0 && text.getOrNull(lineStart - 1) == '\n' && text.getOrNull(lineStart - 2) == '\n' -> ""
            lineStart > 0 -> "\n"
            else -> ""
        }
        val body = block(target, alt)
        val next = text.substring(0, at) + prefix + body + text.substring(at)
        val caret = at + prefix.length + body.length
        return TextEdit(next, caret, caret)
    }
}
