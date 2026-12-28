package com.blife_os.bisto.ui.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Gestures for the whole page canvas: tap-to-write and full-page swipe, observed from an
 * ancestor of the scrolling content — never from an overlay sibling above it.
 *
 * That distinction is the 0.48 tap-anywhere bug: PageFullSwipe was a fillMaxSize Box placed
 * after (above) the scroll content in the same Box. Hit testing picks the topmost sibling
 * branch, so every tap on the canvas landed in the swipe observer's branch and the text
 * fields, gaps and tap-below area underneath were never in the hit path at all — observing
 * in the Initial pass and not consuming did not help, because the children never saw the
 * event to begin with. Swipe worked; taps, caret placement and scrolling did not reach the
 * editor.
 *
 * As an ancestor modifier this observer is in the hit path of every child. It watches in the
 * Initial pass and consumes nothing for a tap, so the native BasicTextField still places the
 * caret at the tapped offset and image/table/attachment controls still get their taps; the
 * caller decides from the tap position whether it was blank space that should start writing
 * (see TapInsertionResolver). Only once a page turn is certain does it consume, so vertical
 * scrolling and text selection are untouched.
 *
 * Horizontal page turns are an interactive drag, not a threshold that fires a canned
 * animation: once the drag is clearly sideways the caller is told the translation on every
 * move (both pages follow the finger, and stopping midway shows part of each), and on
 * release it is told the translation and the release velocity so it can settle by progress
 * and speed. Vertical mode keeps the edge threshold turn.
 *
 * A press held past the long-press timeout is selection territory: it can neither become a
 * tap nor turn the page, however far the selection handles are then dragged. The caller also
 * passes swipeEnabled=false while a selection exists; that restarts this detector, which
 * drops the in-flight gesture instead of turning the page with it.
 */
@Composable
fun rememberPageCanvasGestures(
    vertical: Boolean,
    swipeEnabled: Boolean,
    atTop: Boolean,
    atBottom: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTap: (Offset) -> Unit,
    /** Interactive horizontal drag: continuous translation in px (left = negative). */
    onHorizontalDrag: (Float) -> Unit = {},
    /** Release: final translation and release velocity in px/s. */
    onHorizontalDragEnd: (Float, Float) -> Unit = { _, _ -> },
    onHorizontalDragCancel: () -> Unit = {}
): Modifier {
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    // The gesture block outlives recompositions (its keys do not change when the page turns),
    // so everything that changes per page or per scroll position is read through
    // rememberUpdatedState. Capturing the callbacks directly kept the first page's callbacks:
    // the second swipe in a row re-ran the first turn and went nowhere (0.48.1).
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    val latestAtTop by rememberUpdatedState(atTop)
    val latestAtBottom by rememberUpdatedState(atBottom)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnDrag by rememberUpdatedState(onHorizontalDrag)
    val latestOnDragEnd by rememberUpdatedState(onHorizontalDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onHorizontalDragCancel)
    return Modifier.pointerInput(vertical, swipeEnabled, threshold) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(
                    androidx.compose.ui.input.pointer.PointerEventPass.Initial
                ).changes.firstOrNull { it.changedToDown() } ?: continue
                var totalX = 0f
                var totalY = 0f
                var turned = false
                var cancelled = false
                var longPressed = false
                var dragging = false
                var dragOffset = 0f
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)
                var up = false
                while (!up) {
                    val event = awaitPointerEvent(
                        androidx.compose.ui.input.pointer.PointerEventPass.Initial
                    )
                    // A second finger means pinch/scroll, never a tap or a page turn.
                    if (event.changes.any { it.id != down.id && it.pressed }) {
                        if (!cancelled && dragging) {
                            dragging = false
                            latestOnDragCancel()
                        }
                        cancelled = true
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.changedToUpOrCanceled()) {
                        if (change != null) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                        }
                        when {
                            dragging && !cancelled -> {
                                val velocity = runCatching {
                                    velocityTracker.calculateVelocity().x
                                }.getOrDefault(0f)
                                latestOnDragEnd(dragOffset, velocity)
                            }
                            change != null && !cancelled && !turned && !longPressed &&
                                change.uptimeMillis - down.uptimeMillis <
                                viewConfiguration.longPressTimeoutMillis &&
                                hypot(totalX, totalY) <= viewConfiguration.touchSlop ->
                                latestOnTap(down.position)
                        }
                        up = true
                        break
                    }
                    val delta = change.position - change.previousPosition
                    totalX += delta.x
                    totalY += delta.y
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    if (!dragging &&
                        change.uptimeMillis - down.uptimeMillis >=
                        viewConfiguration.longPressTimeoutMillis
                    ) {
                        longPressed = true
                    }
                    if (swipeEnabled && !cancelled && !longPressed) {
                        if (vertical) {
                            if (!turned) {
                                val fire = com.blife_os.bisto.core.PageSwipe.turn(
                                    vertical = true,
                                    atTop = latestAtTop,
                                    atBottom = latestAtBottom,
                                    totalX = totalX,
                                    totalY = totalY,
                                    threshold = threshold
                                )
                                if (fire != 0) {
                                    turned = true
                                    if (fire > 0) latestOnNext() else latestOnPrevious()
                                }
                            }
                        } else if (!dragging) {
                            // Clearly sideways, past the slop: the drag is ours.
                            // A mostly-vertical drag stays a scroll, and a press
                            // held still stays selection (longPressed above).
                            if (abs(totalX) > viewConfiguration.touchSlop &&
                                abs(totalX) > abs(totalY) * 1.5f
                            ) {
                                dragging = true
                            }
                        }
                        if (dragging) {
                            // Start from zero at the slop so the page does not
                            // jump by the slop distance when the drag begins.
                            val slop = viewConfiguration.touchSlop
                            dragOffset = if (totalX >= 0f) {
                                (totalX - slop).coerceAtLeast(0f)
                            } else {
                                (totalX + slop).coerceAtMost(0f)
                            }
                            latestOnDrag(dragOffset)
                        }
                    }
                    if (turned || dragging) change.consume()
                }
            }
        }
    }
}

private fun androidx.compose.ui.input.pointer.PointerInputChange.changedToDown(): Boolean =
    pressed && !previousPressed

private fun androidx.compose.ui.input.pointer.PointerInputChange.changedToUpOrCanceled(): Boolean =
    !pressed && previousPressed
