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
     * Removing a page from a list, but never the last one: a notebook always keeps one editable
     * page, so there is always somewhere to write. (Deleting the only page in the repository
     * replaces it with a fresh empty page instead of shrinking the list to nothing.)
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

    /**
     * "Go to Page" entry: the typed 1-based page number as a 0-based index, or null when it
     * names no page — blank, not a number, zero, negative, past the end, or too large to be
     * a number at all. Null means "stay exactly where you are": the caller must not move,
     * clamp or guess. Arabic-Indic digits (٠١٢٣ and ۰۱۲۳) count as the numbers they are, so
     * an Arabic keyboard can type a page number too.
     */
    fun goToIndex(input: String, count: Int): Int? {
        if (count <= 0) return null
        val digits = input.trim().map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }.joinToString("")
        if (digits.isEmpty() || digits.any { it !in '0'..'9' }) return null
        val number = digits.toLongOrNull() ?: return null
        if (number < 1L || number > count.toLong()) return null
        return (number - 1L).toInt()
    }

    /** A page title as stored: trimmed, one line, blank meaning untitled. */
    fun cleanTitle(raw: String): String =
        raw.replace('\n', ' ').replace('\r', ' ').trim()

    /** What a page is called on screen: its own title, or the untitled label. */
    fun displayTitle(title: String, untitledLabel: String): String =
        cleanTitle(title).ifBlank { untitledLabel }

    /**
     * True when [title] is not a name the writer chose: blank, the old untitled
     * label, or an automatic "Page N" / "صفحة N" in either language. Such pages
     * are named by position (Page 1, Page 2, …) and renumber when the order
     * changes; a custom name is never touched by a reorder.
     */
    fun isAutoTitle(title: String): Boolean {
        val clean = cleanTitle(title)
        if (clean.isBlank()) return true
        if (clean == "Untitled Page" || clean == "صفحة بدون عنوان") return true
        return AUTO_TITLE.matches(clean)
    }

    private val AUTO_TITLE = Regex("^(Page|صفحة)\\s+\\d+$")

    /**
     * What a page is called on screen at [index]: its custom title, or the
     * automatic positional name ([autoLabel] already localised, e.g. "Page 3").
     * Because the automatic name is derived from position and never stored,
     * reordering renumbers automatic pages and leaves custom names alone.
     */
    fun displayTitle(title: String, index: Int, autoLabel: String): String =
        if (isAutoTitle(title)) autoLabel else cleanTitle(title)

    /**
     * The title a duplicate is born with: "Original (Copy)", built from the words the
     * screen shows (an untitled page copies as "Untitled Page (Copy)"). The suffix is
     * passed in already localised; duplicating a copy appends it again, so a copy of a
     * copy never pretends to be the original.
     */
    fun copyTitle(title: String, untitledLabel: String, copySuffix: String): String =
        displayTitle(title, untitledLabel) + " " + copySuffix.trim()

    /**
     * Which index is current after the page at [deletedIndex] is removed from a document
     * of [countBefore] pages that was showing [currentIndex]. Deleting another page keeps
     * the same page current (its index shifts if the deleted page sat before it); deleting
     * the current page lands on the page that slides into its place, or the previous page
     * when it was the last. Deleting the only page leaves a fresh empty page at 0. The
     * result is always a valid index in the document that remains.
     */
    fun indexAfterDelete(countBefore: Int, deletedIndex: Int, currentIndex: Int): Int {
        if (countBefore <= 1) return 0
        val current = currentIndex.coerceIn(0, countBefore - 1)
        val deleted = deletedIndex.coerceIn(0, countBefore - 1)
        return when {
            deleted < current -> current - 1
            deleted > current -> current
            else -> minOf(deleted, countBefore - 2)
        }
    }

    /**
     * Which index is current after moving the page at [from] to [to]: the same page stays
     * current, only its index follows the reorder. Out-of-range moves change nothing.
     */
    fun indexAfterMove(count: Int, currentIndex: Int, from: Int, to: Int): Int {
        if (count <= 0) return 0
        val current = currentIndex.coerceIn(0, count - 1)
        if (from !in 0 until count || to !in 0 until count || from == to) return current
        return when {
            current == from -> to
            from < current && current <= to -> current - 1
            to <= current && current < from -> current + 1
            else -> current
        }
    }

    /**
     * Which index is current after deleting every page in [deletedIndices] from a
     * document of [countBefore] pages showing [currentIndex]. The same page stays
     * current when it survives; when it is deleted the next surviving page (the one
     * that slides into view) is current, or the previous surviving one at the end.
     * Deleting everything lands on the fresh empty replacement at 0. Unselected
     * pages are never removed by this calculation, only counted as survivors.
     */
    fun indexAfterDeleteMany(
        countBefore: Int,
        deletedIndices: Set<Int>,
        currentIndex: Int
    ): Int {
        if (countBefore <= 0) return 0
        val deleted = deletedIndices.filter { it in 0 until countBefore }.toSet()
        val survivors = (0 until countBefore).filter { it !in deleted }
        if (survivors.isEmpty()) return 0
        val current = currentIndex.coerceIn(0, countBefore - 1)
        val survivor = when {
            current in survivors -> current
            else -> survivors.firstOrNull { it > current } ?: survivors.last()
        }
        return survivors.indexOf(survivor)
    }

    /**
     * Where a long-press drag in the page list would drop the page from [from]:
     * the drag travel in whole rows, clamped to the list, so the bottom page can
     * be taken straight to the top in one drag. [itemHeightPx] is one row's height.
     */
    fun dragTargetIndex(from: Int, dragOffsetPx: Float, itemHeightPx: Float, count: Int): Int {
        if (count <= 0 || from !in 0 until count) return from.coerceAtLeast(0)
        if (itemHeightPx <= 0f || dragOffsetPx.isNaN()) return from
        val rows = kotlin.math.round(dragOffsetPx / itemHeightPx).toInt()
        return (from + rows).coerceIn(0, count - 1)
    }

    /** Where "move up/down" sends the page at [index], or null at the end it already sits on. */
    fun moveTarget(count: Int, index: Int, delta: Int): Int? {
        val target = index + delta
        return if (index in 0 until count && target in 0 until count) target else null
    }
}
