package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.Priority

/**
 * Which single task deserves the top of the day.
 *
 * The pinned task wins while it is still open. Otherwise the most urgent open task wins, with the
 * earliest sort order breaking ties, so the answer is stable between openings instead of shuffling.
 */
object FocusPick {

    data class Candidate(
        val id: Long,
        val priority: Priority,
        val done: Boolean,
        val sortOrder: Int = 0
    )

    fun pick(candidates: List<Candidate>, pinnedId: Long?): Long? {
        if (candidates.isEmpty()) return null
        if (pinnedId != null) {
            val pinned = candidates.firstOrNull { it.id == pinnedId }
            if (pinned != null && !pinned.done) return pinned.id
        }
        return candidates
            .filter { !it.done }
            .sortedWith(
                compareByDescending<Candidate> { it.priority.ordinal }
                    .thenBy { it.sortOrder }
                    .thenBy { it.id }
            )
            .firstOrNull()
            ?.id
    }
}
