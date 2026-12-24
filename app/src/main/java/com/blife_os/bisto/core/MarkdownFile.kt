package com.blife_os.bisto.core

/**
 * A note as a Markdown file, and a Markdown file as a note.
 *
 * The two directions are written to agree: exporting a note and importing the result gives back the
 * same title and the same pages, so a file that leaves the app can come home again. Pages are kept
 * apart by the same page-break line the app already uses, and the title is the file's first
 * heading, which is what every other Markdown tool expects to find there.
 *
 * Nothing is ever dropped on import. Constructs the app has no special editor for - raw HTML, a
 * footnote, a reference link - are kept as ordinary text and named in [unsupported], so the file is
 * never silently cut down to what the app happens to understand.
 */
object MarkdownFile {

    data class Document(val title: String, val pages: List<String>)

    /** What a note becomes on disk. Line endings are normalised, nothing else is touched. */
    fun export(title: String, pages: List<String>): String {
        val clean = pages.map { it.replace("\r\n", "\n").replace("\r", "\n") }
        val body = clean.joinToString("\n\n" + NotePages.MARKER + "\n\n")
        val heading = title.trim()
        val text = if (heading.isEmpty()) body else "# " + heading + "\n\n" + body
        return text.trimEnd('\n') + "\n"
    }

    /** A file read back as a note. A leading heading becomes the title and nothing else changes. */
    fun import(text: String): Document {
        val normalised = text.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalised.split("\n").toMutableList()
        var title = ""
        val first = lines.firstOrNull { it.isNotBlank() }
        if (first != null && first.trimStart().startsWith("# ") && !first.trimStart().startsWith("## ")) {
            val index = lines.indexOf(first)
            title = first.trimStart().removePrefix("# ").trim()
            // The heading and the blank line under it are the title, not a block of the page.
            lines.removeAt(index)
            if (lines.getOrNull(index)?.isBlank() == true) lines.removeAt(index)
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
        return Document(title, pages)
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
     */
    fun unsupported(markdown: String): List<String> {
        val found = mutableListOf<String>()
        val text = markdown.replace("\r\n", "\n")
        if (Regex("<[a-zA-Z][^>]*>").containsMatchIn(text)) found += "html"
        if (Regex("(?m)^\\[\\^[^]]+]:").containsMatchIn(text)) found += "footnote"
        if (Regex("(?m)^\\[[^]]+]:\\s*\\S+").containsMatchIn(text)) found += "reference-link"
        if (text.contains("$$")) found += "math"
        return found
    }

    /** The page-break line an export writes, so the app's own files and this format agree. */
    val pageBreak: String get() = NotePages.MARKER
}
