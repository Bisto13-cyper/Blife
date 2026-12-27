package com.blife_os.bisto.core

/**
 * The alt text of an image line, read and rewritten without touching where the picture lives.
 *
 * Alt text is what a reader (or a screen reader, or a PDF) gets when the picture cannot be shown,
 * so it has to survive being edited: a `]` typed into a description is stored escaped as `\]`
 * and read back as a plain `]`, and rewriting the description leaves the target, the indent and
 * anything after the closing bracket exactly as they were.
 */
object ImageMarkdown {

    /** Reads `![alt](target)` with the alt unescaped, or null when the line is not an image. */
    fun parse(line: String): Images.Ref? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("![")) return null
        val close = closingBracket(trimmed) ?: return null
        val end = trimmed.lastIndexOf(')')
        if (end <= close + 2) return null
        val target = trimmed.substring(close + 2, end)
        if (target.isBlank()) return null
        return Images.Ref(unescape(trimmed.substring(2, close)), target)
    }

    /** The same image line with [alt] as its description; a non-image line comes back unchanged. */
    fun withAlt(line: String, alt: String): String {
        val trimmed = line.trim()
        if (!trimmed.startsWith("![")) return line
        val close = closingBracket(trimmed) ?: return line
        val indent = line.substring(0, line.length - line.trimStart().length)
        return indent + "![" + escape(alt.trim()) + trimmed.substring(close)
    }

    /** The same image line pointing at [target]; a non-image line comes back unchanged. */
    fun withTarget(line: String, target: String): String {
        if (parse(line) == null) return line
        val trimmed = line.trim()
        val close = closingBracket(trimmed) ?: return line
        val end = trimmed.lastIndexOf(')')
        val indent = line.substring(0, line.length - line.trimStart().length)
        return indent + trimmed.substring(0, close + 2) + target + trimmed.substring(end)
    }

    /** Index of the unescaped `]` that is followed by `(`, or null when there is none. */
    private fun closingBracket(text: String): Int? {
        var index = 2
        while (index < text.length) {
            when {
                text[index] == '\\' -> index += 2
                text[index] == ']' && text.getOrNull(index + 1) == '(' -> return index
                else -> index++
            }
        }
        return null
    }

    private fun escape(alt: String): String =
        alt.replace("\\", "\\\\").replace("]", "\\]")

    private fun unescape(alt: String): String {
        val out = StringBuilder(alt.length)
        var index = 0
        while (index < alt.length) {
            if (alt[index] == '\\' && index + 1 < alt.length && alt[index + 1] in "\\]") {
                out.append(alt[index + 1])
                index += 2
            } else {
                out.append(alt[index])
                index++
            }
        }
        return out.toString()
    }
}
