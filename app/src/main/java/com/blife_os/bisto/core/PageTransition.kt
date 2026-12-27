package com.blife_os.bisto.core

import kotlin.math.roundToInt

/** Which way a page change travels, from the reader's point of view. */
enum class PageTransitionDirection { FORWARD, BACKWARD, NONE }

/**
 * The pure decisions behind the page-change slide, kept out of the composable so they can be
 * tested without a device: which way a navigation travels, how long it takes under the
 * system's animator duration scale, and where each page starts and ends.
 *
 * Direction is the index delta, because every route to another page — swipe, selector tap,
 * go-to-page, add, duplicate, delete — ends as "the page at index N is now current". The one
 * case the delta cannot describe is a different page landing on the same index (deleting the
 * current page in the middle, or its replacement when it was the only page): the page that
 * follows slides in, so that reads as [PageTransitionDirection.FORWARD]. Reordering keeps the
 * same page current, so it is [PageTransitionDirection.NONE] however far its index moved.
 */
object PageTransition {

    /** One slide, start to finish. Long enough to read as travel, short enough to swipe past. */
    const val DURATION_MS = 280

    fun direction(
        fromIndex: Int,
        toIndex: Int,
        samePage: Boolean = false
    ): PageTransitionDirection = when {
        samePage -> PageTransitionDirection.NONE
        toIndex > fromIndex -> PageTransitionDirection.FORWARD
        toIndex < fromIndex -> PageTransitionDirection.BACKWARD
        else -> PageTransitionDirection.FORWARD
    }

    /**
     * How long the slide runs under the system's animator duration scale
     * (`Settings.Global.ANIMATOR_DURATION_SCALE`). Animations switched off (scale 0) means the
     * page simply changes — no slide at all, which is also the reduced-motion behaviour. A
     * faster or slower system setting scales the slide with it, within sane bounds so an
     * extreme developer setting cannot make page turns crawl or vanish into a flicker.
     */
    fun durationMs(animatorScale: Float): Int {
        if (animatorScale <= 0f || animatorScale.isNaN()) return 0
        return (DURATION_MS * animatorScale.coerceIn(0.25f, 2f)).roundToInt()
    }

    /**
     * Where the incoming page starts, as a fraction of the canvas size along the travel axis:
     * +1 is one full canvas to the right (horizontal) or below (vertical), -1 the opposite.
     * Forward enters from the right / from below; backward is the exact reverse.
     */
    fun enterFrom(direction: PageTransitionDirection): Int = when (direction) {
        PageTransitionDirection.FORWARD -> 1
        PageTransitionDirection.BACKWARD -> -1
        PageTransitionDirection.NONE -> 0
    }

    /** Where the outgoing page ends: always the opposite side from where the new one entered. */
    fun exitTo(direction: PageTransitionDirection): Int = -enterFrom(direction)
}
