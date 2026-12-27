package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R

/**
 * The strip that turns the pages: it takes the direction he chose in the page settings, so the
 * pages can be turned left and right or up and down. It sits above the tools, not over the
 * writing area, so a swipe on the page itself is still a swipe on the text.
 */
@Composable
fun PageSwipeStrip(
    pageIndex: Int,
    pageCount: Int,
    onPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    /** True when the pages turn up and down instead of left and right. */
    vertical: Boolean = false,
    /** Page actions; the menu only appears for the ones the screen provides. */
    onOverview: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onMoveBack: (() -> Unit)? = null,
    onMoveForward: (() -> Unit)? = null,
    /** False when page swipe is switched off: the strip stays, the hint goes. */
    swipeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    var dragged by remember { mutableFloatStateOf(0f) }
    val step = with(LocalDensity.current) { 72.dp.toPx() }

    fun settle() {
        val turned = (dragged / step).toInt()
        if (turned != 0) {
            val target = pageIndex + turned
            when {
                target < 0 -> onPage(0)
                target >= pageCount -> onAddPage()
                else -> onPage(target)
            }
        }
        dragged = 0f
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(pageIndex, pageCount, vertical) {
                if (vertical) {
                    detectVerticalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { settle() },
                        onDragCancel = { dragged = 0f }
                    ) { _, delta -> dragged += delta }
                } else {
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { settle() },
                        onDragCancel = { dragged = 0f }
                    ) { _, delta -> dragged += delta }
                }
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (swipeEnabled) Text(
            text = stringResource(R.string.page_swipe_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 10.dp)
        )
        if (onOverview != null || onDuplicate != null || onDelete != null || onMoveBack != null || onMoveForward != null) {
            var menu by remember { mutableStateOf(false) }
            Box {
                Text(
                    text = "\u22EE",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { menu = true }
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                )
                androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (onOverview != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.pages_title)) },
                            onClick = { menu = false; onOverview() }
                        )
                    }
                    if (onDuplicate != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.page_duplicate)) },
                            onClick = { menu = false; onDuplicate() }
                        )
                    }
                    if (onMoveBack != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.page_move_back)) },
                            onClick = { menu = false; onMoveBack() }
                        )
                    }
                    if (onMoveForward != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.page_move_forward)) },
                            onClick = { menu = false; onMoveForward() }
                        )
                    }
                    if (onDelete != null) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.page_delete)) },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
            }
        }
        repeat(pageCount.coerceIn(1, 12)) { index ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (index == pageIndex) 9.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == pageIndex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
            )
        }
    }
}

/**
 * Swipe on the page itself: a drag that starts in the outer 24dp edge of the page turns it,
 * in the direction chosen in settings. The middle of the page is never touched, so selecting
 * text, scrolling a long page and tapping controls behave exactly as before; and while a
 * selection is active the edges are inert too. The strip and the toolbar page buttons remain
 * the conventional alternative.
 *
 * Horizontal: swipe left for the next page, right for the previous. Vertical: swipe up for
 * next, down for previous — still from the side edges, so a vertical scroll starting in the
 * middle of the page can never be mistaken for a page turn.
 */
@Composable
fun PageEdgeSwipe(
    vertical: Boolean,
    enabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    androidx.compose.foundation.layout.Box(modifier = modifier) {
        listOf(
            androidx.compose.ui.Alignment.CenterStart,
            androidx.compose.ui.Alignment.CenterEnd
        ).forEach { alignment ->
            var totalX by remember { mutableFloatStateOf(0f) }
            var totalY by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(alignment)
                    .width(24.dp)
                    .fillMaxHeight()
                    .pointerInput(vertical, threshold) {
                        detectDragGestures(
                            onDragStart = { totalX = 0f; totalY = 0f },
                            onDragEnd = {
                                if (vertical) {
                                    if (totalY < -threshold &&
                                        kotlin.math.abs(totalY) > kotlin.math.abs(totalX) * 1.5f
                                    ) {
                                        onNext()
                                    } else if (totalY > threshold &&
                                        kotlin.math.abs(totalY) > kotlin.math.abs(totalX) * 1.5f
                                    ) {
                                        onPrevious()
                                    }
                                } else {
                                    if (totalX < -threshold &&
                                        kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.5f
                                    ) {
                                        onNext()
                                    } else if (totalX > threshold &&
                                        kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.5f
                                    ) {
                                        onPrevious()
                                    }
                                }
                                totalX = 0f
                                totalY = 0f
                            },
                            onDragCancel = { totalX = 0f; totalY = 0f }
                        ) { change, drag ->
                            change.consume()
                            totalX += drag.x
                            totalY += drag.y
                        }
                    }
            )
        }
    }
}
