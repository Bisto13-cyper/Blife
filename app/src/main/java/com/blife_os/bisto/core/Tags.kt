package com.blife_os.bisto.core

/**
 * Tags are kept as one comma-separated string on the row, so a note or an idea can carry any number
 * of them without a second table. The separator accepts the Arabic comma too, because that is what
 * an Arabic keyboard offers.
 */
object Tags {

    private val separators = charArrayOf(',', '\u060C')

    fun parse(raw: String): List<String> = raw
        .split(*separators)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    fun format(tags: List<String>): String = parse(tags.joinToString(",")).joinToString(", ")

    /** Adds [tag] unless it is already there, and keeps the rest in order. */
    fun add(raw: String, tag: String): String {
        val clean = tag.trim().trimStart('#').trim()
        if (clean.isEmpty()) return raw
        if (has(raw, clean)) return raw
        return format(parse(raw) + clean)
    }

    fun remove(raw: String, tag: String): String {
        val clean = tag.trim().trimStart('#').trim()
        return format(parse(raw).filterNot { it.equals(clean, ignoreCase = true) })
    }

    fun has(raw: String, tag: String): Boolean =
        parse(raw).any { it.equals(tag.trim().trimStart('#'), ignoreCase = true) }
}
