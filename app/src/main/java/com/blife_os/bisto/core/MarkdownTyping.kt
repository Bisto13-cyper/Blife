package com.blife_os.bisto.core

/**
 * Markdown by typing: the input rules that turn a marker typed at the start of a line into the
 * block it names, carry a list on when Return is pressed, and hand the line back to plain text
 * when Backspace is pressed at its start.
 *
 * Storage does not change. A note is still plain markdown text (see [BlockSplit]: a block owns its
 * markdown, blank-line separators included, and its kind is stored as the [BlockSplit.Kind] name),
 * so no new kind is introduced here and old data, backup, history and markdown export need no
 * migration. The conversions write the stored forms the app already renders and exports:
 *
 *  - `# `, `## `, `### ` stay as they are; [RichText] hides the prefix and sizes the line.
 *  - `- `, `* ` and `+ ` become the app's canonical bullet `•` plus [ListFormat.GAP]; `• `, `° `,
 *    `٭ `, `▪ ` and `◦ ` keep their glyph. (A stored `- ` is not hidden by [RichText], which is
 *    why the dash is canonicalised instead of kept; markdown export turns `•` back into `-`.)
 *  - `1. ` (1-3 digits, `.` or `)`), Roman `I. ` and alphabetic `a. ` / `A. ` / `أ. ` become
 *    the marker plus [ListFormat.GAP], the form the numbered-list toolbar already writes. The
 *    marker itself stays visible, as it should. Tokens that are both Roman numerals and
 *    letters (C. D. I. L. M. V. X.) are read in the context of the list above them, so an
 *    A. B. C. list continues to D. instead of switching script to CI., while a genuine
 *    I. II. III. list stays Roman.
 *  - `- [ ] ` / `- [x] ` stay as they are; [RichText] draws the box glyph in their place.
 *  - `> ` stays as it is; [RichText] hides it and draws the quote bar.
 *  - `---`, `***` and `___` become the drawn divider ([ListFormat.DIVIDER] repeated), exactly as
 *    `---` already did.
 *
 * Everything is a pure function over the block's text and a caret offset in stored coordinates.
 * A null result always means "exactly as typed": the caller inserts/deletes the raw character,
 * or, for Return at the end of a plain or heading block, starts the next block as it does today.
 *
 * Escaping: a marker only converts at the very start of a line (after at most three spaces of
 * indent), so `\# `, `a # ` and `#` typed mid-line never convert. There is no backslash-escape
 * rendering in [RichText], so the honest way back from a conversion is Backspace at the start of
 * the converted line, which removes the marker and leaves the words as plain text; the caller
 * should also record a conversion as a single undo step (snapshot the text before applying
 * [Result.edit]) so one Undo restores the literal marker.
 */
object MarkdownTyping {

    /** What a [Result] did to the line. */
    enum class Action {
        /** A typed marker turned the line into the block it names. */
        CONVERT,

        /** Return carried the line's kind (list, checklist, quote) onto a new line. */
        CONTINUE,

        /** Return on an empty item/heading/quote left it for a plain line. */
        EXIT,

        /** Backspace at the start of a converted line took its marker away. */
        REVERT,

        /** `---`/`***`/`___` became a drawn divider. */
        DIVIDER
    }

    /**
     * One transformation, ready for the editor to apply as a single edit.
     *
     * [edit] is the whole new block text with the new caret (selection collapsed). The remaining
     * fields describe the line the caret ends up on *after* the edit, so the editor can update
     * the block's stored kind without re-reading the text: [kind] is the [BlockSplit.Kind] to
     * store, [lineKind] the finer [LineKind] [RichText] renders, [headingLevel] 1-3 for a
     * heading, [checked] for a checklist, [number] for a numbered item, [indent] the line's
     * leading spaces, [marker] the canonical stored prefix now on the line (indent included,
     * empty for plain text), [typedMarker] what the writer actually typed to cause this (for
     * [Action.REVERT], the marker that was removed), and [contentStart] the offset in
     * [TextEdit.text] where that line's words begin (the caret's home at the line's start).
     */
    data class Result(
        val edit: TextEdit,
        val action: Action,
        val kind: BlockSplit.Kind,
        val lineKind: LineKind,
        val headingLevel: Int? = null,
        val checked: Boolean? = null,
        val number: Int? = null,
        val indent: String = "",
        val marker: String = "",
        val typedMarker: String = "",
        val contentStart: Int = edit.selectionStart,
        /** The ordered style of the line the caret ends on (NUMBER/ROMAN/alpha), if any. */
        val style: ListStyle? = null
    )

