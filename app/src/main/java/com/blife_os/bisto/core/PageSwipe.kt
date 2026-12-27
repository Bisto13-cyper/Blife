package com.blife_os.bisto.core

/**
 * When a drag on the page itself turns the page. Pure decision, kept out of
 * the gesture code so the thresholds are testable without a phone: the UI
 * feeds it the drag totals so far and fires at most once per gesture.
 */
object PageSwipe {

    /**
     * +1 for the next page, -1 for the previous, 0 for no turn (yet).
     *
     * Horizontal: swipe left = next, right = previous, recognised only when
     * the drag is clearly sideways, so vertical scrolling and taps are
     * untouched. Vertical: swipe up = next / down = previous, recognised
     * only when the page is already scrolled to that edge, so a long page
     * still scrolls normally and the turn happens at its top/bottom.
     */
    fun turn(
        vertical: Boolean,
        atTop: Boolean,
        atBottom: Boolean,
        totalX: Float,
        totalY: Float,
        threshold: Float
    ): Int = if (vertical) {
        when {
            totalY < -threshold && atBottom &&
                kotlin.math.abs(totalY) > kotlin.math.abs(totalX) * 1.5f -> 1
            totalY > threshold && atTop &&
                kotlin.math.abs(totalY) > kotlin.math.abs(totalX) * 1.5f -> -1
            else -> 0
        }
    } else {
        when {
            totalX < -threshold &&
                kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.5f -> 1
            totalX > threshold &&
                kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.5f -> -1
            else -> 0
        }
    }
}
