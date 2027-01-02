package com.blife_os.bisto.core

/**
 * Which formatting is in effect at the caret / over the selection, so the toolbar can show
 * it instead of leaving the writer to guess whether Bold is on. Read from the same render
 * the editor draws with, so what is highlighted on the button is what is on the page —
 * including a pending empty pair (`**` + caret + `**`) waiting for the next typed words.
 */
data class ActiveFormats(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val highlight: Boolean = false,
    val link: Boolean = false,
    val quote: Boolean = false,
    val bullet: Boolean = false,
    val numbered: Boolean = false,
    val check: Boolean = false,
    /** 0 = normal text, 1..3 = heading level of the caret's line. */
    val headingLevel: Int = 0,
    /** The ink colouring the selection / waiting at the caret, or null for default ink. */
    val ink: NoteInk? = null,
    /** Exact picker colour at the caret (`[[#RRGGBB]]`), when that is what colours it. */
    val inkHex: String? = null,
    /** Ordered-list style of the caret's line (NUMBER/ROMAN/a./A./أ.), if it is one. */
    val listStyle: ListStyle? = null
) {
    /** The toolbar actions that should draw in their active state. */
    fun activeActions(): Set<EditorAction> = buildSet {
        if (bold) add(EditorAction.BOLD)
        if (italic) add(EditorAction.ITALIC)
        if (underline) add(EditorAction.UNDERLINE)
        if (strike) add(EditorAction.STRIKE)
        if (highlight) add(EditorAction.HIGHLIGHT)
        if (link) add(EditorAction.LINK)
        if (quote) add(EditorAction.QUOTE)
        if (bullet) add(EditorAction.BULLET)
        if (numbered) add(EditorAction.NUMBER)
        if (check) add(EditorAction.CHECK)
        if (headingLevel > 0) add(EditorAction.HEADING)
        if (ink != null || inkHex != null) add(EditorAction.COLOUR)
    }
}

object FormatState {

    /**
     * The formatting at [start]..[end] in the stored [text] (markers included, as the
     * focused block reports its selection). A span counts when it overlaps a real selection,
     * or contains the caret — boundaries included, so the caret sitting inside a pending
     * empty pair or at the end of a bold word still reads as bold.
     */
    fun detect(text: String, start: Int, end: Int): ActiveFormats {
        val from = minOf(start, end).coerceIn(0, text.length)
        val to = maxOf(start, end).coerceIn(0, text.length)
        val rendered = RichText.render(text)
        val visibleFrom = rendered.origToVisible[from]
        val visibleTo = rendered.origToVisible[to]

        fun spanActive(kind: SpanKind): TextSpan? = rendered.spans.firstOrNull { span ->
            span.kind == kind && if (visibleFrom == visibleTo) {
                visibleFrom in span.start..span.end
            } else {
                span.start < visibleTo && visibleFrom < span.end ||
                    (span.start == span.end && span.start in visibleFrom..visibleTo)
            }
        }

        // A pending empty pair waiting for typed words renders as no span at all (empty
        // spans are filtered), so read it from the source: caret between the two halves.
        fun pending(open: String, close: String = open): Boolean =
            from == to && from >= open.length &&
                text.regionMatches(from - open.length, open, 0, open.length) &&
                text.regionMatches(from, close, 0, close.length)
        val pendingRun = if (from == to) {
            NoteInkMarkup.runs(text).firstOrNull {
                it.contentStart == from && it.contentEnd == from
            }
        } else {
            null
        }

        val line = rendered.lines.firstOrNull { visibleFrom in it.start..it.end }
            ?: rendered.lines.lastOrNull()
        return ActiveFormats(
            bold = spanActive(SpanKind.BOLD) != null || pending("**"),
            italic = spanActive(SpanKind.ITALIC) != null ||
                (pending("*") && !pending("**")),
            underline = spanActive(SpanKind.UNDERLINE) != null || pending("<u>", "</u>"),
            strike = spanActive(SpanKind.STRIKE) != null || pending("~~"),
            highlight = spanActive(SpanKind.HIGHLIGHT) != null || pending("=="),
            link = spanActive(SpanKind.LINK) != null,
            quote = line?.kind == LineKind.QUOTE,
            bullet = line?.kind == LineKind.BULLET,
            numbered = line?.kind == LineKind.NUMBERED,
            check = line?.kind == LineKind.CHECK_OPEN || line?.kind == LineKind.CHECK_DONE,
            headingLevel = when (line?.kind) {
                LineKind.HEADING1 -> 1
                LineKind.HEADING2 -> 2
                LineKind.HEADING3 -> 3
                else -> 0
            },
            ink = spanActive(SpanKind.INK)?.ink ?: pendingRun?.ink,
            inkHex = spanActive(SpanKind.INK)?.inkHex ?: pendingRun?.hex,
            listStyle = run {
                val lineStart = text.lastIndexOf('\n', (from - 1).coerceAtLeast(0))
                    .let { if (it < 0 || from == 0) 0 else it + 1 }
                val lineEnd = text.indexOf('\n', from).let { if (it < 0) text.length else it }
                val previousLine = if (lineStart == 0) null else {
                    val prevEnd = lineStart - 1
                    val prevStart = text.lastIndexOf('\n', (prevEnd - 1).coerceAtLeast(0))
                        .let { if (it < 0 || prevEnd == 0) 0 else it + 1 }
                    text.substring(prevStart, prevEnd)
                }
                MarkdownTyping.classify(
                    text.substring(lineStart, lineEnd), previousLine
                ).style
            }
        )
    }
}
