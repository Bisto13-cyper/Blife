package com.blife_os.bisto.core

import kotlin.math.abs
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

    // ---------- interactive horizontal drag ----------

    /** Fraction of the canvas a slow drag must cross before release turns the page. */
    const val SETTLE_FRACTION = 0.35f

    /** Release speed (px/s) that turns the page however short the drag was. */
    const val FLING_VELOCITY_PX_PER_SEC = 700f

    /**
     * Where a released drag settles: +1 next page, -1 previous, 0 back to the page
     * being read. Velocity wins over distance (a quick flick turns, a quick flick
     * back cancels a long drag), then distance decides a slow drag. A direction
     * with no page to go to always settles back, however hard the flick.
     * [offsetPx] is the drag translation: negative = dragged left = towards next.
     */
    fun settleDirection(
        offsetPx: Float,
        widthPx: Float,
        velocityPxPerSec: Float,
        hasPrevious: Boolean,
        hasNext: Boolean
    ): Int {
        if (widthPx <= 0f || offsetPx.isNaN() || velocityPxPerSec.isNaN()) return 0
        // A fling in the direction the pages already moved turns; a fling back
        // against a long drag cancels to the current page instead of jumping
        // past it to the page on the other side.
        if (velocityPxPerSec <= -FLING_VELOCITY_PX_PER_SEC) {
            return if (offsetPx <= 0f && hasNext) 1 else 0
        }
        if (velocityPxPerSec >= FLING_VELOCITY_PX_PER_SEC) {
            return if (offsetPx >= 0f && hasPrevious) -1 else 0
        }
        val progress = offsetPx / widthPx
        return when {
            progress <= -SETTLE_FRACTION && hasNext -> 1
            progress >= SETTLE_FRACTION && hasPrevious -> -1
            else -> 0
        }
    }

    /**
     * The translation actually drawn for a raw drag [offsetPx]: one canvas at most,
     * and rubber-banded towards a side with no page, so the first page resists
     * instead of sliding away into blank space.
     */
    fun clampDragOffset(
        offsetPx: Float,
        widthPx: Float,
        hasPrevious: Boolean,
        hasNext: Boolean
    ): Float {
        if (widthPx <= 0f || offsetPx.isNaN()) return 0f
        val towardsMissing = (offsetPx > 0f && !hasPrevious) || (offsetPx < 0f && !hasNext)
        val drawn = if (towardsMissing) offsetPx * 0.35f else offsetPx
        val cap = if (towardsMissing) widthPx * 0.25f else widthPx
        return drawn.coerceIn(-cap, cap)
    }

    /**
     * How long the completion slide runs after release: proportional to the distance
     * left, shortened by a fast fling, never longer than the ordinary slide and
     * never a flicker. Animations off ([baseMs] 0) stays instant.
     */
    fun settleDurationMs(
        remainingPx: Float,
        widthPx: Float,
        velocityPxPerSec: Float,
        baseMs: Int
    ): Int {
        if (baseMs <= 0 || widthPx <= 0f) return 0
        val fraction = (abs(remainingPx) / widthPx).coerceIn(0f, 1f)
        var duration = (baseMs * fraction).roundToInt()
        if (abs(velocityPxPerSec) >= 1500f) duration = minOf(duration, 160)
        return duration.coerceIn(minOf(90, baseMs), baseMs)
    }
}
