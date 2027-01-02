package com.blife_os.bisto.core

/**
 * A note as a Markdown file, and a Markdown file as a note.
 *
 * The two directions are written to agree on everything portable Markdown can say: exporting a
 * note and importing the result gives back the same title, the same pages and the same text —
 * headings, tables, checklists, quotes, links, underline and images included. Pages are kept
 * apart by the same page-break line the app already uses, and the title is the file's first
 * heading, which is what every other Markdown tool expects to find there.
 *
 * App-only constructs are converted, never silently dropped, and every conversion that loses
 * something is named: [exportWarnings] says what an export could not carry (ink colours, a
 * toggle's open/closed state, image size and alignment), and [import] reports what it kept as
 * plain text (frontmatter, raw HTML, footnotes, relative image paths). Warnings are
 * `"code: sentence"` strings so a screen can localise by the code or show the sentence as-is.
 *
 * Table colours travel as an HTML comment directly above the table, which
 * every other Markdown tool renders as nothing and a plain pipe table
 * remains underneath for tools that strip comments:
 *
 *     <!-- blife:table-style v=1 tableStyleV=1,tableBg=#112233,tableHeader=#445566 -->
 *     | a | b |
 *     | --- | --- |
 *
 * The payload is the block-data encoding itself ([Tables.encodeColors]
 * plus the `tableMerge` spans, see TableMerge), so export and import
 * cannot drift apart. [import] consumes the comment and reports the
 * colours in [Document.tableColors] and the merged-cell spans in
 * [Document.tableMerges], aligned page by page and table by table (an
 * uncoloured table is an empty [Tables.TableColors], an unmerged one an
 * empty span list); a comment not immediately followed by a table is
 * kept as ordinary text. Tables inside a toggle body are counted for
 * alignment but carry no colours or merges in Markdown (the toggle
 * itself exports expanded).
 */
object MarkdownFile {

    data class Document(
        val title: String,
        val pages: List<String>,
        /** What the import kept as plain text or could not resolve, as `"code: sentence"`. */
        val warnings: List<String> = emptyList(),
        /**
         * Table colours from `blife:table-style` comments: one list per
         * page, one entry per table on that page in order (empty colours
         * for a table that carried none).
         */
        val tableColors: List<List<Tables.TableColors>> = emptyList(),
        /**
         * Merged-cell spans from the same comments, aligned exactly
         * like [tableColors] (empty list for an unmerged table).
         */
        val tableMerges: List<List<List<CellSpan>>> = emptyList()
    ) {
        /** The app-local pictures the pages point at, in order, without repeats. */
        val imageTargets: List<String>
            get() = pages.flatMap { MarkdownFile.imageTargets(it) }.distinct()
    }

    /**
     * What a note becomes on disk: portable Markdown. The app's own furniture is translated —
     * custom bullets (`•`, `°`, `٭`) become `-`, a `─` divider becomes `---`, ink markers are
     * stripped keeping the words, a toggle becomes a heading with its body as plain text — and
     * image targets pass through [imageRewrite] so the caller can point them at accompanying
     * files or data URIs. Underline (`<u>`) is already portable and is kept.
     */
    fun export(
        title: String,
        pages: List<String>,
        mentionLabel: (EntityRef) -> String? = { null },
        /**
         * Table colours to embed, one list per page aligned with that
         * page's tables in order; missing pages/tables export as plain
         * pipe tables.
         */
        tableColors: List<List<Tables.TableColors>> = emptyList(),
        /** Merged-cell spans to embed, aligned like [tableColors]. */
        tableMerges: List<List<List<CellSpan>>> = emptyList(),
        // Last, so existing trailing-lambda image rewrites keep binding here.
        imageRewrite: (String) -> String = { it }
    ): String {
        val clean = pages.mapIndexed { pageIndex, page ->
            portablePage(
                page.replace("\r\n", "\n").replace("\r", "\n"),
                imageRewrite, mentionLabel,
                tableColors.getOrElse(pageIndex) { emptyList() },
                tableMerges.getOrElse(pageIndex) { emptyList() }
            )
        }
        val body = clean.joinToString("\n\n" + NotePages.MARKER + "\n\n")
        val heading = Mentions.plainText(title, mentionLabel)
            .trim().replace("\n", " ")
        val text = if (heading.isEmpty()) body else "# " + heading + "\n\n" + body
        return text.trimEnd('\n') + "\n"
    }

