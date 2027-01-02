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
        val clean = token.trim().trimEnd('.', ',', ';', ')', '\u060C', '\u061B', '\u061F', '!', '?', '"', '\'')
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

/** One auto-recognised stretch of [text]: where it is, what it is, and what a tap opens. */
data class RecognizedSpan(
    val start: Int,
    val end: Int,
    val kind: SegmentKind,
    val target: String
)

/**
 * Strict recognition for the editor, where a false positive turns ordinary writing into a
 * link: a URL needs a scheme, `www.`, or a dotted name ending in a known TLD; a phone
 * number needs a `+` country code, grouped digits (0100 123 4567, 555-123-4567), an
 * area code in brackets, or a long 0-prefixed mobile run. Plain numbers, dates, times,
 * decimals and versions are left alone. Markdown links are the caller's business and
 * win over anything found inside them.
 */
fun Recognize.findAll(text: String): List<RecognizedSpan> {
    if (text.isEmpty()) return emptyList()
    val found = mutableListOf<RecognizedSpan>()

    fun add(start: Int, end: Int, kind: SegmentKind, target: String) {
        if (end > start) found += RecognizedSpan(start, end, kind, target)
    }

    for (match in emailPattern.findAll(text)) {
        add(match.range.first, match.range.last + 1, SegmentKind.EMAIL, "mailto:" + match.value)
    }
    for (match in schemeUrlPattern.findAll(text)) {
        val raw = trimUrlTail(match.value)
        if (raw.length < 4) continue
        val target = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
        add(match.range.first, match.range.first + raw.length, SegmentKind.LINK, target)
    }
    for (match in bareDomainPattern.findAll(text)) {
        val raw = trimUrlTail(match.value)
        add(match.range.first, match.range.first + raw.length, SegmentKind.LINK, "https://$raw")
    }
    for (match in phonePattern.findAll(text)) {
        val raw = match.value.trim()
        val digits = raw.count { it.isDigit() }
        if (digits !in 7..15) continue
        // A date or a year range is not a phone number, however it is grouped.
        if (dateLike.matches(raw)) continue
        val start = match.range.first + (match.value.length - match.value.trimStart().length)
        val dial = (if (raw.startsWith("+")) "+" else "") + raw.filter { it.isDigit() }
        add(start, start + raw.length, SegmentKind.NUMBER, "tel:$dial")
    }

    // Earliest first, longest first at the same start; overlaps (a domain inside an
    // email, digits inside a URL) keep only the first, widest claim.
    val sorted = found.sortedWith(compareBy({ it.start }, { -(it.end - it.start) }))
    val out = mutableListOf<RecognizedSpan>()
    var coveredUntil = -1
    for (span in sorted) {
        if (span.start < coveredUntil) continue
        out += span
        coveredUntil = span.end
    }
    return out
}

/** The recognised span covering [offset] (either edge counts, for a caret), or null. */
fun Recognize.at(text: String, offset: Int): RecognizedSpan? =
    findAll(text).firstOrNull { offset in it.start..it.end }

private val emailPattern =
    Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")

private val schemeUrlPattern =
    Regex("(?i)(?:https?://|www\\.)[^\\s<>\\[\\]{}|\\\\^`\"]+")

private val bareDomainPattern = Regex(
    "(?i)(?<![\\w@.\\-])(?:[a-z0-9](?:[a-z0-9\\-]*[a-z0-9])?\\.)+" +
        "(?:com|org|net|io|co|me|app|dev|edu|gov|info|biz|xyz|ai|tv|cc|eg|sa|ae|uk|de|fr|site|online|store|tech)" +
        "(?:/[^\\s<>\\[\\]{}|\\\\^`\"]*)?(?![\\w\\-])"
)

private val phonePattern = Regex(
    "(?<![\\w+])\\+\\d[\\d\\s().\\-]{5,}\\d(?![\\w])" +
        "|(?<![\\w+])\\(\\d{2,4}\\)\\s?\\d{3,4}[\\s\\-]\\d{3,4}(?![\\w])" +
        "|(?<![\\w+\\-])\\d{3,4}[\\s\\-]\\d{3,4}[\\s\\-]\\d{3,4}(?![\\w\\-])" +
        "|(?<![\\w+])0\\d{9,10}(?![\\w])"
)

private val dateLike = Regex("\\d{4}[\\s\\-]\\d{1,2}[\\s\\-]\\d{1,2}|\\d{1,2}[\\s\\-]\\d{1,2}[\\s\\-]\\d{4}")

/** Sentence punctuation after a URL is the sentence's, not the address's. */
private fun trimUrlTail(raw: String): String {
    var end = raw.length
    // Latin and Arabic sentence punctuation alike: ، ؛ ؟ and closing
    // quotes/brackets after an address belong to the sentence around it,
    // which matters in mixed Arabic/URL writing with no space before them.
    val tail = ".,;:!?'\"\u060C\u061B\u061F\u00BB\u203A\u300D\u300F"
    while (end > 0 && raw[end - 1] in tail) end--
    // A closing bracket belongs to the URL only when it balances an opening one.
    while (end > 0 && raw[end - 1] == ')' &&
        raw.substring(0, end).count { it == ')' } > raw.substring(0, end).count { it == '(' }
    ) end--
    while (end > 0 && raw[end - 1] in tail) end--
    return raw.substring(0, end)
}
