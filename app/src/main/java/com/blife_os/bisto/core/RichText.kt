package com.blife_os.bisto.core

/**
 * The little language a note is written in, and what it looks like on screen.
 *
 * Everything here is plain text in, data out: no Android, no Compose, so the editor's rendering and
 * its cursor can be tested without a phone. The editor writes Markdown as the writer types, and
 * this reader hides the furniture (`# `, `**`, `[[r]]`) and says which words are big, bold, coloured
 * or struck through.
 */
enum class LineKind { HEADING1, HEADING2, HEADING3, BULLET, NUMBERED, CHECK_OPEN, CHECK_DONE, QUOTE, CODE, DIVIDER, TABLE, TEXT }

enum class SpanKind { BOLD, ITALIC, UNDERLINE, STRIKE, CODE, HIGHLIGHT, LINK, INK, TOGGLE_MARKER, MENTION }

/** One styled stretch, in the coordinates of the text as stored. */
data class TextSpan(
    val start: Int,
    val end: Int,
    val kind: SpanKind,
    val ink: NoteInk? = null,
    /** Exact colour of an INK span from the Color Picker (`[[#RRGGBB]]`); null for palette ink. */
    val inkHex: String? = null,
    /** Where a [SpanKind.LINK] span points; null for every other kind. */
    val linkTarget: String? = null,
    /** What a [SpanKind.MENTION] span references; null for every other kind. */
    val mentionRef: EntityRef? = null
)

/** One line as the editor sees it, in visible coordinates. */
data class LineInfo(val start: Int, val end: Int, val kind: LineKind)

/**
 * What the field shows: the visible characters, the styles over them, and the two maps that keep
 * the caret where the writer put it after the markers were hidden.
 */
data class RenderedText(
    val text: String,
    val spans: List<TextSpan>,
    val lines: List<LineInfo>,
    val origToVisible: IntArray,
    val visibleToOrig: IntArray,
    /** Visible toggle markers, for the editor's tappable chevrons over the text. */
    val toggleMarkers: List<ToggleMarker> = emptyList(),
    /** Divider lines as single objects, for the editor's rule overlay over the text. */
    val dividers: List<DividerLine> = emptyList()
)

/**
 * One divider line as drawn: a single placeholder character in the visible text standing
 * for the whole stored line, so the caret steps over it in one move, selecting the
 * placeholder selects exactly [origStart]..[origEnd] (the stored divider, copied/moved
 * as one), and the editor draws one continuous rule over its line instead of the stored
 * row of `─` characters wrapping.
 */
data class DividerLine(
    /** Offset of the placeholder character in the visible text. */
    val visibleOffset: Int,
    /** Stored offset where the divider line's characters start. */
    val origStart: Int,
    /** Stored offset just past the divider line's characters (before any newline). */
    val origEnd: Int,
    /** Line index of the divider in the stored text. */
    val startLine: Int
)

/** One toggle header's marker as drawn: where it sits in the visible text, and its state. */
data class ToggleMarker(
    /** Offset of the marker glyph in the visible text. */
    val visibleOffset: Int,
    /** Line index of the header in the stored text, for [Toggles.setCollapsed]. */
    val startLine: Int,
    val collapsed: Boolean,
    /** Indent level of the header (0 at the top), uncapped. */
    val level: Int,
    val title: String
)

object RichText {

    private const val CHECK_OPEN_GLYPH = "\u2610 "
    private const val CHECK_DONE_GLYPH = "\u2611 "

    /** The prefix a line starts with, how long it is, and the glyph that replaces it, if any. */
    private data class Prefix(
        val kind: LineKind,
        val length: Int,
        val glyph: String? = null,
        /** Leading spaces kept visible before the marker (nested lists stay nested). */
        val indent: Int = 0
    )