    /**
     * What [export] cannot carry, named before the file is written so nothing is lost quietly.
     * An empty list means the export is faithful.
     */
    fun exportWarnings(title: String, pages: List<String>): List<String> {
        val all = pages.joinToString("\n")
        val warnings = mutableListOf<String>()
        if (title.contains("\n")) {
            warnings += "title: the title is exported as one heading line; its line breaks become spaces."
        }
        if (Mentions.findAll(all).isNotEmpty()) {
            warnings += "mentions: references are exported as @Title text; the link " +
                "back to the original item does not travel in Markdown."
        }
        if (inkMarker.containsMatchIn(all)) {
            warnings += "ink-colours: coloured words are exported as plain text; the colours are lost."
        }
        if (pages.any { page -> page.split("\n").any { Toggles.headerAt(it) != null } }) {
            warnings += "toggle-state: toggle blocks are exported expanded as a heading and plain " +
                "text; whether they were open or closed is lost."
        }
        if (pages.any { page -> page.split("\n").any { customBullet(it) != null } }) {
            warnings += "custom-bullets: •, ° and ٭ bullets are exported as plain '-' bullets."
        }
        if (pages.any { page -> page.split("\n").any { isBoxDivider(it) } }) {
            warnings += "divider: ─ dividers are exported as '---'."
        }
        if (pages.any { imageTargets(it).isNotEmpty() || it.contains("![") }) {
            warnings += "image-layout: image size, alignment and crop live in the app and are not " +
                "written to Markdown; the pictures themselves are referenced by path, whole."
        }
        if (pages.size > 1) {
            warnings += "page-breaks: pages are separated by '${NotePages.MARKER}' lines, which " +
                "other Markdown tools will show as ordinary text."
        }
        return warnings
    }

    /**
     * A file read back as a note. The first `# ` heading becomes the title (it is kept, as the
     * title, not thrown away), pages split on the page-break line, and anything the app has no
     * editor for — frontmatter, raw HTML, footnotes, reference links, math — is kept as ordinary
     * text and named in [Document.warnings]. Relative image targets are listed there too, so
     * the caller can go and find the files.
     */
    fun import(text: String): Document {
        val normalised = text.replace("\r\n", "\n").replace("\r", "\n")
        val warnings = mutableListOf<String>()
        val lines = normalised.split("\n").toMutableList()

        // Frontmatter is kept verbatim at the top of the first page; only the title search and
        // the warning know it is there.
        val frontmatterEnd = frontmatterEnd(lines)
        if (frontmatterEnd > 0) {
            warnings += "frontmatter: the --- frontmatter block is kept as plain text at the " +
                "top of the first page."
        }

        var title = ""
        val searchFrom = if (frontmatterEnd > 0) frontmatterEnd else 0
        val firstIndex = (searchFrom until lines.size).firstOrNull { lines[it].isNotBlank() }
        if (firstIndex != null) {
            val first = lines[firstIndex].trimStart()
            if (first.startsWith("# ") && !first.startsWith("## ")) {
                title = first.removePrefix("# ").trim()
                // The heading and the blank line under it are the title, not a block of the page.
                lines.removeAt(firstIndex)
                if (lines.getOrNull(firstIndex)?.isBlank() == true) lines.removeAt(firstIndex)
            }
        }

        val body = lines.joinToString("\n")
        val pages = mutableListOf<String>()
        val current = StringBuilder()
        body.split("\n").forEach { line ->
            if (NotePages.isBreak(line)) {
                // The blank lines around a page break are the separator, not the page.
                pages += current.toString().trimEnd('\n')
                current.clear()
            } else {
                if (current.isNotEmpty()) current.append('\n')
                current.append(line)
            }
        }
        pages += current.toString().trimEnd('\n')
        // A file that is only a title still has one (empty) page, never zero.
        val splitPages = pages.ifEmpty { listOf("") }
        // Table-style comments are consumed into Document.tableColors;
        // the page text keeps only the plain pipe table.
        val extracted = splitPages.map { extractTableColors(it) }
        val finalPages = extracted.map { it.first }
        val finalTableColors = extracted.map { it.second }
        val finalTableMerges = extracted.map { it.third }

        unsupported(body).forEach { code ->
            warnings += when (code) {
                "html" -> "html: raw HTML is kept as plain text."
                "footnote" -> "footnote: footnotes are kept as plain text."
                "reference-link" -> "reference-link: reference-style links are kept as plain text."
                "math" -> "math: $$ math is kept as plain text."
                else -> "$code: kept as plain text."
            }
        }
        val relative = finalPages.flatMap { imageTargets(it) }
            .filter { !it.startsWith("/") && !it.contains("://") && !it.startsWith("data:") }
            .distinct()
        if (relative.isNotEmpty()) {
            warnings += "relative-images: these image paths are relative and need their files " +
                "alongside the import: " + relative.joinToString(", ")
        }
        return Document(title, finalPages, warnings, finalTableColors, finalTableMerges)
    }

