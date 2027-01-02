package com.blife_os.bisto.core

/**
 * Arabic text that looks different is often the same text. This folds the shapes people type
 * interchangeably so a search for "احمد" finds "أحمد", "إحمد" and "احمد", and a search for
 * "مدرسه" finds "مدرسة".
 *
 * Deliberately lossy and one-way: it is only ever used to widen a search, never to store a value.
 */
object ArabicText {

    private val DIACRITICS = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private val TATWEEL = Regex("\\u0640")

    fun normalize(input: String): String {
        if (input.isEmpty()) return input
        val stripped = DIACRITICS.replace(TATWEEL.replace(input, ""), "")
        val folded = buildString(stripped.length) {
            for (ch in stripped) {
                when (ch) {
                    '\u0623', '\u0625', '\u0622', '\u0671', '\u0621' -> append('\u0627') // أ إ آ ٱ ء -> ا
                    '\u0629' -> append('\u0647')                                           // ة -> ه
                    '\u0649' -> append('\u064A')                                           // ى -> ي
                    '\u0624' -> append('\u0648')                                           // ؤ -> و
                    '\u0626' -> append('\u064A')                                           // ئ -> ي
                    else -> append(ch)
                }
            }
        }
        return folded.lowercase()
    }

    /**
     * The query, then the folded query when it differs. Duplicates removed so a query with no
     * Arabic in it costs exactly one search, the same as before this existed.
     */
    fun searchVariants(query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val folded = normalize(trimmed)
        return if (folded == trimmed.lowercase()) listOf(trimmed) else listOf(trimmed, folded)
    }
}
