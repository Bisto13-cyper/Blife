package com.blife_os.bisto.core

/**
 * What is inside a piece of text: a link, a number, an email, or ordinary words.
 *
 * The point is that a link in a card is a link he can tap and a number is a number he can dial,
 * without the app ever guessing wrong about the words around them. Kept free of Android so the
 * split can be tested.
 */
enum class SegmentKind { TEXT, LINK, NUMBER, EMAIL }

data class Segment(val kind: SegmentKind, val text: String) {
    /** What a tap should open: the address with a scheme for a link, the bare digits for a number. */
    val target: String
        get() {
            val clean = text.trim()
            return when (kind) {
                SegmentKind.LINK -> if (clean.startsWith("http", ignoreCase = true)) clean else "https://$clean"
                SegmentKind.NUMBER -> clean.filter { it.isDigit() || it == '+' }
                SegmentKind.EMAIL -> clean
                SegmentKind.TEXT -> text
            }
        }
}

object Recognize {

    private val wordBreak = Regex("[\\s\\u060C,;]+")

    /**
     * Splits [text] into runs, keeping every character in the same order: nothing is dropped and
     * nothing is added, so what he typed is what he sees.
     */
    fun segments(text: String): List<Segment> {
        if (text.isEmpty()) return emptyList()
        val out = mutableListOf<Segment>()
        var index = 0
        while (index < text.length) {
            val tokenStart = index
            while (index < text.length && !text[index].isWhitespace()) index += 1
            val token = text.substring(tokenStart, index)
            val kind = kindOf(token)
            if (out.isNotEmpty() && out.last().kind == kind) {
                out[out.lastIndex] = out.last().copy(text = out.last().text + token)
            } else {
                out += Segment(kind, token)
            }
            // keep the whitespace with the run that follows it
            val spaceStart = index
            while (index < text.length && text[index].isWhitespace()) index += 1
            if (index > spaceStart) {
                val space = text.substring(spaceStart, index)
                if (out.isNotEmpty()) out[out.lastIndex] = out.last().copy(text = out.last().text + space)
            }
        }
        return out
    }

    fun kindOf(token: String): SegmentKind {
        val clean = token.trim().trimEnd('.', ',', ';', ')', '\u060C')
        if (clean.isEmpty()) return SegmentKind.TEXT
        if (isLink(clean)) return SegmentKind.LINK
        if (isEmail(clean)) return SegmentKind.EMAIL
        if (isNumber(clean)) return SegmentKind.NUMBER
        return SegmentKind.TEXT
    }

    /** A link needs a scheme or a dotted name with a real ending, so "3.5" stays a number. */
    fun isLink(token: String): Boolean {
        val lower = token.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) return true
        if (lower.startsWith("www.")) return true
        val parts = lower.split('.')
        if (parts.size < 2) return false
        val last = parts.last().substringBefore('/')
        if (last.length < 2 || !last.all { it.isLetter() }) return false
        if (token.any { it.isWhitespace() }) return false
        return parts.first().isNotEmpty() && parts.first().all { it.isLetterOrDigit() || it == '-' }
    }

    fun isEmail(token: String): Boolean {
        val at = token.indexOf('@')
        if (at <= 0 || at != token.lastIndexOf('@')) return false
        val domain = token.substring(at + 1)
        return domain.contains('.') && domain.substringAfterLast('.').length >= 2 && !token.any { it.isWhitespace() }
    }

    /** Digits, with the punctuation a phone number is allowed: + - ( ) and spaces are not here. */
    fun isNumber(token: String): Boolean {
        val digits = token.count { it.isDigit() }
        if (digits < 3) return false
        return token.all { it.isDigit() || it == '+' || it == '-' || it == '(' || it == ')' }
    }

    /** Just the tappable parts, for a list of "open this" rows. */
    fun actionable(text: String): List<Segment> =
        segments(text).filter { it.kind != SegmentKind.TEXT }
}
