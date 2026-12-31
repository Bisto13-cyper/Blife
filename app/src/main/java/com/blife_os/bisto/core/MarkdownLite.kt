package com.blife_os.bisto.core

/** One rendered line of a note. Kept as data so the renderer stays dumb and this stays testable. */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullet(val text: String, val indent: Int) : MarkdownBlock
    data class Numbered(val number: Int, val text: String, val indent: Int) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data object Blank : MarkdownBlock
}

/**
 * A deliberately small Markdown reader: headings, bullet and numbered lists with two-space indent,
 * quotes and horizontal rules. Inline emphasis is left exactly as typed, because
 * half-rendering bold and italics is worse than showing the note's real characters.
 * There is no code formatting: a fenced block reads as ordinary paragraph lines,
 * backticks and all, exactly as stored.
 */
object MarkdownLite {

    fun parse(source: String): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        val lines = source.replace("\r\n", "\n").split("\n")
        var index = 0
        while (index < lines.size) {
            val raw = lines[index]
            val line = raw.trimEnd()

            when {
                line.isBlank() -> blocks += MarkdownBlock.Blank

                isDivider(line) -> blocks += MarkdownBlock.Divider

                line.startsWith("#") -> {
                    val hashes = line.takeWhile { it == '#' }.length
                    if (hashes in 1..6 && line.length > hashes && line[hashes] == ' ') {
                        blocks += MarkdownBlock.Heading(hashes, line.substring(hashes + 1).trim())
                    } else {
                        blocks += MarkdownBlock.Paragraph(line.trim())
                    }
                }

                line.trimStart().startsWith("> ") -> blocks += MarkdownBlock.Quote(
                    line.trimStart().removePrefix("> ").trim()
                )

                bullet(line) != null -> {
                    val (indent, text) = bullet(line)!!
                    blocks += MarkdownBlock.Bullet(text, indent)
                }

                numbered(line) != null -> {
                    val (indent, number, text) = numbered(line)!!
                    blocks += MarkdownBlock.Numbered(number, text, indent)
                }

                else -> blocks += MarkdownBlock.Paragraph(line.trim())
            }
            index++
        }
        return blocks
    }

    /** Plain text without the Markdown furniture, for previews and search snippets. */
    fun plainText(source: String): String = parse(Mentions.plainText(source))
        .joinToString(" ") { block ->
            when (block) {
                is MarkdownBlock.Heading -> block.text
                is MarkdownBlock.Paragraph -> block.text
                is MarkdownBlock.Bullet -> block.text
                is MarkdownBlock.Numbered -> block.text
                is MarkdownBlock.Quote -> block.text
                MarkdownBlock.Divider, MarkdownBlock.Blank -> ""
            }
        }
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun isDrawnDivider(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= 3 && trimmed.all { it == '\u2500' }
    }

    private fun isDivider(line: String): Boolean {
        if (isDrawnDivider(line)) return true
        val trimmed = line.trim()
        return trimmed.length >= 3 && (trimmed.all { it == '-' } || trimmed.all { it == '*' } || trimmed.all { it == '_' })
    }

    private fun bullet(line: String): Pair<Int, String>? {
        val trimmed = line.trimStart()
        val indent = (line.length - trimmed.length) / 2
        val marker = when {
            trimmed.startsWith("- ") -> "- "
            trimmed.startsWith("* ") -> "* "
            trimmed.startsWith("+ ") -> "+ "
            else -> return null
        }
        return indent to trimmed.removePrefix(marker).trim()
    }

    private fun numbered(line: String): Triple<Int, Int, String>? {
        val trimmed = line.trimStart()
        val indent = (line.length - trimmed.length) / 2
        val dot = trimmed.indexOf(". ")
        if (dot <= 0 || dot > 3) return null
        val number = trimmed.substring(0, dot).toIntOrNull() ?: return null
        return Triple(indent, number, trimmed.substring(dot + 2).trim())
    }
}