    /**
     * One line read as a block line: its kind and where its words start.
     * [prefixLength] counts the indent and the marker, in characters from the line's start;
     * [marker] is that exact stored prefix. A plain line has prefixLength 0 and no marker.
     */
    data class Line(
        val lineKind: LineKind,
        val indent: String = "",
        val prefixLength: Int = 0,
        val marker: String = "",
        val headingLevel: Int? = null,
        val checked: Boolean? = null,
        val number: Int? = null,
        val roman: Boolean = false,
        /** Ordered style (NUMBER/ROMAN/LOWER_ALPHA/UPPER_ALPHA/ARABIC_ALPHA), if numbered. */
        val style: ListStyle? = null
    ) {
        /** The [BlockSplit.Kind] this line's block is stored as. */
        val kind: BlockSplit.Kind
            get() = when (lineKind) {
                LineKind.HEADING1, LineKind.HEADING2, LineKind.HEADING3 -> BlockSplit.Kind.HEADING
                LineKind.BULLET, LineKind.NUMBERED -> BlockSplit.Kind.LIST
                LineKind.CHECK_OPEN, LineKind.CHECK_DONE -> BlockSplit.Kind.CHECK
                LineKind.QUOTE -> BlockSplit.Kind.QUOTE
                LineKind.DIVIDER -> BlockSplit.Kind.DIVIDER
                LineKind.CODE -> BlockSplit.Kind.CODE
                LineKind.TABLE -> BlockSplit.Kind.TABLE
                LineKind.TEXT -> BlockSplit.Kind.TEXT
            }
    }

    /** How many leading spaces a typed marker may sit behind and still convert. */
    const val MAX_INDENT = 3

    private const val DIVIDER_WIDTH = 26
    private val bulletGlyphs = "•°٭▪◦"

    private val checkPrefix = Regex("^[-*+] \\[([ xX])](?: |$)")
    private val headingPrefix = Regex("^(#{1,3}) ")
    private val quotePrefix = Regex("^>(?: |$)")
    private val glyphBulletPrefix = Regex("^([•°٭▪◦])(?: +|$)")
    private val dashBulletPrefix = Regex("^[-+*] +")
    private val numberedPrefix = Regex(
        "^(\\d{1,3}|[IVXLCDM]{1,10}|[a-z]{1,3}|[A-Z]{1,3}|[${ListFormat.ARABIC_ALPHABET}]{1,3})[.)](?: +|$)"
    )

    /**
     * Reads [line] (one line, no newline) as a block line. This recognises every stored form,
     * including imported ones the typing rules canonicalise away (`- item`, `* item`, `1) item`,
     * indented markers), so Return and Backspace behave on old text exactly as on new text.
     *
     * [previousLine], the contiguous list line above at the same indent, settles the tokens
     * that are both Roman numerals and letters: C. under B. is the letter C
     * ([ListStyle.UPPER_ALPHA] 3, so Return gives D.), while C. on its own, and II. under I.,
     * stay Roman. Callers holding the whole text resolve the full run above the line (see
     * classifyAt), so a D. under A. B. C. is a letter too, not the Roman five hundred.
     */
    fun classify(line: String, previousLine: String? = null): Line {
        val previousToken = previousLine
            ?.takeIf { indentLength(it) == indentLength(line) }
            ?.let { orderedToken(it) }
        val previous = previousToken?.let { ListFormat.orderedStyleOf(it) }
        return classifyInContext(line, previousToken, previous)
    }

