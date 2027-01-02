package com.blife_os.bisto.core

/**
 * The arithmetic of "how much of it is in my head": a card's percentage, a group's percentage, and
 * the totals behind them. Plain numbers so the screens never invent one.
 */
object Progress {

    /** A single card, 0..100. Null when nothing was asked for, so the screen shows a dash. */
    fun percent(required: Double, done: Double): Double? {
        if (required <= 0.0) return null
        val raw = done / required * 100.0
        return raw.coerceIn(0.0, 100.0)
    }

    /** The whole group: everything done over everything required. Null when nothing is required. */
    fun groupPercent(required: List<Double>, done: List<Double>): Double? {
        val totalRequired = required.sum()
        if (totalRequired <= 0.0) return null
        return (done.sum() / totalRequired * 100.0).coerceIn(0.0, 100.0)
    }

    fun format(percent: Double?): String = when {
        percent == null -> "—"
        else -> "${Math.round(percent)}%"
    }

    /** How much is left on a card, never below zero. */
    fun remaining(required: Double, done: Double): Double = (required - done).coerceAtLeast(0.0)

    /**
     * A completed amount can never be more than what was required. A card of 20 pages cannot have
     * 25 done: that is not a percentage over 100, it is a mistake in the number, and it is refused
     * rather than quietly trimmed.
     */
    fun tooMuchDone(required: Double, done: Double): Boolean = required > 0.0 && done > required + 0.0001

    /** The amount to store: the number he typed, or the ceiling when he typed past it. */
    fun clampDone(required: Double, done: Double): Double = when {
        done < 0.0 -> 0.0
        required > 0.0 && done > required -> required
        else -> done
    }
}
