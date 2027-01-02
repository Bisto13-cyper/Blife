package com.blife_os.bisto.core

/**
 * A note can be several pages long. A page break is one line of its own, so the note is still
 * plain text, still searchable, and still survives export; the editor draws it as a rule and the
 * page buttons jump between the starts of the pages.
 */
object NotePages {

    const val MARKER = "--- page ---"

    fun isBreak(line: String): Boolean = line.trim() == MARKER

    /** Where each page begins, in the stored text. There is always at least one page. */
    fun starts(text: String): List<Int> {
        val found = mutableListOf(0)
        var index = 0
        while (index <= text.length) {
            val newline = text.indexOf('\n', index)
            val end = if (newline < 0) text.length else newline
            if (isBreak(text.substring(index, end))) {
                found += if (newline < 0) text.length else newline + 1
            }
            if (newline < 0) break
            index = newline + 1
        }
        return found
    }

    fun count(text: String): Int = starts(text).size

    /** Where a page begins, counted from zero. Out-of-range pages clamp to the nearest real one. */
    fun startOf(text: String, pageIndex: Int): Int {
        val all = starts(text)
        if (all.isEmpty()) return 0
        return all[pageIndex.coerceIn(0, all.size - 1)]
    }

    /** Which page the caret is on, counting from one. */
    fun pageAt(text: String, offset: Int): Int {
        val at = offset.coerceIn(0, text.length)
        val found = starts(text)
        var page = 1
        for (i in found.indices) {
            if (found[i] <= at) page = i + 1
        }
        return page
    }

    /** The caret position for the start of the page before or after the one the caret is on. */
    fun jump(text: String, offset: Int, forward: Boolean): Int {
        val at = offset.coerceIn(0, text.length)
        val found = starts(text)
        val current = pageAt(text, at)
        val target = if (forward) current + 1 else current - 1
        if (target < 1 || target > found.size) return at
        return found[target - 1]
    }

    /** A new page below the one the caret is on, with the caret already on it. */
    fun addPage(text: String, offset: Int): TextEdit {
        val at = offset.coerceIn(0, text.length)
        val found = starts(text)
        val page = pageAt(text, at)
        val nextStart = if (page < found.size) found[page] else text.length
        val insertAt = if (page < found.size) {
            // Put the new page before the break that ends this one.
            (nextStart - MARKER.length - 1).coerceAtLeast(0)
        } else text.length
        val block = "\n" + MARKER + "\n"
        val next = text.substring(0, insertAt) + block + text.substring(insertAt)
        val caret = insertAt + block.length
        return TextEdit(next, caret, caret)
    }

    /**
     * The pages held in a one-string document, with the marker lines themselves removed and every
     * other character kept. This is what turns an existing note into real pages during the
     * migration, so nothing he wrote is lost and no empty page is invented.
     */
    fun split(text: String): List<String> {
        if (text.isEmpty()) return listOf("")
        val pages = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index <= text.length) {
            val newline = text.indexOf('\n', index)
            val end = if (newline < 0) text.length else newline
            val line = text.substring(index, end)
            if (isBreak(line)) {
                pages += current.toString()
                current.setLength(0)
            } else {
                current.append(line)
                if (newline >= 0) current.append('\n')
            }
            if (newline < 0) break
            index = newline + 1
        }
        pages += current.toString()
        // A trailing newline before the next marker belongs to the page boundary, not to the text.
        val cleaned = pages.map { it.removeSuffix("\n") }
        // A document that ends on a marker has nothing after it: that is not a second blank page,
        // it is the end of the last one, so it is dropped instead of inventing an empty page.
        val trimmed = if (cleaned.size > 1 && cleaned.last().isEmpty()) cleaned.dropLast(1) else cleaned
        return trimmed.ifEmpty { listOf("") }
    }

    /** The one-string form of [pages], which is what the migration writes back and search reads. */
    fun join(pages: List<String>): String =
        pages.joinToString("\n" + MARKER + "\n")
}