    /** [classify] with the line above already resolved in its own context. */
    private fun classifyInContext(
        line: String,
        previousToken: String?,
        previous: Pair<ListStyle, Int>?
    ): Line {
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val rest = line.substring(indent.length)
        if (rest.isEmpty()) return Line(LineKind.TEXT)

        val trimmed = rest.trimEnd()
        if (trimmed.length >= 3 && trimmed.all { it == trimmed[0] } && trimmed[0] in "─-*_") {
            return Line(LineKind.DIVIDER, indent, line.length, line)
        }
        checkPrefix.find(rest)?.let { match ->
            val checked = match.groupValues[1] != " "
            return Line(
                if (checked) LineKind.CHECK_DONE else LineKind.CHECK_OPEN,
                indent, indent.length + match.value.length,
                line.substring(0, indent.length + match.value.length),
                checked = checked
            )
        }
        headingPrefix.find(rest)?.let { match ->
            val level = match.groupValues[1].length
            return Line(
                when (level) {
                    1 -> LineKind.HEADING1
                    2 -> LineKind.HEADING2
                    else -> LineKind.HEADING3
                },
                indent, indent.length + match.value.length,
                line.substring(0, indent.length + match.value.length),
                headingLevel = level
            )
        }
        quotePrefix.find(rest)?.let { match ->
            return Line(
                LineKind.QUOTE, indent, indent.length + match.value.length,
                line.substring(0, indent.length + match.value.length)
            )
        }
        glyphBulletPrefix.find(rest)?.let { match ->
            return Line(
                LineKind.BULLET, indent, indent.length + match.value.length,
                line.substring(0, indent.length + match.value.length)
            )
        }
        dashBulletPrefix.find(rest)?.let { match ->
            return Line(
                LineKind.BULLET, indent, indent.length + match.value.length,
                line.substring(0, indent.length + match.value.length)
            )
        }
        numberedPrefix.find(rest)?.let { match ->
            val token = match.groupValues[1]
            val ordered = ListFormat.orderedStyleOf(token, previousToken, previous)
            if (ordered != null) {
                return Line(
                    LineKind.NUMBERED, indent, indent.length + match.value.length,
                    line.substring(0, indent.length + match.value.length),
                    number = ordered.second, roman = ordered.first == ListStyle.ROMAN,
                    style = ordered.first
                )
            }
        }
        if (RichText.isTableRow(line)) return Line(LineKind.TABLE)
        return Line(LineKind.TEXT)
    }

    /**
     * Where the words of the caret's line begin, when that line carries a marker; null for a
     * plain line. The editor uses this to place the caret at a line's visible start and to know
     * when Backspace means [backspace] rather than deleting a character.
     */
    fun contentStart(text: String, caret: Int): Int? {
        val at = caret.coerceIn(0, text.length)
        val start = lineStart(text, at)
        val line = classifyAt(text.split("\n"), text.substring(0, start).count { it == '\n' })
        return if (line.prefixLength == 0) null else start + line.prefixLength
    }

    private fun indentLength(line: String): Int =
        line.takeWhile { it == ' ' || it == '\t' }.length

    /** The ordered marker token at the start of [line] (no dot), or null when there is none. */
    private fun orderedToken(line: String): String? {
        val rest = line.substring(indentLength(line))
        return numberedPrefix.find(rest)?.groupValues?.get(1)
    }

    /**
     * The index in [above] of the contiguous list line that gives a line at [indent] its
     * context: the nearest ordered item at the same indent, skipping deeper-indented
     * (nested) lines. A blank line, a shallower line, or a same-indent line that is not an
     * ordered item breaks the run.
     */
    private fun contextIndexAbove(above: List<String>, indent: Int): Int? {
        for (index in above.indices.reversed()) {
            val line = above[index]
            if (line.isBlank()) return null
            val lineIndent = indentLength(line)
            if (lineIndent > indent) continue
            if (lineIndent < indent) return null
            return if (orderedToken(line) != null) index else null
        }
        return null
    }

