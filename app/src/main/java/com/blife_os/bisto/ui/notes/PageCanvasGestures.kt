package com.blife_os.bisto.ui.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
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
    onTap: (Offset) -> Unit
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
                var up = false
                while (!up) {
                    val event = awaitPointerEvent(
                        androidx.compose.ui.input.pointer.PointerEventPass.Initial
                    )
                    // A second finger means pinch/scroll, never a tap or a page turn.
                    if (event.changes.any { it.id != down.id && it.pressed }) {
                        cancelled = true
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.changedToUpOrCanceled()) {
                        if (change != null && !cancelled && !turned && !longPressed &&
                            change.uptimeMillis - down.uptimeMillis <
                            viewConfiguration.longPressTimeoutMillis &&
                            hypot(totalX, totalY) <= viewConfiguration.touchSlop
                        ) {
                            latestOnTap(down.position)
                        }
                        up = true
                        break
                    }
                    val delta = change.position - change.previousPosition
                    totalX += delta.x
                    totalY += delta.y
                    if (change.uptimeMillis - down.uptimeMillis >=
                        viewConfiguration.longPressTimeoutMillis
                    ) {
                        longPressed = true
                    }
                    if (swipeEnabled && !turned && !cancelled && !longPressed) {
                        val fire = com.blife_os.bisto.core.PageSwipe.turn(
                            vertical = vertical,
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
                    if (turned) change.consume()
                }
            }
        }
    }
}

private fun androidx.compose.ui.input.pointer.PointerInputChange.changedToDown(): Boolean =
    pressed && !previousPressed

private fun androidx.compose.ui.input.pointer.PointerInputChange.changedToUpOrCanceled(): Boolean =
    !pressed && previousPressed