    private fun prefixOf(line: String): Prefix? {
        // Indented conversions (up to 3 spaces, as MarkdownTyping stores them) hide the
        // marker too; the indent itself stays visible as the line's inset.
        val indent = line.takeWhile { it == ' ' }.length
        if (indent in 1..3) {
            val rest = line.substring(indent)
            val inner = prefixOf(rest)
            if (inner != null && inner.length > 0) {
                return Prefix(inner.kind, indent + inner.length, inner.glyph, indent)
            }
        }
        if (line.startsWith("### ")) return Prefix(LineKind.HEADING3, 4)
        if (line.startsWith("## ")) return Prefix(LineKind.HEADING2, 3)
        if (line.startsWith("# ")) return Prefix(LineKind.HEADING1, 2)
        if (line.startsWith("> ")) return Prefix(LineKind.QUOTE, 2)
        if (line.startsWith("- [ ] ") || line == "- [ ]") return Prefix(LineKind.CHECK_OPEN, minOf(6, line.length), CHECK_OPEN_GLYPH)
        if (line.startsWith("- [x] ") || line.startsWith("- [X] ")) return Prefix(LineKind.CHECK_DONE, 6, CHECK_DONE_GLYPH)
        if (line == "- [x]" || line == "- [X]") return Prefix(LineKind.CHECK_DONE, 5, CHECK_DONE_GLYPH)
        if (line.length >= 2 && line[0] in "•°٭▪◦" && line[1] == ' ') {
            return Prefix(LineKind.BULLET, 2, line.substring(0, 2))
        }
        if (line.length == 1 && line[0] in "•°٭▪◦") return Prefix(LineKind.BULLET, 1, line)
        if (NotePages.isBreak(line)) return Prefix(LineKind.DIVIDER, 0)
        if (isDividerLine(line)) return Prefix(LineKind.DIVIDER, 0)
        if (isTableRow(line)) return Prefix(LineKind.TABLE, 0)
        if (existingNumber(line)) return Prefix(LineKind.NUMBERED, 0)
        return null
    }