    /**
     * [classify] for lines[index] with the whole contiguous run above it resolved top-down,
     * so every item is read in its own context: A. B. C. D. is letters all the way down
     * (D under C under B under A), I. II. III. IV. is Roman all the way down, and a nested
     * run keeps its own reading without disturbing the outer list it sits inside.
     */
    private fun classifyAt(lines: List<String>, index: Int): Line {
        val chain = mutableListOf(index)
        var current = index
        while (true) {
            val context = contextIndexAbove(
                lines.subList(0, current), indentLength(lines[current])
            ) ?: break
            chain += context
            current = context
        }
        var previousToken: String? = null
        var previous: Pair<ListStyle, Int>? = null
        var result: Line? = null
        for (lineIndex in chain.asReversed()) {
            val line = classifyInContext(lines[lineIndex], previousToken, previous)
            result = line
            previousToken = orderedToken(lines[lineIndex])
            previous = line.style?.let { style -> style to (line.number ?: 0) }
        }
        return result ?: classifyInContext(lines[index], null, null)
    }

    /**
     * One character typed at [caret] (collapsed selection), before it is inserted.
     *
     * Returns the conversion when [ch] completes a marker at the start of the caret's line:
     * the space after `#`/`##`/`###`, `-`, `*`, `+`, `•`, `°`, `٭`, `>`, `1.` or `- [ ]`/`- [x]`,
     * or the third character of `---`/`***`/`___`. Typing `- ` converts to a bullet at once, so
     * a checklist is reached by typing `[ ] ` (or `[x] `) straight after it, which upgrades the
     * bullet; the direct `- [ ] ` form also converts when it is completed in one go (for example
     * the final space typed after an imported or pasted `- [ ]`).
     *
     * Words already after the caret are kept: typing `# ` in front of an existing line makes it
     * a heading with the caret before its first word. A divider only converts when nothing
     * follows it on the line.
     *
     * Null means insert [ch] exactly as typed. That covers ordinary prose, markers typed
     * mid-line or behind more than [MAX_INDENT] spaces or a tab, `#### ` (there is no H4),
     * markers inside a fenced code block, and markers typed into the words of an already
     * converted line. The pre-existing bare-marker shortcuts still apply through
     * [ListFormat.autoFormat]: a lone `•`, `1.` or `I.` at the end of a line becomes an item
     * with its gap already there, and a third space after a marker is refused.
     *
     * [blockKind], when the caller knows it, hard-blocks conversion inside CODE, TABLE, IMAGE
     * and TOGGLE blocks; the text itself is otherwise trusted over the stored kind.
     */
    fun typed(text: String, caret: Int, ch: Char, blockKind: BlockSplit.Kind? = null): Result? {
        if (ch == '\n') return enter(text, caret, blockKind)
        val at = caret.coerceIn(0, text.length)
        if (blocked(text, at, blockKind)) return null

        val current = text.substring(0, at) + ch + text.substring(at)
        val caretAfter = at + 1
        val start = lineStart(current, caretAfter)
        val end = lineEnd(current, caretAfter)
        val head = current.substring(start, caretAfter)
        val tail = current.substring(caretAfter, end)

        fun converted(
            action: Action, canonical: String, line: Line
        ): Result {
            val next = current.substring(0, start) + canonical + tail + current.substring(end)
            val newCaret = start + canonical.length
            return Result(
                TextEdit(next, newCaret, newCaret), action, line.kind, line.lineKind,
                headingLevel = line.headingLevel, checked = line.checked, number = line.number,
                indent = line.indent, marker = canonical, typedMarker = head,
                contentStart = newCaret, style = line.style
            )
        }

        val indent = head.takeWhile { it == ' ' }
        if (indent.length <= MAX_INDENT && !head.startsWith("\t")) {
            val body = head.substring(indent.length)
            when {
                // The space after the hashes. "#### " cannot match: the hashes are counted whole.
                ch == ' ' && body.matches(Regex("#{1,3} ")) -> {
                    val level = body.length - 1
                    return converted(
                        Action.CONVERT, head,
                        Line(
                            when (level) {
                                1 -> LineKind.HEADING1
                                2 -> LineKind.HEADING2
                                else -> LineKind.HEADING3
                            },
                            indent, head.length, head, headingLevel = level
                        )
                    )
                }
                ch == ' ' && body == "> " -> return converted(
                    Action.CONVERT, head, Line(LineKind.QUOTE, indent, head.length, head)
                )
                // A checklist completed in one go, or upgraded from the bullet "- " just made.
                ch == ' ' && body.matches(Regex("[-*+] \\[[ xX]] ")) -> {
                    val checked = body[3] != ' '
                    val canonical = indent + if (checked) "- [x] " else "- [ ] "
                    return converted(
                        Action.CONVERT, canonical,
                        Line(
                            if (checked) LineKind.CHECK_DONE else LineKind.CHECK_OPEN,
                            indent, canonical.length, canonical, checked = checked
                        )
                    )
                }
                ch == ' ' && body.matches(Regex("[-*+•°٭▪◦] {1,2}\\[[ xX]] ")) -> {
                    val checked = body[body.length - 3] != ' '
                    val canonical = indent + if (checked) "- [x] " else "- [ ] "
                    return converted(
                        Action.CONVERT, canonical,
                        Line(
                            if (checked) LineKind.CHECK_DONE else LineKind.CHECK_OPEN,
                            indent, canonical.length, canonical, checked = checked
                        )
                    )
                }
                ch == ' ' && body.length == 2 && body[0] in "-*+$bulletGlyphs" -> {
                    val glyph = if (body[0] in "-*+") '•' else body[0]
                    val canonical = indent + glyph + ListFormat.GAP
                    return converted(
                        Action.CONVERT, canonical,
                        Line(LineKind.BULLET, indent, canonical.length, canonical)
                    )
                }
                ch == ' ' && body.matches(Regex("\\d{1,3}[.)] ")) -> {
                    val number = body.dropLast(2).toInt()
                    val canonical = indent + number + "." + ListFormat.GAP
                    return converted(
                        Action.CONVERT, canonical,
                        Line(LineKind.NUMBERED, indent, canonical.length, canonical, number = number, style = ListStyle.NUMBER)
                    )
                }
                // I. / a. / A. / أ. and friends: any ordered token followed by a space, read
                // in the context of the run above. One branch for Roman and letters alike,
                // so C. typed under B. converts as the letter C, not the Roman hundred,
                // while II. typed under I. (or IV. on its own) stays Roman.
                ch == ' ' && body.matches(
                    Regex(
                        "([IVXLCDM]{1,10}|[a-z]{1,3}|[A-Z]{1,3}|" +
                            "[${ListFormat.ARABIC_ALPHABET}]{1,3})[.)] "
                    )
                ) -> {
                    val token = body.dropLast(2)
                    val above = if (start == 0) emptyList()
                    else current.substring(0, start - 1).split("\n")
                    val context = contextIndexAbove(above, indent.length)
                    val previousToken = context?.let { orderedToken(above[it]) }
                    val previousLine = context?.let { classifyAt(above, it) }
                    val previous = previousLine?.style?.let { style ->
                        style to (previousLine.number ?: 0)
                    }
                    val ordered = ListFormat.orderedStyleOf(token, previousToken, previous)
                    if (ordered != null) {
                        val canonical = indent + ListFormat.label(ordered.first, ordered.second) +
                            "." + ListFormat.GAP
                        return converted(
                            Action.CONVERT, canonical,
                            Line(
                                LineKind.NUMBERED, indent, canonical.length, canonical,
                                number = ordered.second,
                                roman = ordered.first == ListStyle.ROMAN, style = ordered.first
                            )
                        )
                    }
                }
                // The third dash/star/underscore, with nothing after it on the line.
                tail.isEmpty() && body.length == 3 && body.all { it == ch } && ch in "-*_" -> {
                    val canonical = ListFormat.DIVIDER.repeat(DIVIDER_WIDTH)
                    return converted(
                        Action.DIVIDER, canonical,
                        Line(LineKind.DIVIDER, "", canonical.length, canonical)
                    )
                }
            }
        }

        // The shortcuts that predate this engine (bare "•", "1.", "I.", refused third space).
        return ListFormat.autoFormat(text, current, caretAfter)?.let { legacy(it, head) }
    }

