package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import androidx.compose.ui.res.stringResource

/**
 * Long-press detection for page objects (Phase 4), observed in the
 * Initial pass and never consuming until the long-press actually
 * fires: a normal tap still reaches the table cell / image buttons
 * exactly as before, a drag past touch slop (page scroll, table
 * scroll, column resize) cancels, and text selection inside a cell
 * only loses to a genuine stationary long-press, which then consumes
 * the rest of that gesture so the cell does not also select. The hold
 * duration is the writer's Interactions choice: null follows the
 * system long-press timeout, a custom value times this detector's own
 * press wait (it already observes the press, so the timer is exact).
 * The accessible alternative below never depends on the duration.
 */
@Composable
fun Modifier.objectLongPress(
    enabled: Boolean,
    durationMs: Long? = null,
    onLongPress: () -> Unit
): Modifier {
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    if (!enabled) return this
    return this.pointerInput(enabled, durationMs) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(PointerEventPass.Initial)
                    .changes.firstOrNull { it.pressed && !it.previousPressed }
                    ?: continue
                var cancelled = false
                var released = false
                val waited = withTimeoutOrNull(
                    durationMs ?: viewConfiguration.longPressTimeoutMillis
                ) {
                    while (!cancelled && !released) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes
                            .firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() >
                            viewConfiguration.touchSlop
                        ) {
                            cancelled = true
                        }
                        if (!change.pressed) released = true
                    }
                    true
                }
                if (waited == null && !cancelled && !released) {
                    latestOnLongPress()
                    // Swallow the rest of this gesture: the object is
                    // selected now, the cell/image under the finger must
                    // not also react to the same press.
                    var up = false
                    while (!up) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { change ->
                            if (change.id == down.id) {
                                change.consume()
                                if (!change.pressed) up = true
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The accessible alternative to long-press, always present for
 * TalkBack: a custom action on the object that selects it and shows
 * its toolbar, whether or not long-press editing is enabled.
 */
fun Modifier.objectEditAction(
    label: String,
    selectedLabel: String?,
    onSelect: () -> Unit
): Modifier = this.semantics {
    if (selectedLabel != null) contentDescription = selectedLabel
    customActions = listOf(
        CustomAccessibilityAction(label) {
            onSelect()
            true
        }
    )
}

/**
 * The visible menu button shown only when long-press editing is
 * turned off, so the toolbar is still reachable by tap. With
 * long-press on there is no persistent button (and never a persistent
 * toolbar) in the normal state.
 */
@Composable
fun ObjectMenuButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnClick by rememberUpdatedState(onClick)
    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        IconButton(
            onClick = { latestOnClick() },
            modifier = Modifier
                .padding(2.dp)
                .clip(CircleShape)
        ) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Selected-object outline colour, shared by table and image. */
@Composable
fun objectSelectionColor(): Color = MaterialTheme.colorScheme.primary

/** Label resources for the two object kinds' edit actions. */
@Composable
fun objectEditLabel(isTable: Boolean): String = stringResource(
    if (isTable) R.string.object_edit_table else R.string.object_edit_image
)
