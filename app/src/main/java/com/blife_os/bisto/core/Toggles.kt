package com.blife_os.bisto.core

/**
 * Collapsible blocks.
 *
 * A toggle is written as a quote whose first line carries a marker, so it survives as plain text,
 * exports as a documented Markdown form, and comes back unchanged:
 *
 *     > [!toggle]+ Title
 *     > body line
 *
 * `+` means open and `-` means closed, which is what makes the state persist: it is part of the
 * document, not a screen setting that a reload would forget.
 *
 * Toggles nest by quote depth, the way Markdown quotes do: a toggle inside another toggle's
 * body carries one more `>` on every line it owns, header and body alike.
 *
 *     > [!toggle]+ Physics
 *     > speed
 *     > > [!toggle]- Mechanics
 *     > > velocity
 *     > waves
 *
 * A toggle owns the lines that follow it until a blank/non-quote line, a header at its own
 * depth or shallower (a sibling, not a child), or a body line shallower than it (its parent's
 * body resuming). Closing a toggle therefore hides every descendant, and reopening it restores
 * the hierarchy exactly, because each nested toggle keeps its own `+`/`-` in the text.
 */
object Toggles {

    const val MARKER = "[!toggle]"
    const val OPEN = "+"
    const val CLOSED = "-"

    /** Deepest indent the editor draws; deeper nesting still works, it just stops marching right. */
    const val MAX_INDENT_LEVEL = 6

    /**
     * Visible spaces per indent level. A header draws its chevron glyph plus two spaces
     * before the title, so one level is three characters: the body starts exactly under
     * the title, a nested header's chevron starts exactly where its parent's body text
     * starts, and the top header's chevron starts where a sibling line's text starts.
     */
    const val INDENT_SPACES = 3

    data class Block(
        /** Line index of the toggle's header. */
        val startLine: Int,
        /** Last line that belongs to the toggle, header included. */
        val endLine: Int,
        val title: String,
        val collapsed: Boolean,
        /** Quote depth of the header: 1 at the top, 2 nested in another toggle, and so on. */
        val depth: Int = 1
    )

    /** A toggle header line, read with its nesting depth. */
    data class Header(
        val depth: Int,
        val collapsed: Boolean,
        val title: String,
        /** Index in the line where the title's first character sits. */
        val titleStart: Int
    )

    /**
     * One line as the toggle tree sees it: whether it starts a toggle, how far it indents,
     * and whether a collapsed ancestor hides it. [indentLevel] is uncapped; rendering caps
     * it at [MAX_INDENT_LEVEL].
     */
    data class LineState(
        val header: Header?,
        val quoteDepth: Int,
        val indentLevel: Int,
        /** Hidden by a collapsed ancestor toggle (a toggle never hides its own header). */
        val hidden: Boolean,
        /** A body line owned by some toggle, as opposed to a plain quote or plain text. */
        val inToggle: Boolean
    )

    private fun lines(text: String): List<String> = text.split("\n")

    /** True when this line starts a toggle, and the title it carries. */
    fun header(line: String): Pair<Boolean, String>? = headerOf(line)

    private fun headerOf(line: String): Pair<Boolean, String>? {
        val trimmed = line.trimStart().removePrefix(">").trimStart()
        if (!trimmed.startsWith(MARKER)) return null
        val rest = trimmed.removePrefix(MARKER)
        val collapsed = rest.startsWith(CLOSED)
        val title = rest.removePrefix(OPEN).removePrefix(CLOSED).trim()
        return collapsed to title
    }

    /** How many quote markers lead this line: 0 for plain text, 2 for `> > nested`. */
    fun quoteDepth(line: String): Int {
        var index = 0
        var depth = 0
        while (true) {
            while (index < line.length && line[index] == ' ') index++
            if (index < line.length && line[index] == '>') {
                depth++
                index++
            } else {
                return depth
            }
        }
    }

    /**
     * Index just past the quote markers (and one space after the last), where the line's
     * words start; 0 when the line is not quoted at all.
     */
    fun quoteContentStart(line: String): Int {
        var index = 0
        var depth = 0
        while (true) {
            var probe = index
            while (probe < line.length && line[probe] == ' ') probe++
            if (probe < line.length && line[probe] == '>') {
                depth++
                index = probe + 1
            } else {
                break
            }
        }
        if (depth == 0) return 0
        if (index < line.length && line[index] == ' ') index++
        return index
    }

    /** The toggle header this line is, at any nesting depth, or null. */
    fun headerAt(line: String): Header? {
        val depth = quoteDepth(line)
        if (depth == 0) return null
        var index = quoteContentStart(line)
        if (!line.startsWith(MARKER, index)) return null
        index += MARKER.length
        val collapsed = index < line.length && line[index] == '-'
        if (index < line.length && (line[index] == '+' || line[index] == '-')) index++
        while (index < line.length && line[index] == ' ') index++
        return Header(
            depth = depth,
            collapsed = collapsed,
            title = line.substring(index).trimEnd(),
            titleStart = index
        )
    }