    /**
     * Return pressed at [caret] (collapsed selection), before the newline is inserted.
     *
     *  - Inside a bullet, numbered item, checklist or quote with words on it, the kind carries
     *    to the new line: the same bullet glyph and indent, the next number (and the numbered
     *    items after it renumber to match), an open box even after a ticked one, `> ` again.
     *    Words after the caret become the new line's words.
     *  - On an empty item, checklist, quote or heading, Return leaves it: the marker is removed
     *    and the caret lands on the plain line the newline made, so Return twice is never needed
     *    and never stacks empty items.
     *  - At the very start of a converted line's words, Return puts an empty item of the same
     *    kind above and keeps the caret with the words.
     *  - In a divider, Return puts a plain line after it rather than splitting the drawn line.
     *  - In a heading with words, or a plain line, null: the raw newline (or the editor's new
     *    plain block at the end of the block) is already right, and the next line is plain.
     */
    fun enter(text: String, caret: Int, blockKind: BlockSplit.Kind? = null): Result? {
        val at = caret.coerceIn(0, text.length)
        if (blocked(text, at, blockKind)) return null
        val start = lineStart(text, at)
        val end = lineEnd(text, at)
        val lineText = text.substring(start, end)
        // In context, so Return on C. under A. B. gives D., not CI.
        val line = classifyAt(text.split("\n"), text.substring(0, start).count { it == '\n' })
        if (line.lineKind == LineKind.TEXT || line.lineKind == LineKind.TABLE) return null

        if (line.lineKind == LineKind.DIVIDER) {
            if (at <= start) return null
            val next = text.substring(0, end) + "\n" + text.substring(end)
            return Result(
                TextEdit(next, end + 1, end + 1), Action.CONTINUE,
                BlockSplit.Kind.TEXT, LineKind.TEXT, contentStart = end + 1
            )
        }

        val body = lineText.substring(line.prefixLength)
        if (body.isBlank()) {
            // The marker goes, the newline Return made stays: "- [ ] task\n- [ ] " + Return
            // is "- [ ] task\n\n" with the caret on the plain line.
            val next = text.substring(0, start) + "\n" + text.substring(end)
            return Result(
                TextEdit(next, start + 1, start + 1), Action.EXIT,
                BlockSplit.Kind.TEXT, LineKind.TEXT,
                indent = line.indent, typedMarker = line.marker, contentStart = start + 1
            )
        }
        val contentStart = start + line.prefixLength
        if (line.kind == BlockSplit.Kind.HEADING && at > contentStart) return null
        if (at <= contentStart) {
            // Return before the first word: an empty item above (a plain line above a heading),
            // caret stays with the words.
            val insertion = if (line.kind == BlockSplit.Kind.HEADING) "\n" else line.marker + "\n"
            val next = text.substring(0, start) + insertion + text.substring(start)
            val newCaret = contentStart + insertion.length
            return Result(
                TextEdit(next, newCaret, newCaret), Action.CONTINUE, line.kind, line.lineKind,
                headingLevel = line.headingLevel, checked = line.checked, number = line.number,
                indent = line.indent, marker = line.marker, contentStart = newCaret,
                style = line.style
            )
        }

        val nextMarker: String
        val nextLine: Line
        when (line.lineKind) {
            LineKind.CHECK_OPEN, LineKind.CHECK_DONE -> {
                nextMarker = line.indent + "- [ ] "
                nextLine = Line(
                    LineKind.CHECK_OPEN, line.indent, nextMarker.length, nextMarker, checked = false
                )
            }
            LineKind.QUOTE -> {
                nextMarker = line.indent + "> "
                nextLine = Line(LineKind.QUOTE, line.indent, nextMarker.length, nextMarker)
            }
            LineKind.NUMBERED -> {
                val number = (line.number ?: 1) + 1
                val style = line.style ?: if (line.roman) ListStyle.ROMAN else ListStyle.NUMBER
                nextMarker = line.indent + ListFormat.label(style, number) + "." + ListFormat.GAP
                nextLine = Line(
                    LineKind.NUMBERED, line.indent, nextMarker.length, nextMarker,
                    number = number, roman = style == ListStyle.ROMAN, style = style
                )
            }
            else -> {
                // A bullet carries its exact stored prefix on, glyph, dash or star alike,
                // so an imported "- item" list stays a dash list until it is edited.
                nextMarker = line.marker
                nextLine = line
            }
        }
        val insertion = "\n" + nextMarker
        var next = text.substring(0, at) + insertion + text.substring(at)
        val newCaret = at + insertion.length
        if (nextLine.lineKind == LineKind.NUMBERED) {
            next = renumberFollowing(next, newCaret, nextLine)
        }
        return Result(
            TextEdit(next, newCaret, newCaret), Action.CONTINUE, nextLine.kind, nextLine.lineKind,
            headingLevel = nextLine.headingLevel, checked = nextLine.checked,
            number = nextLine.number, indent = nextLine.indent, marker = nextMarker,
            contentStart = newCaret, style = nextLine.style
        )
    }

