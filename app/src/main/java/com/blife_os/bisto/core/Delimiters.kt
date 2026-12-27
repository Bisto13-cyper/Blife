package com.blife_os.bisto.core

/**
 * The characters that come in pairs, and what a toolbar button or a typed opening character does
 * with them.
 *
 * Two promises: with text selected, the selection is wrapped; with nothing selected, both halves
 * are written and the caret is left between them, so he can type straight away. And a closing
 * character he types over one that was inserted for him is not doubled.
 */
object Delimiters {

    data class Pair(val open: String, val close: String)

    val pairs: List<Pair> = listOf(
        Pair("\"", "\""),
        Pair("'", "'"),
        Pair("(", ")"),
        Pair("[", "]"),
        Pair("{", "}"),
        Pair("*", "*"),
        Pair("**", "**"),
        Pair("~~", "~~"),
        Pair("`", "`")
    )

    /** The pair a typed character opens, if it opens one. */
    fun pairFor(opening: String): Pair? = pairs.firstOrNull { it.open == opening }

    /**
     * Wraps the selection in [pair], or writes both halves and puts the caret between them.
     * A non-empty selection stays selected (shifted past the opening half), so the toolbar can
     * toggle the pair back off and the ink palette still sees the words it is colouring.
     */
    fun wrap(text: String, start: Int, end: Int, pair: Pair): TextEdit {
        val from = minOf(start, end).coerceIn(0, text.length)
        val to = maxOf(start, end).coerceIn(0, text.length)
        if (from == to) {
            val next = text.substring(0, from) + pair.open + pair.close + text.substring(from)
            val caret = from + pair.open.length
            return TextEdit(next, caret, caret)
        }
        val chosen = text.substring(from, to)
        val next = text.substring(0, from) + pair.open + chosen + pair.close + text.substring(to)
        return TextEdit(next, from + pair.open.length, to + pair.open.length)
    }

    /** Opening characters that wrap a selection when typed over it, instead of replacing it. */
    private val typedWrapOpenings = setOf("\"", "'", "(", "[", "{", "`")

    /**
     * Typing an opening quote, bracket or backtick with words selected wraps those words in the
     * pair (selection retained) instead of replacing them. Returns null for an empty selection
     * or a character that opens no pair, so normal typing — including [autoClose] — is untouched.
     */
    fun wrapSelectionWithTyped(text: String, start: Int, end: Int, typed: String): TextEdit? {
        if (typed !in typedWrapOpenings) return null
        val from = minOf(start, end).coerceIn(0, text.length)
        val to = maxOf(start, end).coerceIn(0, text.length)
        if (from == to) return null
        val pair = pairFor(typed) ?: return null
        return wrap(text, from, to, pair)
    }

    /**
     * What typing an opening character should do: write the closing half too and keep the caret
     * inside. Returns null when the character does not open anything, so normal typing is untouched.
     */
    fun autoClose(text: String, cursor: Int, typed: String): TextEdit? {
        val pair = pairFor(typed) ?: return null
        if (typed.isEmpty()) return null
        val at = cursor.coerceIn(0, text.length)
        // A quote or an apostrophe touching a word is part of the word, not a pair: "don't" must
        // stay "don't" and must not become "don''t". Brackets after a word are still opened.
        val before = text.getOrNull(at - 1)
        val touchingWord = before != null && before.isLetterOrDigit()
        val wordSensitive = typed == "'" || typed == "\"" || typed == "`"
        if (touchingWord && wordSensitive) return null
        val next = text.substring(0, at) + pair.open + pair.close + text.substring(at)
        val caret = at + pair.open.length
        return TextEdit(next, caret, caret)
    }

    /**
     * True when the character at the caret is the closing half that was written for him, in which
     * case typing it again should step over it instead of adding a second one.
     */
    fun shouldStepOver(text: String, cursor: Int, typed: String): Boolean {
        if (typed.isEmpty()) return false
        val pair = pairs.firstOrNull { it.close == typed } ?: return false
        val at = cursor.coerceIn(0, text.length)
        return text.startsWith(pair.close, at)
    }

    /** Backspace inside an empty pair removes both halves, so he is not left with a stray closer. */
    fun deletePair(text: String, cursor: Int): TextEdit? {
        val at = cursor.coerceIn(0, text.length)
        if (at <= 0 || at >= text.length) return null
        val pair = pairs.firstOrNull {
            it.open.length == it.close.length &&
                text.regionMatches(at - it.open.length, it.open, 0, it.open.length) &&
                text.regionMatches(at, it.close, 0, it.close.length)
        } ?: return null
        val next = text.substring(0, at - pair.open.length) + text.substring(at + pair.close.length)
        val caret = at - pair.open.length
        return TextEdit(next, caret, caret)
    }
}
