package com.blife_os.bisto.core

/**
 * The order rules of a notebook's pages, kept apart from the database and the screen so they can
 * be tested on their own: which page follows which, what a move does, what a duplicate copies, and
 * the guard that stops one swipe from creating a pile of pages.
 */
object PageOrder {

    /** Where the pages are after moving the one at [from] to [to]. Out of range moves change nothing. */
    fun <T> moved(pages: List<T>, from: Int, to: Int): List<T> {
        if (from !in pages.indices || to !in pages.indices || from == to) return pages
        val next = pages.toMutableList()
        val page = next.removeAt(from)
        next.add(to, page)
        return next
    }

    /** A copy of the page at [index] placed right after it, or the list unchanged when there is none. */
    fun <T> duplicated(pages: List<T>, index: Int): List<T> {
        if (index !in pages.indices) return pages
        val next = pages.toMutableList()
        next.add(index + 1, pages[index])
        return next
    }

    /**
     * Removing a page, but never the last one: a notebook always keeps one editable page, so there
     * is always somewhere to write.
     */
    fun <T> removed(pages: List<T>, index: Int): List<T> {
        if (index !in pages.indices) return pages
        if (pages.size <= 1) return pages
        val next = pages.toMutableList()
        next.removeAt(index)
        return next
    }

    /** The page after [index], or null when he is already on the last one. */
    fun nextIndex(count: Int, index: Int): Int? =
        if (index + 1 in 0 until count) index + 1 else null

    /** The page before [index], or null when he is already on the first one. */
    fun previousIndex(index: Int): Int? = if (index - 1 >= 0) index - 1 else null

    /**
     * What a swipe does. Forward past the last page is the only gesture that creates a page, and
     * it is guarded by [lastCreatedAt] so one long swipe cannot create several: a new page is only
     * allowed once the guard window has passed.
     */
    data class Swipe(
        val targetIndex: Int,
        val createPage: Boolean
    )

    fun swipe(
        count: Int,
        index: Int,
        forward: Boolean,
        now: Long,
        lastCreatedAt: Long,
        guardMillis: Long = 600L
    ): Swipe? {
        if (count <= 0) return Swipe(targetIndex = 0, createPage = false)
        if (!forward) {
            val previous = previousIndex(index) ?: return null
            return Swipe(targetIndex = previous, createPage = false)
        }
        val next = nextIndex(count, index)
        if (next != null) return Swipe(targetIndex = next, createPage = false)
        if (now - lastCreatedAt < guardMillis) return null
        return Swipe(targetIndex = count, createPage = true)
    }

    /** A page number to show on screen, clamped so it can never read "0 / 3" or "7 / 3". */
    fun label(index: Int, count: Int): String {
        val total = count.coerceAtLeast(1)
        val current = (index + 1).coerceIn(1, total)
        return "$current / $total"
    }
}