    /**
     * Backspace pressed at [caret] (collapsed selection), before anything is deleted.
     *
     * At the start of a converted line's words (the caret the writer sees at the line's start,
     * which sits just after the hidden marker in stored coordinates) the marker is removed and
     * the words become plain text, indent kept: `# Title` becomes `Title`, `•  item` becomes
     * `item`, `- [x] done` becomes `done` (the tick goes with the box). Anywhere inside a
     * divider line, Backspace removes the whole drawn line instead of eating it a character at
     * a time. Everywhere else null: the raw character deletion, or the editor's merge with the
     * block above at the start of a plain line, is already right.
     */
    fun backspace(text: String, caret: Int, blockKind: BlockSplit.Kind? = null): Result? {
        val at = caret.coerceIn(0, text.length)
        if (at == 0 || blocked(text, at, blockKind)) return null
        val start = lineStart(text, at)
        val end = lineEnd(text, at)
        val lineText = text.substring(start, end)
        val line = classifyAt(text.split("\n"), text.substring(0, start).count { it == '\n' })
        if (line.prefixLength == 0) return null

        if (line.lineKind == LineKind.DIVIDER) {
            if (at !in start..end) return null
            val next = text.substring(0, start) + text.substring(end)
            return Result(
                TextEdit(next, start, start), Action.REVERT,
                BlockSplit.Kind.TEXT, LineKind.TEXT,
                typedMarker = line.marker, contentStart = start
            )
        }
        val contentStart = start + line.prefixLength
        if (at !in (start + 1)..contentStart) return null
        val body = lineText.substring(line.prefixLength)
        val next = text.substring(0, start) + line.indent + body + text.substring(end)
        val newCaret = start + line.indent.length
        return Result(
            TextEdit(next, newCaret, newCaret), Action.REVERT,
            BlockSplit.Kind.TEXT, LineKind.TEXT,
            indent = line.indent, typedMarker = line.marker, contentStart = newCaret
        )
    }