    /** The app-local pictures a note points at, in order, without repeats. */
    fun imageTargets(markdown: String): List<String> =
        markdown.split("\n")
            .mapNotNull { Images.parse(it)?.target }
            .filter { target -> !target.startsWith("http://") && !target.startsWith("https://") }
            .distinct()

    /**
     * Markdown the app has no dedicated editor for. The text is kept either way; this is only so
     * an import can say what it kept as plain text instead of pretending it understood it.
     * `<u>...</u>` is the app's own underline, so it does not count as raw HTML.
     */
    fun unsupported(markdown: String): List<String> {
        val found = mutableListOf<String>()
        val text = markdown.replace("\r\n", "\n")
            .replace("<u>", "").replace("</u>", "")
        if (Regex("<[a-zA-Z][^>]*>").containsMatchIn(text)) found += "html"
        if (Regex("(?m)^\\[\\^[^]]+]:").containsMatchIn(text)) found += "footnote"
        if (Regex("(?m)^\\[[^]]+]:\\s*\\S+").containsMatchIn(text)) found += "reference-link"
        if (text.contains("$$")) found += "math"
        return found
    }

    /** The page-break line an export writes, so the app's own files and this format agree. */
    val pageBreak: String get() = NotePages.MARKER

    // ---------- export translation ----------

    private val inkMarker = Regex("\\[\\[(?:[rgbypoktw]|/)]]")
    private val inlineImage = Regex("!\\[((?:\\\\.|[^\\]])*)]\\(([^)]*)\\)")

    /** The comment line carrying one table's colours (and merged-cell
     *  spans) above the table. The payload is the block-data encoding,
     *  so a table with colours and merges round-trips both. */
    fun tableStyleComment(
        colors: Tables.TableColors,
        merges: List<CellSpan> = emptyList()
    ): String {
        val payload = TableMerge.encode(Tables.encodeColors("", colors), merges)
        return "<!-- blife:table-style v=1 " + payload + " -->"
    }

    private val tableStylePattern = Regex(
        "^<!--\\s*blife:table-style\\s+v=(\\d+)\\s+(\\S+)\\s*-->$"
    )

    /** Colours from a table-style comment line, or null when it is not one. */
    fun parseTableStyleComment(line: String): Tables.TableColors? {
        val match = tableStylePattern.matchEntire(line.trim()) ?: return null
        // A newer version still yields every known key, like block data.
        return Tables.parseColors(match.groupValues[2])
    }

    /** Merged-cell spans from a table-style comment line (empty when
     *  the comment carries none or is not a table-style comment). */
    fun parseTableMergeComment(line: String): List<CellSpan> {
        val match = tableStylePattern.matchEntire(line.trim()) ?: return emptyList()
        return TableMerge.parse(match.groupValues[2])
    }

    /** A table row as stored, toggle quote markers included. */
    private fun isTableRowLine(line: String): Boolean {
        var text = line.trimStart()
        while (text.startsWith(">")) {
            text = text.removePrefix(">").removePrefix(" ").trimStart()
        }
        return RichText.isTableRow(text)
    }

