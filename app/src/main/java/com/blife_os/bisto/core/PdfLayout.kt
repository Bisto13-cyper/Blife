package com.blife_os.bisto.core

/**
 * Laying a page out on paper.
 *
 * Two rules decide everything here: a line is never cut in half, and a page is never allowed to run
 * off the bottom of the sheet. Text is wrapped at word boundaries, and the wrapped lines are then
 * handed out to pages that have room for them, so a long note becomes as many pages as it needs and
 * a table row stays on one line rather than being clipped.
 */
object PdfLayout {

    /** One line as it will be drawn: what it says and how much room it takes. */
    data class Row(val text: String, val height: Float, val monospace: Boolean = false)

    /**
     * Breaks [text] into lines that fit [width], given a way to measure a string.
     *
     * Words are kept whole; a word longer than the whole width is broken, because the alternative
     * is a line that runs off the page.
     */
    fun wrap(text: String, width: Float, measure: (String) -> Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        words.forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            when {
                measure(candidate) <= width -> {
                    current = StringBuilder(candidate)
                }
                current.isEmpty() -> {
                    // A single word wider than the page: break it where it has to break.
                    var rest = word
                    while (measure(rest) > width && rest.length > 1) {
                        var take = rest.length - 1
                        while (take > 1 && measure(rest.substring(0, take)) > width) take--
                        lines += rest.substring(0, take)
                        rest = rest.substring(take)
                    }
                    current = StringBuilder(rest)
                }
                else -> {
                    lines += current.toString()
                    current = StringBuilder(word)
                }
            }
        }
        lines += current.toString()
        return lines
    }

    /**
     * Hands [rows] out to pages that have [pageHeight] to fill, never splitting a row and never
     * letting one run past the bottom.
     */
    fun paginate(rows: List<Row>, pageHeight: Float): List<List<Row>> {
        if (rows.isEmpty()) return emptyList()
        val pages = mutableListOf<List<Row>>()
        var page = mutableListOf<Row>()
        var used = 0f
        rows.forEach { row ->
            if (used + row.height > pageHeight && page.isNotEmpty()) {
                pages += page
                page = mutableListOf()
                used = 0f
            }
            page += row
            used += row.height
        }
        if (page.isNotEmpty()) pages += page
        return pages
    }
}