    /** True when [line] ends the toggle at [depth] instead of belonging to it. */
    private fun endsToggle(line: String, depth: Int): Boolean {
        val quote = quoteDepth(line)
        if (quote == 0) return true
        val header = headerAt(line)
        // A header at the same depth is a sibling, a shallower one an uncle: both end this
        // toggle. A body line shallower than the toggle is its parent's body resuming.
        return if (header != null) header.depth <= depth else quote < depth
    }

    /**
     * Every toggle in the text, parents before their children. A toggle's [Block.endLine]
     * covers its whole subtree, so a parent's range contains its nested toggles' ranges.
     */
    fun blocks(text: String): List<Block> {
        val all = lines(text)
        val found = mutableListOf<Block>()
        for (index in all.indices) {
            val header = headerAt(all[index]) ?: continue
            var end = index
            while (end + 1 < all.size && !endsToggle(all[end + 1], header.depth)) end++
            found += Block(
                startLine = index,
                endLine = end,
                title = header.title,
                collapsed = header.collapsed,
                depth = header.depth
            )
        }
        return found
    }

    /** The deepest toggle whose header or body the caret is in, if any. */
    fun blockAt(text: String, offset: Int): Block? {
        val line = lineOfOffset(text, offset)
        return blocks(text)
            .filter { line in it.startLine..it.endLine }
            .maxByOrNull { it.depth }
    }

    /**
     * The toggle tree read line by line, in line order. This is what rendering uses: a line
     * is hidden exactly when a collapsed ancestor owns it, so closing a toggle hides all of
     * its descendants while each descendant keeps its own open/closed state for reopening.
     */
    fun lineStates(text: String): List<LineState> {
        val states = mutableListOf<LineState>()
        // Toggles still open above the current line, outermost first.
        val ancestors = mutableListOf<Header>()
        for (line in lines(text)) {
            val quote = quoteDepth(line)
            val header = headerAt(line)
            while (ancestors.isNotEmpty()) {
                val top = ancestors.last()
                val ended = when {
                    quote == 0 -> true
                    header != null -> header.depth <= top.depth
                    else -> quote < top.depth
                }
                if (!ended) break
                ancestors.removeAt(ancestors.size - 1)
            }
            val indentLevel = when {
                header != null -> header.depth - 1
                ancestors.isNotEmpty() -> quote
                else -> 0
            }
            states += LineState(
                header = header,
                quoteDepth = quote,
                indentLevel = indentLevel,
                hidden = ancestors.any { it.collapsed },
                inToggle = header == null && ancestors.isNotEmpty()
            )
            if (header != null) ancestors += header
        }
        return states
    }

    /** Opens or closes the toggle at [startLine] by rewriting its marker character. */
    fun setCollapsed(text: String, startLine: Int, collapsed: Boolean): TextEdit? {
        val all = lines(text).toMutableList()
        val line = all.getOrNull(startLine) ?: return null
        if (headerAt(line) == null) return null
        val markerIndex = line.indexOf(MARKER)
        val afterMarker = markerIndex + MARKER.length
        val stateChar = line.getOrNull(afterMarker)?.toString()
        val nextLine = when {
            stateChar == OPEN || stateChar == CLOSED ->
                line.substring(0, afterMarker) + (if (collapsed) CLOSED else OPEN) + line.substring(afterMarker + 1)
            else -> line.substring(0, afterMarker) + (if (collapsed) CLOSED else OPEN) + line.substring(afterMarker)
        }
        all[startLine] = nextLine
        val next = all.joinToString("\n")
        val caret = offsetOfLineStart(next, startLine)
        return TextEdit(next, caret, caret)
    }

    /** Deepest toggle the indent tools will create; deeper typed nesting still works. */
    const val MAX_DEPTH = 6

    /**
     * A toggle with an empty body, written at the caret and opened. [depth] is
     * the quote depth of its header: 1 at the top, 2 nested inside another
     * toggle's body, and so on — the toolbar passes the enclosing toggle's
     * depth + 1 when the caret sits in a body, which is how a nested toggle
     * is created without typing quote markers by hand.
     */
    fun insert(text: String, offset: Int, title: String, depth: Int = 1): TextEdit {
        val at = offset.coerceIn(0, text.length)
        val lineStart = offsetOfLineStart(text, lineOfOffset(text, at))
        val needsBreak = lineStart > 0 && !text.substring(lineStart, at).isBlank()
        val prefix = if (needsBreak) "\n" else ""
        val quote = "> ".repeat(depth.coerceIn(1, MAX_DEPTH))
        val block = prefix + quote + MARKER + OPEN + " " + title.trim().ifBlank { "…" } +
            "\n" + quote
        val next = text.substring(0, at) + block + text.substring(at)
        val caret = at + block.length
        return TextEdit(next, caret, caret)
    }

