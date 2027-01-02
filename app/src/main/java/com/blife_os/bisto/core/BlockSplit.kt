package com.blife_os.bisto.core

/**
 * Splitting a page into the blocks it is made of.
 *
 * A block is one thing on the page - a paragraph, a heading, a list, a table, a toggle, an image -
 * and it owns its own text, including the blank lines that separate it from the block after it.
 * That is what makes the split reversible: joining a page's blocks back in order reproduces the
 * page's markdown byte for byte, so giving pages a real block model cannot change a single
 * character of anything already written.
 *
 * A table or a toggle is never cut in half: their lines have no blank line between them, so they
 * stay in one piece and are edited as one thing.
 */
object BlockSplit {

    /** The kinds a block can be. Stored as the string name, so a new kind never rewrites old rows. */
    // No CODE kind: code formatting was removed entirely (2026-12-31). A fenced
    // block already stored is a TEXT block whose backticks show literally; an old
    // row still carrying kind="CODE" is only ever compared against TABLE/IMAGE,
    // so it renders and edits as plain text with its content untouched.
    enum class Kind { TEXT, HEADING, LIST, CHECK, QUOTE, DIVIDER, TABLE, TOGGLE, IMAGE }

    /** One block read out of a page: what it is, and the exact text it owns. */
    data class Seed(val kind: Kind, val content: String)

    /** The kind a block of this text is, judged by its first line that says something. */
    fun kindOf(text: String): Kind {
        val first = text.split("\n").firstOrNull { it.isNotBlank() } ?: return Kind.TEXT
        val trimmed = first.trim()
        if (Toggles.header(first) != null) return Kind.TOGGLE
        if (RichText.isTableRow(first)) return Kind.TABLE
        if (trimmed.startsWith("#")) return Kind.HEADING
        if (trimmed.startsWith(">")) return Kind.QUOTE
        if (trimmed.startsWith("- [ ]") || trimmed.startsWith("- [x]") || trimmed.startsWith("- [X]")) return Kind.CHECK
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") ||
            trimmed.startsWith("•") || trimmed.startsWith("°") || trimmed.startsWith("٭") ||
            trimmed.startsWith("▪") || trimmed.startsWith("◦")) return Kind.LIST
        if (trimmed.matches(Regex("^\\d{1,3}\\. .*"))) return Kind.LIST
        // Ordered letter lists (a. A. أ. I.) are lists in storage too, so their
        // style survives a rewrite exactly as written.
        val ordered = Regex("^([^\\s.]{1,10})[.)] .*").find(trimmed)
        if (ordered != null && ListFormat.orderedStyleOf(ordered.groupValues[1]) != null) {
            return Kind.LIST
        }
        if (trimmed.startsWith("![")) return Kind.IMAGE
        if (trimmed.length >= 3 && trimmed.all { it == '\u2500' || it == '-' }) return Kind.DIVIDER
        return Kind.TEXT
    }

    /**
     * Cuts [markdown] into blocks at its blank lines, keeping every character: the blank lines
     * that separate two blocks belong to the block before them.
     */
    fun split(markdown: String): List<Seed> {
        if (markdown.isEmpty()) return emptyList()
        val seeds = mutableListOf<Seed>()
        var index = 0
        val length = markdown.length
        while (index < length) {
            var cursor = index
            var end = length
            while (cursor < length) {
                val newline = markdown.indexOf('\n', cursor)
                if (newline < 0) break
                if (newline + 1 < length && markdown[newline + 1] == '\n') {
                    var stop = newline + 1
                    while (stop < length && markdown[stop] == '\n') stop++
                    end = stop
                    break
                }
                cursor = newline + 1
            }
            val content = markdown.substring(index, end)
            seeds += Seed(kindOf(content), content)
            index = end
        }
        return seeds
    }

    /** Puts a page back together. The inverse of [split], exactly. */
    fun join(blocks: List<String>): String = blocks.joinToString("")

    /**
     * What a brand new block holds: an empty line, ready to be written on. It carries the blank
     * line that keeps it apart from whatever follows it.
     */
    fun emptyBlock(): String = "\n\n"
}
