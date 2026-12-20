package com.blife_os.bisto.core

/** One line of a ranking: the place, and the score that earned it. */
data class Ranked<T>(val place: Int, val item: T, val score: Double)

object Ranking {

    /**
     * Highest score first. Equal scores share a place and the next one skips, the way a race is
     * scored: two firsts are followed by a third.
     */
    fun <T> rank(items: List<T>, score: (T) -> Double): List<Ranked<T>> {
        val ordered = items.sortedByDescending(score)
        val out = mutableListOf<Ranked<T>>()
        var place = 0
        var previous: Double? = null
        var shown = 0
        for (item in ordered) {
            val value = score(item)
            shown += 1
            if (previous == null || value != previous) {
                place = shown
                previous = value
            }
            out += Ranked(place, item, value)
        }
        return out
    }
}