    /**
     * The one toggle tool, by where the caret is: on a header it folds or
     * unfolds that toggle; in a toggle's body it creates a nested toggle
     * one level deeper at the caret; anywhere else it inserts a top-level
     * toggle. This is the create-nested path — no quote markers by hand.
     */
    fun toggleAction(text: String, offset: Int, title: String): TextEdit {
        val block = blockAt(text, offset)
            ?: return insert(text, offset, title, depth = 1)
        val caretLine = lineOfOffset(text, offset)
        return if (caretLine == block.startLine) {
            setCollapsed(text, block.startLine, !block.collapsed)
                ?: insert(text, offset, title, depth = 1)
        } else {
            insert(text, offset, title, depth = block.depth + 1)
        }
    }

    /**
     * Moves the toggle at the caret (the deepest one owning the caret's line,
     * header or body) one level deeper ([delta] +1) or shallower (-1): every
     * line of its subtree gains or loses one quote marker, so children keep
     * their relative depth and open/closed state. Null when the caret is not
     * in a toggle, when outdenting a top-level toggle (leaving a toggle is
     * Backspace/Return's job, not a silent unwrap), or past [MAX_DEPTH].
     */
    fun shiftDepth(text: String, offset: Int, delta: Int): TextEdit? {
        if (delta != 1 && delta != -1) return null
        val block = blockAt(text, offset) ?: return null
        if (block.depth + delta !in 1..MAX_DEPTH) return null
        val all = lines(text).toMutableList()
        for (index in block.startLine..block.endLine) {
            all[index] = if (delta > 0) {
                "> " + all[index]
            } else {
                all[index].replaceFirst(Regex("^\\s*> ?"), "")
            }
        }
        val next = all.joinToString("\n")
        val caretLine = lineOfOffset(text, offset)
        val caret = (offset + delta * 2 * (caretLine - block.startLine + 1))
            .coerceIn(0, next.length)
        return TextEdit(next, caret, caret)
    }

    fun indent(text: String, offset: Int): TextEdit? = shiftDepth(text, offset, 1)

    fun outdent(text: String, offset: Int): TextEdit? = shiftDepth(text, offset, -1)

    /**
     * Leaving a toggle from an empty body line that is not its last line.
     * Dedenting that line in place would strand the body lines after it as
     * orphan quotes (no header above them any more), so the empty exit line
     * moves to just after the toggle's subtree instead, one level shallower:
     * the following body stays attached to its toggle exactly as it was, and
     * the caret lands outside (or in the parent's body, when nested). Null
     * when the line is the toggle's last, where dedenting in place is right.
     */
    fun exitEmptyLine(text: String, lineIndex: Int, depth: Int): TextEdit? {
        val block = blocks(text)
            .filter { lineIndex in it.startLine..it.endLine }
            .maxByOrNull { it.depth } ?: return null
        if (lineIndex >= block.endLine || depth != block.depth) return null
        val all = lines(text).toMutableList()
        all.removeAt(lineIndex)
        // After the removal the subtree's last line sits at endLine - 1.
        all.add(block.endLine, "> ".repeat((depth - 1).coerceAtLeast(0)).trimEnd()
            .let { if (it.isEmpty()) it else "$it " })
        val next = all.joinToString("\n")
        val caret = offsetOfLineStart(next, block.endLine) +
            "> ".repeat((depth - 1).coerceAtLeast(0)).length
        return TextEdit(next, caret, caret)
    }

    /**
     * Stepping one body line out of its toggle with Backspace. The lines of
     * the same toggle that follow it step out with it — one level each,
     * relative structure kept — instead of being left as orphan quotes
     * behind a plain line. Undo restores the whole move as one edit.
     */
    fun outdentBodyLine(text: String, lineIndex: Int): TextEdit? {
        val block = blocks(text)
            .filter { lineIndex in it.startLine..it.endLine }
            .maxByOrNull { it.depth } ?: return null
        if (lineIndex == block.startLine) return null
        if (quoteDepth(lines(text)[lineIndex]) != block.depth) return null
        val all = lines(text).toMutableList()
        for (index in lineIndex..block.endLine) {
            all[index] = all[index].replaceFirst(Regex("^\\s*> ?"), "")
        }
        val next = all.joinToString("\n")
        val caret = offsetOfLineStart(next, lineIndex) +
            quoteContentStart(all[lineIndex])
        return TextEdit(next, caret, caret)
    }

    /** The body lines of a toggle, without their quote markers. */
    fun bodyLines(text: String, block: Block): List<String> =
        lines(text).subList(block.startLine + 1, block.endLine + 1)
            .map { it.trimStart().removePrefix(">").trimStart() }

    // ---------- small text helpers ----------

    fun lineOfOffset(text: String, offset: Int): Int {
        val at = offset.coerceIn(0, text.length)
        var line = 0
        for (index in 0 until at) if (text[index] == '\n') line++
        return line
    }

    fun offsetOfLineStart(text: String, line: Int): Int {
        if (line <= 0) return 0
        var seen = 0
        for (index in text.indices) {
            if (text[index] == '\n') {
                seen++
                if (seen == line) return index + 1
            }
        }
        return text.length
    }
}
