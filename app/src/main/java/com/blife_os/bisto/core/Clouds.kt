package com.blife_os.bisto.core

/**
 * The emoji clouds above a picture: a handful of emoji that look as if they are drifting out of the
 * face, each of which he can take away. They are stored as one comma-separated string, the same way
 * tags are, so a person or his own profile needs no extra table for them.
 */
object Clouds {

    /** As many as fit above a picture without turning into a crowd. */
    const val MAX = 8

    private val separators = charArrayOf(',', '\u060C')

    fun parse(raw: String): List<String> = raw
        .split(*separators)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(MAX)

    fun format(clouds: List<String>): String = parse(clouds.joinToString(",")).joinToString(",")

    /** Adds [emoji] unless the clouds are full or it is already there. */
    fun add(raw: String, emoji: String): String {
        val clean = emoji.trim()
        if (clean.isEmpty()) return raw
        val current = parse(raw)
        if (current.size >= MAX || current.contains(clean)) return raw
        return format(current + clean)
    }

    fun removeAt(raw: String, index: Int): String {
        val current = parse(raw).toMutableList()
        if (index in current.indices) current.removeAt(index)
        return format(current)
    }

    fun isFull(raw: String): Boolean = parse(raw).size >= MAX

    /** Where one cloud sits, as a fraction of the picture's width and its own height offset. */
    data class Spot(val x: Float, val y: Float, val scale: Float)

    /**
     * A fixed, repeatable arrangement: the clouds spread across the top of the picture, each a
     * little higher or lower than its neighbour, and the first one drawn largest so the group reads
     * as coming out of the face rather than as a row of stickers.
     */
    fun layout(count: Int): List<Spot> {
        if (count <= 0) return emptyList()
        val step = 1f / (count + 1)
        return (0 until count).map { index ->
            val x = step * (index + 1)
            val y = -0.10f * ((index % 3) - 1).toFloat()
            val scale = 1f - 0.08f * index
            Spot(x = x.coerceIn(0.02f, 0.98f), y = y, scale = scale.coerceIn(0.6f, 1.2f))
        }
    }
}