    /**
     * The drop-in replacement for [ListFormat.autoFormat] in the editor's typing path: given the
     * block text before and after one keystroke and the caret after it, the correction to apply,
     * or null for "exactly as typed".
     *
     * A single inserted character is read as [typed] (Return included, as [enter]); a single
     * deleted character at the start of a converted line is read as [backspace]. Anything larger
     * (a paste, a selection replaced) is left alone except for the pre-existing
     * [ListFormat.autoFormat] behaviour, so pasted markdown is stored as pasted.
     */
    fun onTextChanged(
        previous: String,
        current: String,
        caret: Int,
        blockKind: BlockSplit.Kind? = null
    ): Result? {
        if (previous == current) return null
        val at = caret.coerceIn(0, current.length)
        if (current.length == previous.length + 1 && at > 0 &&
            current.removeRange(at - 1, at) == previous
        ) {
            val ch = current[at - 1]
            return if (ch == '\n') enter(previous, at - 1, blockKind)
            else typed(previous, at - 1, ch, blockKind)
        }
        if (previous.length == current.length + 1 &&
            previous.removeRange(at, at + 1) == current
        ) {
            return backspace(previous, at + 1, blockKind)
        }
        return ListFormat.autoFormat(previous, current, at)?.let { legacy(it, "") }
    }