    /**
     * One page with its table-style comments consumed: the page text and
     * the colours aligned with its tables in order. A comment counts
     * only immediately above a table's first row; anywhere else it is
     * kept as ordinary text, exactly as written.
     */
    private fun extractTableColors(
        page: String
    ): Triple<String, List<Tables.TableColors>, List<List<CellSpan>>> {
        val lines = page.split("\n")
        val out = mutableListOf<String>()
        val colors = mutableListOf<Tables.TableColors>()
        val merges = mutableListOf<List<CellSpan>>()
        var previousWasTableRow = false
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val comment = parseTableStyleComment(line)
            val next = lines.getOrNull(index + 1)
            if (comment != null && next != null && isTableRowLine(next) &&
                !previousWasTableRow
            ) {
                // Consumed: the table below carries these colours and
                // merges. The table's own first row records them when
                // it is reached.
                var pending: Tables.TableColors? = comment
                var pendingMerges: List<CellSpan>? = parseTableMergeComment(line)
                index++
                while (index < lines.size && isTableRowLine(lines[index])) {
                    if (!previousWasTableRow) {
                        colors += pending ?: Tables.TableColors()
                        merges += pendingMerges ?: emptyList()
                        pending = null
                        pendingMerges = null
                    }
                    previousWasTableRow = true
                    out += lines[index]
                    index++
                }
                continue
            }
            if (isTableRowLine(line) && !previousWasTableRow) {
                colors += Tables.TableColors()
                merges += emptyList<CellSpan>()
            }
            previousWasTableRow = isTableRowLine(line)
            out += line
            index++
        }
        return Triple(out.joinToString("\n"), colors, merges)
    }

    /** One page with the app-only constructs translated to portable Markdown. */
    private fun portablePage(
        page: String,
        imageRewrite: (String) -> String,
        mentionLabel: (EntityRef) -> String?,
        tableColors: List<Tables.TableColors>,
        tableMerges: List<List<CellSpan>> = emptyList()
    ): String {
        val lines = page.split("\n")
        // The toggle tree line by line, so a nested toggle exports at its own
        // depth (a deeper heading, its body indented under it) instead of as
        // a raw marker line inside its parent's body.
        val toggleStates = Toggles.lineStates(page)
        val out = mutableListOf<String>()
        var tableIndex = 0
        var previousWasTableRow = false
        lines.forEachIndexed { index, line ->
            val state = toggleStates.getOrNull(index)
            val header = state?.header
            when {
                NotePages.isBreak(line) -> {
                    out += line.trim()
                    previousWasTableRow = false
                }
                header != null -> {
                    val level = minOf(1 + header.depth, 6)
                    out += "#".repeat(level) + " " +
                        portableInline(header.title, imageRewrite, mentionLabel)
                    previousWasTableRow = false
                }
                state?.inToggle == true -> {
                    // Body of a toggle: quote markers come off, nesting depth
                    // stays as indentation. Tables here count for alignment;
                    // their colours do not travel in Markdown.
                    val body = line.substring(Toggles.quoteContentStart(line))
                    if (isTableRowLine(body) && !previousWasTableRow) {
                        tableIndex++
                    }
                    previousWasTableRow = isTableRowLine(body)
                    val indent = "  ".repeat((state.quoteDepth - 1).coerceAtLeast(0))
                    out += indent + portableLine(body, imageRewrite, mentionLabel)
                }
                else -> {
                    if (isTableRowLine(line) && !previousWasTableRow) {
                        val colors = tableColors.getOrNull(tableIndex)
                            ?: Tables.TableColors()
                        val merges = tableMerges.getOrNull(tableIndex)
                            .orEmpty()
                        if (colors.any || merges.isNotEmpty()) {
                            out += tableStyleComment(colors, merges)
                        }
                        tableIndex++
                    }
                    previousWasTableRow = isTableRowLine(line)
                    out += portableLine(line, imageRewrite, mentionLabel)
                }
            }
        }
        return out.joinToString("\n")
    }

    private fun portableLine(
        line: String,
        imageRewrite: (String) -> String,
        mentionLabel: (EntityRef) -> String?
    ): String {
        if (isBoxDivider(line)) return "---"
        val bullet = customBullet(line)
        val text = if (bullet != null) bullet else line
        return portableInline(text, imageRewrite, mentionLabel)
    }

    /**
     * Mentions become their live @Title text (never the raw token), ink
     * markers come off (words kept), image targets are rewritten;
     * everything else untouched.
     */
    private fun portableInline(
        text: String,
        imageRewrite: (String) -> String,
        mentionLabel: (EntityRef) -> String?
    ): String {
        val noInk = inkMarker.replace(Mentions.plainText(text, mentionLabel), "")
        return inlineImage.replace(noInk) { match ->
            "![" + match.groupValues[1] + "](" + imageRewrite(match.groupValues[2]) + ")"
        }
    }

    /** The line with a custom bullet swapped for `-`, or null when it has none. */
    private fun customBullet(line: String): String? {
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val rest = line.substring(indent.length)
        if (rest.length >= 2 && rest[0] in "•°٭" && rest[1] == ' ') {
            return indent + "- " + rest.substring(2)
        }
        return null
    }

    /** A divider drawn with box characters, which other tools would show as a row of ─. */
    private fun isBoxDivider(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= 3 && trimmed.contains('─') &&
            trimmed.all { it == '─' || it == '-' }
    }

    /**
     * The line index just past a leading `---` frontmatter block, or 0 when there is none.
     * A block only counts as frontmatter when it closes and holds at least one `key:` line, so
     * a note that merely starts with a divider is not mistaken for metadata.
     */
    private fun frontmatterEnd(lines: List<String>): Int {
        val first = lines.indexOfFirst { it.isNotBlank() }
        if (first < 0 || lines[first].trim() != "---") return 0
        var sawKey = false
        for (index in first + 1 until lines.size) {
            val line = lines[index]
            if (line.trim() == "---" || line.trim() == "...") {
                return if (sawKey) index + 1 else 0
            }
            if (Regex("^[A-Za-z0-9_-]+\\s*:").containsMatchIn(line)) sawKey = true
            if (index - first > 100) return 0
        }
        return 0
    }
}