    private fun isDividerLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= 3 && trimmed.all { it == '\u2500' || it == '-' }
    }

    /** A table row: it starts and ends with a bar and has at least one column inside. */
    fun isTableRow(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 3) return false
        if (!trimmed.startsWith("|") || !trimmed.endsWith("|")) return false
        return trimmed.count { it == '|' } >= 3
    }

    /** The skeleton a table button drops in, with the caret in the first cell. */
    fun insertTable(text: String, selectionStart: Int): TextEdit {
        val at = selectionStart.coerceIn(0, text.length)
        val skeleton = "\n|  |  |\n|  |  |\n"
        val next = text.substring(0, at) + skeleton + text.substring(at)
        val caret = at + 2
        return TextEdit(next, caret, caret)
    }

    private fun existingNumber(line: String): Boolean {
        val trimmed = line.trimStart()
        val dot = trimmed.indexOfFirst { it == '.' || it == ')' }
        if (dot !in 1..10) return false
        // "1.5" and "e.g. this" are prose, not lists: a marker dot is followed by
        // a space or the end of the line.
        val after = trimmed.getOrNull(dot + 1)
        if (after != null && after != ' ') return false
        return ListFormat.orderedStyleOf(trimmed.substring(0, dot)) != null
    }

    /**
     * Reads [source] into what the field draws. Every marker is removed from the visible text, and
     * every character keeps a pointer back to where it came from.
     */
    /**
     * [mentionLabel] resolves a mention reference to its target's current
     * title for the inline chip (`@Title` in the text flow); null (still
     * loading, deleted, unknown) falls back to `@kind`, never the raw
     * token. The chip is a visual transformation only: every chip
     * character maps back to the token's start and the whole token maps
     * to the chip's span, so the caret treats the mention as one object
     * (like a divider) whatever the title's length, and the stored text
     * is never rewritten by rendering.
     */
    fun render(
        source: String,
        mentionLabel: (EntityRef) -> String? = { null }
    ): RenderedText {
        val visible = StringBuilder(source.length)
        val origToVisible = IntArray(source.length + 1)
        val visibleToOrig = ArrayList<Int>(source.length + 1)
        val spans = mutableListOf<TextSpan>()
        val lines = mutableListOf<LineInfo>()

        fun put(ch: Char, from: Int) {
            visibleToOrig.add(from)
            visible.append(ch)
        }

        // The toggle tree, line by line: a closed toggle hides every descendant line (nested
        // headers and their bodies included), and each line knows how far it indents. Hidden
        // lines take no room on screen, but their offsets still map into the text so the
        // caret can never land in the wrong place.
        val toggleStates = Toggles.lineStates(source)
        val toggleMarkers = mutableListOf<ToggleMarker>()
        val dividers = mutableListOf<DividerLine>()

        var lineStart = 0
        var i = 0
        var lineNumber = 0
        while (lineStart <= source.length) {
            val newline = source.indexOf('\n', lineStart)
            val lineEnd = if (newline < 0) source.length else newline
            val line = source.substring(lineStart, lineEnd)
            val lineVisibleStart = visible.length
            val toggleState = toggleStates.getOrNull(lineNumber)
            if (toggleState?.hidden == true) {
                // Hidden lines take no room, but every offset in them (the newline
                // included) maps to the next visible position - never to 0, which
                // threw the caret to the top of the block.
                for (k in 0..line.length) {
                    if (lineStart + k <= source.length) {
                        origToVisible[lineStart + k] = visible.length
                    }
                }
                lineNumber++
                val nextStart = lineStart + line.length + 1
                if (nextStart > source.length) break
                lineStart = nextStart
                continue
            }
            val toggle = toggleState?.header
            if (toggle != null) {
                for (k in 0 until line.length) origToVisible[lineStart + k] = visible.length
                // Nested toggles step right level by level, capped so deep nesting still
                // leaves room for words. The indent is drawn, never stored.
                val indent = minOf(toggleState.indentLevel, Toggles.MAX_INDENT_LEVEL) *
                    Toggles.INDENT_SPACES
                repeat(indent) { put(' ', lineStart) }
                val markerAt = visible.length
                put(if (toggle.collapsed) '\u25B8' else '\u25BE', lineStart)
                // The glyph reserves the marker's place in the text; the editor draws its
                // own larger, rotating chevron over it and makes that the tap target.
                spans += TextSpan(markerAt, markerAt + 1, SpanKind.TOGGLE_MARKER)
                toggleMarkers += ToggleMarker(
                    visibleOffset = markerAt,
                    startLine = lineNumber,
                    collapsed = toggle.collapsed,
                    level = toggleState.indentLevel,
                    title = toggle.title
                )
                put(' ', lineStart)
                put(' ', lineStart)
                val titleStart = visible.length
                // Title characters map to their real offsets in the header line, so
                // tapping or editing the title lands in the title, not at offset 0
                // of the line (which inserted typed text before the toggle marker).
                toggle.title.forEachIndexed { index, ch ->
                    val from = lineStart + toggle.titleStart + index
                    put(ch, from)
                    origToVisible[from] = visible.length - 1
                }
                lines += LineInfo(lineVisibleStart, visible.length, LineKind.TEXT)
                spans += TextSpan(titleStart, visible.length, SpanKind.BOLD)
                lineNumber++
                if (newline < 0) {
                    origToVisible[source.length] = visible.length
                    break
                }
                // The header's newline is a real visible line break: dropping it
                // glued the next line onto the title and left the newline offset
                // mapped to 0.
                origToVisible[lineEnd] = visible.length
                put('\n', lineEnd)
                lineStart = lineEnd + 1
                continue
            }
            // A divider line is one object, wherever it sits: inside a multi-line block
            // exactly as in a block of its own. The stored row of ─ (or ---) collapses
            // to a single invisible placeholder, so it can never wrap, the caret treats
            // it as one step, and selecting the placeholder selects the whole stored
            // line. The editor draws the continuous rule over this line (BlockPage).
            // A page break (--- page ---) is not a divider and keeps its words.
            if (toggleState?.inToggle != true && !NotePages.isBreak(line) &&
                isDividerLine(line)
            ) {
                val indent = line.takeWhile { it == ' ' }.length
                for (k in 0 until indent) {
                    put(' ', lineStart + k)
                    origToVisible[lineStart + k] = visible.length - 1
                }
                val placeholderAt = visible.length
                // Non-breaking space: invisible whatever colour the line wears, one
                // character wide for the caret and the selection highlight.
                put('\u00A0', lineStart + indent)
                spans += TextSpan(placeholderAt, placeholderAt + 1, SpanKind.TOGGLE_MARKER)
                val contentEnd = lineStart + line.trimEnd().length
                dividers += DividerLine(
                    visibleOffset = placeholderAt,
                    origStart = lineStart + indent,
                    origEnd = contentEnd,
                    startLine = lineNumber
                )
                for (k in indent until line.length) {
                    origToVisible[lineStart + k] =
                        if (lineStart + k == lineStart + indent) placeholderAt
                        else placeholderAt + 1
                }
                lines += LineInfo(lineVisibleStart, visible.length, LineKind.DIVIDER)
                lineNumber++
                if (newline < 0) {
                    origToVisible[source.length] = visible.length
                    break
                }
                origToVisible[lineEnd] = visible.length
                put('\n', lineEnd)
                lineStart = lineEnd + 1
                continue
            }
            val prefix = prefixOf(line)
            var index = 0
            var lineKind: LineKind? = null

            if (toggleState?.inToggle == true) {
                // A toggle's body: every quote marker comes off (nested bodies carry more
                // than one) and the line steps in under its toggle's title, level by level,
                // capped like the headers. The stored line is untouched.
                val indent = minOf(toggleState.indentLevel, Toggles.MAX_INDENT_LEVEL) *
                    Toggles.INDENT_SPACES
                repeat(indent) { put(' ', lineStart) }
                val contentStart = Toggles.quoteContentStart(line)
                for (k in 0 until contentStart) {
                    origToVisible[lineStart + k] = visible.length
                }
                index = contentStart
                lineKind = LineKind.QUOTE
            } else if (prefix != null && prefix.length > 0) {
                // The marker at the front is hidden; a checkbox keeps its box as one visible glyph.
                for (k in 0 until prefix.indent) {
                    put(' ', lineStart + k)
                    origToVisible[lineStart + k] = visible.length - 1
                }
                for (k in prefix.indent until prefix.length) {
                    origToVisible[lineStart + k] = visible.length
                }
                prefix.glyph?.let { glyph ->
                    glyph.forEach { ch -> put(ch, lineStart + prefix.indent) }
                }
                index = prefix.length
            }

            // Inline markers inside the line.
            var ink: NoteInk? = null
            var inkHex: String? = null
            var inkStart = -1
            var boldStart = -1
            var strikeStart = -1
            var italicStart = -1
            var codeStart = -1
            var highlightStart = -1
            var underlineStart = -1
            // Single pass: every check looks at the characters at [index] in place. Taking
            // line.substring(index) here made rendering O(n^2) on long lines.
            while (index < line.length) {
                val at = lineStart + index
                when {
                    Mentions.parseAt(line, index) != null -> {
                        // A mention token renders inline as a live-title
                        // chip (@Title, or @kind until the title resolves)
                        // in the visible text; the tappable card under the
                        // block stays the preview/open target, and the
                        // stored token is never rewritten by rendering.
                        // Caret mapping treats the token as one object,
                        // like a divider line: chip characters all map to
                        // the token start, the token maps to the chip span.
                        val token = Mentions.parseAt(line, index)!!
                        val label = mentionLabel(token.ref)
                            ?.replace('\n', ' ')?.trim()
                            ?.takeIf { it.isNotEmpty() }
                        val chip = "@" + (label ?: token.ref.kind.wire)
                        val chipStart = visible.length
                        chip.forEach { ch -> put(ch, at) }
                        spans += TextSpan(
                            chipStart, visible.length, SpanKind.MENTION,
                            mentionRef = token.ref
                        )
                        for (k in 0 until token.end - token.start) {
                            origToVisible[at + k] =
                                if (k == 0) chipStart else visible.length
                        }
                        index = token.end
                    }
                    line.startsWith("[[/]]", index) -> {
                        if ((ink != null || inkHex != null) && inkStart >= 0) {
                            spans += TextSpan(
                                inkStart, visible.length, SpanKind.INK, ink, inkHex = inkHex
                            )
                        }
                        ink = null
                        inkHex = null
                        inkStart = -1
                        for (k in 0 until 5) origToVisible[at + k] = visible.length
                        index += 5
                    }
                    line.startsWith("[[", index) && line.length - index > 4 && line[index + 2] != '[' -> {
                        val close = line.indexOf("]]", index) - index
                        val key = if (close == 3) line.substring(index + 2, index + 3) else null
                        val chosen = key?.let { NoteInk.fromKey(it) }
                        val chosenHex = if (close == 8) {
                            BlifeColor.normalize(line.substring(index + 2, index + 9))
                        } else {
                            null
                        }
                        if (chosen != null || chosenHex != null) {
                            ink = chosen
                            inkHex = chosenHex
                            inkStart = visible.length
                            for (k in 0 until close + 2) origToVisible[at + k] = visible.length
                            index += close + 2
                        } else {
                            put(line[index], at); origToVisible[at] = visible.length - 1; index++
                        }
                    }
                    line.startsWith("</u>", index) -> {
                        if (underlineStart >= 0) {
                            spans += TextSpan(underlineStart, visible.length, SpanKind.UNDERLINE)
                            underlineStart = -1
                        }
                        for (k in 0 until 4) origToVisible[at + k] = visible.length
                        index += 4
                    }
                    line.startsWith("<u>", index) -> {
                        if (underlineStart < 0) underlineStart = visible.length
                        for (k in 0 until 3) origToVisible[at + k] = visible.length
                        index += 3
                    }
                    line.startsWith("**", index) -> {
                        if (boldStart >= 0) {
                            spans += TextSpan(boldStart, visible.length, SpanKind.BOLD)
                            boldStart = -1
                        } else {
                            boldStart = visible.length
                        }
                        origToVisible[at] = visible.length
                        origToVisible[at + 1] = visible.length
                        index += 2
                    }
                    line.startsWith("~~", index) -> {
                        // Strikethrough: the tildes are hidden, the words are struck through.
                        if (strikeStart >= 0) {
                            spans += TextSpan(strikeStart, visible.length, SpanKind.STRIKE)
                            strikeStart = -1
                        } else {
                            strikeStart = visible.length
                        }
                        origToVisible[at] = visible.length
                        origToVisible[at + 1] = visible.length
                        index += 2
                    }
                    line.startsWith("==", index) -> {
                        if (highlightStart >= 0) {
                            spans += TextSpan(highlightStart, visible.length, SpanKind.HIGHLIGHT)
                            highlightStart = -1
                        } else {
                            highlightStart = visible.length
                        }
                        origToVisible[at] = visible.length
                        origToVisible[at + 1] = visible.length
                        index += 2
                    }
                    line[index] == '`' -> {
                        if (codeStart >= 0) {
                            spans += TextSpan(codeStart, visible.length, SpanKind.CODE)
                            codeStart = -1
                        } else {
                            codeStart = visible.length
                        }
                        origToVisible[at] = visible.length
                        index++
                    }
                    line[index] == '*' -> {
                        if (italicStart >= 0) {
                            spans += TextSpan(italicStart, visible.length, SpanKind.ITALIC)
                            italicStart = -1
                        } else {
                            italicStart = visible.length
                        }
                        origToVisible[at] = visible.length
                        index++
                    }
                    line[index] == '[' && linkPattern.matchAt(line, index) != null -> {
                        val link = linkPattern.matchAt(line, index)!!
                        val label = link.groupValues[1]
                        origToVisible[at] = visible.length
                        val labelStart = visible.length
                        for (k in label.indices) {
                            put(label[k], at + 1 + k)
                            origToVisible[at + 1 + k] = visible.length - 1
                        }
                        spans += TextSpan(labelStart, visible.length, SpanKind.LINK, linkTarget = link.groupValues[2])
                        // Everything from the end of the label to the closing bracket is hidden.
                        val hideFrom = at + 1 + label.length
                        val hideTo = at + link.value.length
                        for (k in hideFrom until hideTo) origToVisible[k] = visible.length
                        index = link.range.last + 1
                    }
                    else -> {
                        put(line[index], at)
                        origToVisible[at] = visible.length - 1
                        index++
                    }
                }
            }

            // A marker that was never closed still styles what follows it on that line.
            if (inkStart >= 0) {
                spans += TextSpan(inkStart, visible.length, SpanKind.INK, ink, inkHex = inkHex)
            }
            if (boldStart >= 0) spans += TextSpan(boldStart, visible.length, SpanKind.BOLD)
            if (italicStart >= 0) spans += TextSpan(italicStart, visible.length, SpanKind.ITALIC)
            if (codeStart >= 0) spans += TextSpan(codeStart, visible.length, SpanKind.CODE)
            if (highlightStart >= 0) spans += TextSpan(highlightStart, visible.length, SpanKind.HIGHLIGHT)
            if (underlineStart >= 0) spans += TextSpan(underlineStart, visible.length, SpanKind.UNDERLINE)

            val kind = lineKind ?: prefix?.kind ?: LineKind.TEXT
            lines += LineInfo(lineVisibleStart, visible.length, kind)

            if (newline < 0) {
                origToVisible[source.length] = visible.length
                break
            }
            origToVisible[lineEnd] = visible.length
            put('\n', lineEnd)
            lineNumber++
            lineStart = lineEnd + 1
        }

        // Auto-recognition: bare URLs, emails and phone numbers read as links while
        // typing, with no markdown needed. Markdown links and inline code already
        // claimed their stretches and win; code/table/divider lines are left alone.
        val visibleText = visible.toString()
        for (found in Recognize.findAll(visibleText)) {
            val inCodeLine = lines.any { line ->
                (line.kind == LineKind.CODE || line.kind == LineKind.TABLE ||
                    line.kind == LineKind.DIVIDER) &&
                    found.start >= line.start && found.start < line.end
            }
            if (inCodeLine) continue
            val claimed = spans.any { span ->
                (span.kind == SpanKind.LINK || span.kind == SpanKind.CODE ||
                    span.kind == SpanKind.MENTION) &&
                    found.start < span.end && span.start < found.end
            }
            if (!claimed) {
                spans += TextSpan(found.start, found.end, SpanKind.LINK, linkTarget = found.target)
            }
        }

        // The offset maps must be monotonic: a caret moving right in one coordinate
        // system may stay put in the other (inside a hidden marker) but must never
        // move backwards, or the IME and the field fight over the caret and it jumps.
        for (i in 1..source.length) {
            if (origToVisible[i] < origToVisible[i - 1]) {
                origToVisible[i] = origToVisible[i - 1]
            }
        }

        // One extra slot, so a caret at the very end of the text still has a home.
        visibleToOrig.add(source.length)
        for (i in 1 until visibleToOrig.size) {
            if (visibleToOrig[i] < visibleToOrig[i - 1]) {
                visibleToOrig[i] = visibleToOrig[i - 1]
            }
        }
        return RenderedText(
            text = visible.toString(),
            spans = spans.filter { it.end > it.start },
            lines = lines,
            origToVisible = origToVisible,
            visibleToOrig = visibleToOrig.toIntArray(),
            toggleMarkers = toggleMarkers,
            dividers = dividers
        )
    }

    // ---- what the toolbar does to the text ----

    /** [words](address): the words stay, the address is what the link points at. */
    private val linkPattern = Regex("\\[([^\\]]*)]\\(([^)]*)\\)")

    private val headingPrefixes = listOf("# ", "## ", "### ")
    private const val QUOTE_PREFIX = "> "
    private const val CHECK_PREFIX = "- [ ] "

    /** Takes any block marker off the front of [line], leaving the words. */
    fun stripBlockPrefix(line: String): String {
        for (prefix in headingPrefixes + listOf(QUOTE_PREFIX, CHECK_PREFIX, "- [x] ", "- [X] ")) {
            if (line.startsWith(prefix)) return line.removePrefix(prefix)
        }
        return line
    }

    /**
     * Puts [prefix] in front of every line the selection touches, or takes it off when those lines
     * already carry it, so the toolbar button toggles instead of stacking markers.
     */
    fun togglePrefix(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        prefix: String
    ): TextEdit {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val to = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val blockStart = text.lastIndexOf('\n', (from - 1).coerceAtLeast(0)).let { if (it < 0 || from == 0) 0 else it + 1 }
        val newline = text.indexOf('\n', to)
        val blockEnd = if (newline < 0) text.length else newline
        val lines = text.substring(blockStart, blockEnd).split("\n")
        val already = lines.all { it.startsWith(prefix) }
        val rebuilt = lines.joinToString("\n") { line ->
            if (already) line.removePrefix(prefix) else stripBlockPrefix(line).let { prefix + it }
        }
        val next = text.substring(0, blockStart) + rebuilt + text.substring(blockEnd)
        val caret = (blockStart + rebuilt.length).coerceIn(0, next.length)
        return TextEdit(next, caret, caret)
    }

    /** # -> ## -> ### -> plain, the way a heading button usually behaves. */
    fun cycleHeading(text: String, selectionStart: Int, selectionEnd: Int): TextEdit {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val blockStart = text.lastIndexOf('\n', (from - 1).coerceAtLeast(0)).let { if (it < 0 || from == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', blockStart).let { if (it < 0) text.length else it }
        val line = text.substring(blockStart, lineEnd)
        val next = when {
            line.startsWith("### ") -> line.removePrefix("### ")
            line.startsWith("## ") -> "### " + line.removePrefix("## ")
            line.startsWith("# ") -> "## " + line.removePrefix("# ")
            else -> "# " + stripBlockPrefix(line)
        }
        val replaced = text.substring(0, blockStart) + next + text.substring(lineEnd)
        val caret = (blockStart + next.length).coerceIn(0, replaced.length)
        return TextEdit(replaced, caret, caret)
    }

    /** The heading level of the line holding [offset]: 0 normal, 1..3 for #/##/###. */
    fun headingLevel(text: String, offset: Int): Int {
        val at = offset.coerceIn(0, text.length)
        val blockStart = text.lastIndexOf('\n', (at - 1).coerceAtLeast(0))
            .let { if (it < 0 || at == 0) 0 else it + 1 }
        val line = text.substring(blockStart)
        return when {
            line.startsWith("### ") -> 3
            line.startsWith("## ") -> 2
            line.startsWith("# ") -> 1
            else -> 0
        }
    }

    /**
     * Sets the caret's line to exactly [level] (0 = normal text, 1..3 = heading), replacing
     * whatever block marker it wore instead of cycling through the others. The selection
     * shifts by the prefix change so it stays on the same words.
     */
    fun setHeading(text: String, selectionStart: Int, selectionEnd: Int, level: Int): TextEdit {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val to = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val blockStart = text.lastIndexOf('\n', (from - 1).coerceAtLeast(0))
            .let { if (it < 0 || from == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', blockStart).let { if (it < 0) text.length else it }
        val line = text.substring(blockStart, lineEnd)
        val prefix = when (level.coerceIn(0, 3)) {
            1 -> "# "
            2 -> "## "
            3 -> "### "
            else -> ""
        }
        val nextLine = prefix + stripBlockPrefix(line)
        val shift = nextLine.length - line.length
        val next = text.substring(0, blockStart) + nextLine + text.substring(lineEnd)
        fun moved(offset: Int): Int =
            (offset + shift).coerceIn(blockStart + prefix.length, next.length)
                .coerceAtLeast(blockStart)
        return TextEdit(next, moved(from), moved(to))
    }

    /** Ticks or unticks the checkbox on the caret's line, adding one when the line has none. */
    fun toggleCheck(text: String, selectionStart: Int): TextEdit {
        val at = selectionStart.coerceIn(0, text.length)
        val blockStart = text.lastIndexOf('\n', (at - 1).coerceAtLeast(0)).let { if (it < 0 || at == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', blockStart).let { if (it < 0) text.length else it }
        val line = text.substring(blockStart, lineEnd)
        val next = when {
            line.startsWith("- [ ] ") -> "- [x] " + line.removePrefix("- [ ] ")
            line.startsWith("- [x] ") -> "- [ ] " + line.removePrefix("- [x] ")
            line.startsWith("- [X] ") -> "- [ ] " + line.removePrefix("- [X] ")
            else -> CHECK_PREFIX + stripBlockPrefix(line)
        }
        val replaced = text.substring(0, blockStart) + next + text.substring(lineEnd)
        val caret = (blockStart + next.length).coerceIn(0, replaced.length)
        return TextEdit(replaced, caret, caret)
    }

    /** Wraps the selection in a marker, or takes it off when it is already there. */
    fun wrapSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        marker: String
    ): TextEdit? {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val to = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        if (from == to) return null
        val chosen = text.substring(from, to)
        val before = text.substring(0, from)
        val after = text.substring(to)
        val markerLength = marker.length
        val surrounded = from >= markerLength && to + markerLength <= text.length &&
            text.substring(from - markerLength, from) == marker &&
            text.substring(to, to + markerLength) == marker
        if (surrounded) {
            val next = text.substring(0, from - markerLength) + chosen + text.substring(to + markerLength)
            return TextEdit(next, from - markerLength, to - markerLength)
        }
        return if (chosen.startsWith(marker) && chosen.endsWith(marker) && chosen.length > marker.length * 2) {
            val inner = chosen.removePrefix(marker).removeSuffix(marker)
            TextEdit(before + inner + after, from, from + inner.length)
        } else {
            val wrapped = marker + chosen + marker
            TextEdit(before + wrapped + after, from + marker.length, from + marker.length + chosen.length)
        }
    }

    /**
     * The address of the link at [offset] in the stored [source] text, or null when the offset is
     * not inside a link. The whole `[words](address)` counts, markers included, so a tap or caret
     * anywhere on the link finds it; an image line is not a link.
     */
    fun linkAt(source: String, offset: Int): String? {
        if (offset < 0 || offset > source.length) return null
        for (match in linkPattern.findAll(source)) {
            if (match.range.first > 0 && source[match.range.first - 1] == '!') continue
            if (offset in match.range.first..match.range.last) return match.groupValues[2]
        }
        // No markdown needed: a bare URL, email or phone number under the caret is
        // a link too (https://…, mailto:…, tel:…).
        return Recognize.at(source, offset)?.target
    }

    /** Wraps the selection in `<u>...</u>`, or takes the tags off when they are already there. */
    fun wrapUnderline(text: String, selectionStart: Int, selectionEnd: Int): TextEdit? {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val to = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        if (from == to) return null
        val chosen = text.substring(from, to)
        val surrounded = from >= 3 && to + 4 <= text.length &&
            text.substring(from - 3, from) == "<u>" &&
            text.substring(to, to + 4) == "</u>"
        if (surrounded) {
            val next = text.substring(0, from - 3) + chosen + text.substring(to + 4)
            return TextEdit(next, from - 3, to - 3)
        }
        if (chosen.startsWith("<u>") && chosen.endsWith("</u>") && chosen.length > 7) {
            val inner = chosen.removePrefix("<u>").removeSuffix("</u>")
            return TextEdit(text.substring(0, from) + inner + text.substring(to), from, from + inner.length)
        }
        val wrapped = "<u>" + chosen + "</u>"
        return TextEdit(text.substring(0, from) + wrapped + text.substring(to), from + 3, from + 3 + chosen.length)
    }

    /** Inserts a link around the selected words, or a whole link when nothing is selected. */
    fun insertLink(text: String, selectionStart: Int, selectionEnd: Int): TextEdit {
        val from = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val to = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val label = text.substring(from, to).ifBlank { "link" }
        val url = "https://"
        val inserted = "[$label]($url)"
        val next = text.substring(0, from) + inserted + text.substring(to)
        val urlStart = from + label.length + 3
        return TextEdit(next, urlStart, urlStart + url.length)
    }
}
