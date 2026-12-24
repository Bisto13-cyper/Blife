package com.blife_os.bisto.core

/**
 * The page seen as blocks rather than as one wall of text.
 *
 * A block is a run of lines that belong together - a paragraph, a list, a table, a toggle, a
 * divider - and a blank line separates one block from the next. Nothing here changes how the text
 * is stored: the block list is read from the text when it is needed, which is what lets a new
 * block be put *between* two existing ones without moving anything by hand.
 */
object Blocks {

    enum class Kind { TEXT, HEADING, LIST, CHECK, QUOTE, CODE, DIVIDER, TABLE, TOGGLE }

    data class Block(val startLine: Int, val endLine: Int, val kind: Kind)

    private fun kindOf(line: String): Kind {
        if (Toggles.header(line) != null) return Kind.TOGGLE
        if (RichText.isTableRow(line)) return Kind.TABLE
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return Kind.TEXT
        if (trimmed.length >= 3 && trimmed.all { it == '\u2500' || it == '-' }) return Kind.DIVIDER
        if (trimmed.startsWith("```")) return Kind.CODE
        if (trimmed.startsWith("#")) return Kind.HEADING
        if (trimmed.startsWith("> ")) return Kind.QUOTE
        if (trimmed.startsWith("- [ ]") || trimmed.startsWith("- [x]") || trimmed.startsWith("- [X]")) return Kind.CHECK
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ")) return Kind.LIST
        if (trimmed.firstOrNull()?.isDigit() == true && trimmed.contains(". ")) return Kind.LIST
        return Kind.TEXT
    }

    /** Every block on the page, in order. */
    fun blocks(text: String): List<Block> {
        val all = text.split("\n")
        val found = mutableListOf<Block>()
        var index = 0
        while (index < all.size) {
            if (all[index].isBlank()) {
                index++
                continue
            }
            val kind = kindOf(all[index])
            var end = index
            if (kind == Kind.TOGGLE) {
                while (end + 1 < all.size && all[end + 1].trimStart().startsWith(">")) end++
            } else if (kind == Kind.TABLE) {
                while (end + 1 < all.size && RichText.isTableRow(all[end + 1])) end++
            } else {
                while (end + 1 < all.size && all[end + 1].isNotBlank()) end++
            }
            found += Block(index, end, kind)
            index = end + 1
        }
        return found
    }

    /** The block the caret is in, if the caret sits on a line that belongs to one. */
    fun blockAt(text: String, offset: Int): Block? {
        val line = Toggles.lineOfOffset(text, offset)
        return blocks(text).firstOrNull { line in it.startLine..it.endLine }
    }

    /**
     * A new, empty block at the caret: above the line the caret starts, or between the two halves
     * when the caret is inside a paragraph. A blank line that is already there is used as it is,
     * so the page never grows a run of empty lines just to make room.
     */
    fun insertAt(text: String, offset: Int): TextEdit {
        val at = offset.coerceIn(0, text.length)
        val line = Toggles.lineOfOffset(text, at)
        val lineStart = Toggles.offsetOfLineStart(text, line)
        val newline = text.indexOf('\n', lineStart)
        val lineEnd = if (newline < 0) text.length else newline
        val lineText = text.substring(lineStart, lineEnd)

        if (lineText.isBlank()) return TextEdit(text, lineStart, lineStart)

        if (at == lineStart) {
            // An empty line right above is already a block of its own.
            if (line > 0) {
                val previousStart = Toggles.offsetOfLineStart(text, line - 1)
                val previousEnd = text.indexOf('\n', previousStart)
                val previousText = text.substring(previousStart, if (previousEnd < 0) text.length else previousEnd)
                if (previousText.isBlank()) return TextEdit(text, previousStart, previousStart)
            }
            val next = text.substring(0, lineStart) + "\n" + text.substring(lineStart)
            return TextEdit(next, lineStart, lineStart)
        }

        val next = text.substring(0, at) + "\n\n" + text.substring(at)
        val caret = at + 1
        return TextEdit(next, caret, caret)
    }
}