    // ---- internals ----

    private fun lineStart(text: String, index: Int): Int {
        val at = index.coerceIn(0, text.length)
        if (at == 0) return 0
        val newline = text.lastIndexOf('\n', at - 1)
        return if (newline < 0) 0 else newline + 1
    }

    private fun lineEnd(text: String, index: Int): Int {
        val at = index.coerceIn(0, text.length)
        val newline = text.indexOf('\n', at)
        return if (newline < 0) text.length else newline
    }

    /**
     * True when no input rule may fire at [caret]: a CODE/TABLE/IMAGE/TOGGLE block, a toggle
     * header line, a table row, or inside a fenced code block (an odd number of ``` lines above
     * the caret's line, or the caret on a fence line itself). Inline code needs no check: a
     * marker inside backticks is never at the start of the line.
     */
    private fun blocked(text: String, caret: Int, blockKind: BlockSplit.Kind?): Boolean {
        if (blockKind == BlockSplit.Kind.CODE || blockKind == BlockSplit.Kind.TABLE ||
            blockKind == BlockSplit.Kind.IMAGE || blockKind == BlockSplit.Kind.TOGGLE
        ) return true
        val start = lineStart(text, caret)
        val line = text.substring(start, lineEnd(text, caret))
        if (Toggles.header(line) != null) return true
        if (RichText.isTableRow(line)) return true
        var fences = 0
        var index = 0
        while (index < start) {
            val end = lineEnd(text, index)
            if (text.substring(index, end).trimStart().startsWith("```")) fences++
            index = end + 1
        }
        if (fences % 2 == 1) return true
        return line.trimStart().startsWith("```")
    }

    /**
     * After Return inserts a numbered item, the numbered items that follow it (same indent, same
     * decimal-or-Roman run, no gap) count on from the new item, so splitting item 1 of 1-2-3
     * gives 1-2-3-4 rather than 1-2-2-3. Their indent and words are kept; the gap is normalised
     * to [ListFormat.GAP], as the existing renumbering already did.
     */
    private fun renumberFollowing(text: String, caret: Int, inserted: Line): String {
        val lines = text.split("\n").toMutableList()
        val caretLine = text.substring(0, caret).count { it == '\n' }
        var expected = (inserted.number ?: 1) + 1
        var index = caretLine + 1
        while (index < lines.size) {
            // In context: the follower a split just duplicated (C. under the inserted C.
            // of an A. B. C. list) still reads as a letter, so it renumbers to D.
            val line = classifyAt(lines, index)
            if (line.lineKind != LineKind.NUMBERED || line.style != inserted.style ||
                line.indent != inserted.indent
            ) break
            val style = inserted.style ?: ListStyle.NUMBER
            val marker = line.indent + ListFormat.label(style, expected) + "." + ListFormat.GAP
            lines[index] = marker + lines[index].substring(line.prefixLength)
            expected++
            index++
        }
        return lines.joinToString("\n")
    }

    /** Wraps a [ListFormat.autoFormat] edit so legacy shortcuts report through the same Result. */
    private fun legacy(edit: TextEdit, typedMarker: String): Result {
        val start = lineStart(edit.text, edit.selectionStart)
        val line = classifyAt(
            edit.text.split("\n"), edit.text.substring(0, start).count { it == '\n' }
        )
        return Result(
            edit,
            if (line.lineKind == LineKind.DIVIDER) Action.DIVIDER else Action.CONVERT,
            line.kind, line.lineKind,
            headingLevel = line.headingLevel, checked = line.checked, number = line.number,
            indent = line.indent, marker = line.marker, typedMarker = typedMarker,
            contentStart = start + line.prefixLength, style = line.style
        )
    }
}
