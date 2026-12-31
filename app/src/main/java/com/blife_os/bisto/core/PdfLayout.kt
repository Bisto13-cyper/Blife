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
    data class Row(
        val text: String,
        val height: Float,
        val monospace: Boolean = false,
        /** What sort of line this is, so the drawer can style it without re-reading Markdown. */
        val kind: PdfRowKind = PdfRowKind.TEXT,
        /** Heading depth for [PdfRowKind.HEADING] (nested toggles go past 3); 0 otherwise. */
        val level: Int = 0,
        /** For [PdfRowKind.CHECK]: whether the box is ticked. */
        val checked: Boolean = false,
        /** For [PdfRowKind.IMAGE] and [PdfRowKind.ATTACHMENT]: where the file lives. */
        val target: String? = null
    )

    // Default row heights in points; the drawer may copy a row with its own height.
    const val TITLE_HEIGHT = 30f
    const val LINE_HEIGHT = 16f
    const val BLANK_HEIGHT = 8f
    const val DIVIDER_HEIGHT = 12f
    const val IMAGE_HEIGHT = 180f

    /**
     * Every page of a document as drawable rows, in order: the title first, then each page's
     * lines, with a [PdfRowKind.PAGE_BREAK] row between pages (and wherever a page-break line
     * sits inside a page) so [paginate] callers — or a drawer that starts a sheet per break —
     * cover the whole document, not just the page that happened to be open.
     *
     * Inline markers are stripped but their words are kept: bold, italic, underline, strike,
     * highlight, ink colours and link addresses all become plain text (backticks
     * are literal characters, kept as typed), a link
     * keeping its label. Images and attachment lines carry their target for the drawer.
     */
    fun assemble(
        title: String,
        pages: List<String>,
        mentionLabel: (EntityRef) -> String? = { null }
    ): List<Row> {
        val rows = mutableListOf<Row>()
        if (title.isNotBlank()) {
            rows += Row(
                Mentions.plainText(title, mentionLabel).trim(),
                TITLE_HEIGHT, kind = PdfRowKind.TITLE, level = 1
            )
            rows += Row("", BLANK_HEIGHT, kind = PdfRowKind.BLANK)
        }
        pages.forEachIndexed { pageIndex, page ->
            if (pageIndex > 0) rows += Row("", 0f, kind = PdfRowKind.PAGE_BREAK)
            assemblePage(mentionLabel, page.replace("\r\n", "\n").replace("\r", "\n"), rows)
        }
        return rows
    }

    private fun assemblePage(
        mentionLabel: (EntityRef) -> String?,
        page: String,
        rows: MutableList<Row>
    ) {
        val lines = page.split("\n")
        // The toggle tree line by line: a nested toggle prints as a deeper,
        // indented heading with its body indented under it, never as a raw
        // marker line inside its parent's body.
        val toggleStates = Toggles.lineStates(page)
        lines.forEachIndexed { index, line ->
            val state = toggleStates.getOrNull(index)
            val header = state?.header
            when {
                NotePages.isBreak(line) -> rows += Row("", 0f, kind = PdfRowKind.PAGE_BREAK)
                header != null -> {
                    val level = minOf(2 + header.depth, 6)
                    val indent = "    ".repeat(header.depth - 1)
                    rows += Row(
                        indent + stripInline(mentionLabel, header.title),
                        headingHeight(minOf(level, 3)),
                        kind = PdfRowKind.HEADING, level = level
                    )
                }
                state?.inToggle == true -> {
                    val body = line.substring(Toggles.quoteContentStart(line))
                    val indent = "    ".repeat((state.quoteDepth - 1).coerceAtLeast(0))
                    val before = rows.size
                    assembleLine(mentionLabel, body, rows)
                    if (indent.isNotEmpty()) {
                        for (i in before until rows.size) {
                            rows[i] = rows[i].copy(text = indent + rows[i].text)
                        }
                    }
                }
                else -> assembleLine(mentionLabel, line, rows)
            }
        }
    }

    private fun assembleLine(
        mentionLabel: (EntityRef) -> String?,
        line: String,
        rows: MutableList<Row>
    ) {
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> rows += Row("", BLANK_HEIGHT, kind = PdfRowKind.BLANK)
            isDivider(trimmed) -> rows += Row("", DIVIDER_HEIGHT, kind = PdfRowKind.DIVIDER)
            trimmed.startsWith("### ") -> rows += heading(mentionLabel, trimmed.drop(4), 3)
            trimmed.startsWith("## ") -> rows += heading(mentionLabel, trimmed.drop(3), 2)
            trimmed.startsWith("# ") -> rows += heading(mentionLabel, trimmed.drop(2), 1)
            ImageMarkdown.parse(trimmed) != null -> {
                val ref = ImageMarkdown.parse(trimmed)!!
                rows += Row(ref.alt, IMAGE_HEIGHT, kind = PdfRowKind.IMAGE, target = ref.target)
            }
            isTableSeparator(trimmed) -> Unit // the |---|---| skeleton draws nothing
            RichText.isTableRow(trimmed) -> rows += Row(
                trimmed.trim('|').split('|').joinToString("  |  ") { stripInline(mentionLabel, it.trim()) },
                LINE_HEIGHT, monospace = true, kind = PdfRowKind.TABLE
            )
            trimmed.startsWith("- [ ] ") || trimmed == "- [ ]" ->
                rows += check(mentionLabel, trimmed.removePrefix("- [ ]").trim(), checked = false)
            trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") ||
                trimmed == "- [x]" || trimmed == "- [X]" ->
                rows += check(mentionLabel, trimmed.drop(5).trim(), checked = true)
            trimmed.startsWith("> ") || trimmed == ">" ->
                rows += Row(stripInline(mentionLabel, trimmed.removePrefix(">").trim()), LINE_HEIGHT,
                    kind = PdfRowKind.QUOTE)
            bulletText(trimmed) != null ->
                rows += Row(stripInline(mentionLabel, bulletText(trimmed)!!), LINE_HEIGHT, kind = PdfRowKind.BULLET)
            numberedText(trimmed) != null ->
                rows += Row(stripInline(mentionLabel, trimmed), LINE_HEIGHT, kind = PdfRowKind.NUMBERED)
            attachmentRef(trimmed) != null -> {
                val (label, target) = attachmentRef(trimmed)!!
                rows += Row(label, LINE_HEIGHT, kind = PdfRowKind.ATTACHMENT, target = target)
            }
            else -> rows += Row(stripInline(mentionLabel, trimmed), LINE_HEIGHT, kind = PdfRowKind.TEXT)
        }
    }

    private fun heading(
        mentionLabel: (EntityRef) -> String?,
        text: String,
        level: Int
    ): Row = Row(
        stripInline(mentionLabel, text.trim()),
        headingHeight(level), kind = PdfRowKind.HEADING, level = level
    )

    private fun headingHeight(level: Int): Float = when (level) {
        1 -> 26f
        2 -> 22f
        else -> 19f
    }

    private fun check(
        mentionLabel: (EntityRef) -> String?,
        text: String,
        checked: Boolean
    ): Row = Row(
        stripInline(mentionLabel, text), LINE_HEIGHT,
        kind = PdfRowKind.CHECK, checked = checked
    )

    private fun isDivider(trimmed: String): Boolean =
        trimmed.length >= 3 && trimmed.all { it == '─' || it == '-' } &&
            !NotePages.isBreak(trimmed)

    private fun isTableSeparator(trimmed: String): Boolean =
        RichText.isTableRow(trimmed) &&
            trimmed.trim('|').split('|').all { cell ->
                val c = cell.trim().trim(':')
                c.length >= 3 && c.all { it == '-' }
            }

    /** The words after a bullet marker (`-`, `•`, `°`, `٭`), or null when there is none. */
    private fun bulletText(trimmed: String): String? =
        if (trimmed.length >= 2 && trimmed[0] in "-•°٭" && trimmed[1] == ' ') trimmed.drop(2)
        else null

    /** True for `1. text` style lines; the number itself is kept in the row text. */
    private fun numberedText(trimmed: String): String? {
        val digits = trimmed.takeWhile { it.isDigit() }.length
        return if (digits in 1..3 && trimmed.getOrNull(digits) == '.' &&
            trimmed.getOrNull(digits + 1) == ' '
        ) trimmed else null
    }

    /**
     * A line that is only a link to a file — `[report.pdf](attachments/report.pdf)` — is an
     * attachment, not a sentence. A web link on its own stays ordinary text with its label.
     */
    private fun attachmentRef(trimmed: String): Pair<String, String>? {
        val match = Regex("^\\[([^\\]]+)]\\(([^)]+)\\)$").matchEntire(trimmed) ?: return null
        val target = match.groupValues[2].trim()
        if (target.startsWith("http://") || target.startsWith("https://") ||
            target.startsWith("mailto:")
        ) return null
        return match.groupValues[1] to target
    }

    private val inkMarker = Regex("\\[\\[(?:[rgbypoktw]|/)]]")
    private val inlineImage = Regex("!\\[((?:\\\\.|[^\\]])*)]\\([^)]*\\)")
    private val inlineLink = Regex("\\[([^\\]]*)]\\([^)]*\\)")

    /**
     * Inline furniture off, words kept: mentions as live @Title text
     * (never the raw token), markers, ink, underline tags, link addresses.
     */
    private fun stripInline(
        mentionLabel: (EntityRef) -> String?,
        text: String
    ): String {
        var out = inkMarker.replace(Mentions.plainText(text, mentionLabel), "")
        out = out.replace("<u>", "").replace("</u>", "")
        out = inlineImage.replace(out) { it.groupValues[1] }
        out = inlineLink.replace(out) { it.groupValues[1] }
        out = out.replace("**", "").replace("~~", "").replace("==", "")
        out = Regex("\\*([^*]+)\\*").replace(out) { it.groupValues[1] }
        return out
    }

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


/** What sort of line a [PdfLayout.Row] is, decided once in core so the drawer only styles it. */
enum class PdfRowKind {
    TITLE, HEADING, TEXT, BULLET, NUMBERED, CHECK, QUOTE, TABLE,
    DIVIDER, IMAGE, ATTACHMENT, PAGE_BREAK, BLANK
}
