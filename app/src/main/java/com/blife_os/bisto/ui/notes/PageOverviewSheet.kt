package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageField
import com.blife_os.bisto.core.PageOrder
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.data.entity.NotePageEntity
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * The page selector behind the top-bar pill: every page of the open document, by number
 * and title, with the current page marked. Tap a page to go straight to it, type a number
 * in "Go to Page" to jump, add a page, or manage one page — rename, duplicate, move,
 * delete — from its overflow menu. Holding a page and dragging reorders it directly
 * (bottom to top in one drag, with an insertion indicator; holding without dragging
 * still opens its menu, and the ≡ handle drags without the hold). Pages without a
 * custom name are called Page 1, Page 2, … by position and renumber on reorder;
 * custom names are preserved. Selecting several pages (with Select All) can change
 * their look together or delete exactly those pages after one confirmation naming
 * the count. Nothing here rewrites a page that chose its own look without asking first.
 *
 * Page actions are keyed by page id, not index, so a list that changes under an open
 * menu or dialog can never act on the wrong page.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PageOverviewContent(
    pages: List<NotePageEntity>,
    currentIndex: Int,
    onOpen: (Int) -> Unit,
    onAddPage: () -> Unit,
    onRename: (pageId: Long, title: String) -> Unit,
    onDuplicate: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onDeleteMany: (List<Long>) -> Unit = {},
    onMove: (Int, Int) -> Unit,
    onBulk: (pageIds: List<Long>, field: PageField, value: String?, mode: PageDefaults.BulkMode) -> Unit,
    hasCustomisation: (pageIds: List<Long>, field: PageField) -> Boolean,
    modifier: Modifier = Modifier
) {
    val chosen = remember { mutableStateListOf<Long>() }
    var selecting by remember { mutableStateOf(false) }
    var bulkOpen by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf<BulkRequest?>(null) }
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var renamingId by remember { mutableStateOf<Long?>(null) }
    var deletingId by remember { mutableStateOf<Long?>(null) }
    var goText by remember { mutableStateOf("") }
    var goError by remember { mutableStateOf(false) }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = currentIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    )
    var confirmingDeleteMany by remember { mutableStateOf(false) }
    // Long-press drag reorder: the dragged row follows the finger, an indicator
    // shows where it will land, and the move commits once on release.
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragFromIndex by remember { mutableStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragPointerY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val dragTarget = if (draggingId != null) {
        PageOrder.dragTargetIndex(dragFromIndex, dragOffsetY, itemHeightPx, pages.size)
    } else {
        -1
    }

    fun beginDrag(pageId: Long, index: Int, startYInRow: Float) {
        draggingId = pageId
        dragFromIndex = index
        dragOffsetY = 0f
        val itemOffset = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == index }?.offset ?: 0
        dragPointerY = itemOffset + startYInRow
    }

    fun updateDrag(amountY: Float) {
        dragOffsetY += amountY
        dragPointerY += amountY
    }

    fun finishDrag(openMenuIfNoMove: Boolean) {
        val pageId = draggingId
        val from = dragFromIndex
        val target = PageOrder.dragTargetIndex(from, dragOffsetY, itemHeightPx, pages.size)
        val moved = abs(dragOffsetY) > with(density) { 12.dp.toPx() }
        draggingId = null
        dragFromIndex = -1
        dragOffsetY = 0f
        when {
            pageId == null -> Unit
            !moved && openMenuIfNoMove -> menuFor = pageId
            moved && target != from && from in pages.indices -> onMove(from, target)
            else -> Unit
        }
    }

    // The row detectors are keyed by (page.id, index), so a row whose id and
    // index survive a change elsewhere in the list keeps its first
    // composition's finishDrag — with that moment's `pages` and `onMove`.
    // Deleting a page below this one in the same sheet session then left the
    // drop clamp using the old page count, and a drag to the very bottom
    // released onto an index that no longer exists (the move silently
    // refused). Always finish through the latest composition.
    val latestFinishDrag by rememberUpdatedState<(Boolean) -> Unit> { openMenuIfNoMove ->
        finishDrag(openMenuIfNoMove)
    }

    // Dragging to the list's edge scrolls it, so a page can be taken from the
    // bottom to the top even when the whole document does not fit on screen.
    LaunchedEffect(draggingId) {
        if (draggingId == null) return@LaunchedEffect
        val edgePx = with(density) { 56.dp.toPx() }
        while (draggingId != null) {
            delay(16)
            val viewport = listState.layoutInfo.viewportEndOffset -
                listState.layoutInfo.viewportStartOffset
            if (viewport <= 0) continue
            val step = when {
                dragPointerY < edgePx -> -14f
                dragPointerY > viewport - edgePx -> 14f
                else -> 0f
            }
            if (step != 0f) {
                val consumed = listState.scrollBy(step)
                dragOffsetY += consumed
            }
        }
    }

    fun submitGo() {
        val target = PageOrder.goToIndex(goText, pages.size)
        if (target == null) {
            // Invalid or out of range: say so, stay open, move nothing.
            goError = true
        } else {
            goError = false
            onOpen(target)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.pages_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (selecting) {
                TextButton(onClick = { selecting = false; chosen.clear() }) {
                    Text(stringResource(R.string.common_cancel))
                }
            } else {
                TextButton(onClick = { selecting = true }) {
                    Text(stringResource(R.string.pages_select))
                }
            }
        }
        Text(
            text = stringResource(R.string.pages_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (selecting) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.pages_selected_count, chosen.size),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.size(8.dp))
                TextButton(onClick = {
                    if (chosen.size >= pages.size) {
                        chosen.clear()
                    } else {
                        chosen.clear()
                        chosen.addAll(pages.map { it.id })
                    }
                }) {
                    Text(
                        stringResource(
                            if (chosen.size >= pages.size && pages.isNotEmpty()) {
                                R.string.pages_deselect_all
                            } else {
                                R.string.pages_select_all
                            }
                        )
                    )
                }
                TextButton(onClick = { bulkOpen = true }, enabled = chosen.isNotEmpty()) {
                    Text(stringResource(R.string.pages_bulk))
                }
                TextButton(
                    onClick = { confirmingDeleteMany = true },
                    enabled = chosen.isNotEmpty()
                ) {
                    Text(
                        stringResource(R.string.pages_delete_selected),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        Spacer(Modifier.size(10.dp))

        // Go to Page: a number, a button, and an honest error when it names no page.
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = goText,
                onValueChange = { goText = it; goError = false },
                label = { Text(stringResource(R.string.page_go_to)) },
                placeholder = { Text(PageOrder.label(currentIndex, pages.size)) },
                singleLine = true,
                isError = goError,
                supportingText = if (goError) {
                    { Text(stringResource(R.string.page_go_invalid, pages.size)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitGo() }),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(8.dp))
            OutlinedButton(onClick = { submitGo() }) {
                Text(stringResource(R.string.page_go))
            }
        }
        Spacer(Modifier.size(8.dp))
        OutlinedButton(onClick = onAddPage, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.a11y_editor_add_page))
        }
        Spacer(Modifier.size(8.dp))

        LazyColumn(
            state = listState,
            userScrollEnabled = draggingId == null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
        ) {
            itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                val selected = page.id in chosen
                val isCurrent = index == currentIndex
                val isDragging = draggingId == page.id
                val autoName = stringResource(R.string.page_number, index + 1)
                Column {
                    // Insertion indicator: where the dragged page will land.
                    if (draggingId != null && !isDragging && index == dragTarget &&
                        dragTarget < dragFromIndex
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { itemHeightPx = it.height.toFloat() }
                        .then(
                            if (isDragging) {
                                Modifier
                                    .zIndex(1f)
                                    .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                isDragging -> MaterialTheme.colorScheme.primaryContainer
                                selected -> MaterialTheme.colorScheme.primaryContainer
                                isCurrent -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                        )
                        .then(
                            if (isDragging) {
                                Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary,
                                    RoundedCornerShape(12.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .semantics { this.selected = isCurrent || selected }
                        .clickable {
                            if (selecting) {
                                if (selected) chosen.remove(page.id) else chosen.add(page.id)
                            } else if (draggingId == null) {
                                onOpen(index)
                            }
                        }
                        .then(
                            if (selecting) {
                                Modifier
                            } else {
                                Modifier.pointerInput(page.id, index) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { start ->
                                            beginDrag(page.id, index, start.y)
                                        },
                                        onDragEnd = { latestFinishDrag(true) },
                                        onDragCancel = { latestFinishDrag(false) },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            updateDrag(amount.y)
                                        }
                                    )
                                }
                            }
                        )
                        .heightIn(min = 56.dp)
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selecting) {
                        Checkbox(checked = selected, onCheckedChange = {
                            if (selected) chosen.remove(page.id) else chosen.add(page.id)
                        })
                        Spacer(Modifier.size(6.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = PageOrder.displayTitle(page.title, index, autoName),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = (if (PageOrder.isAutoTitle(page.title)) {
                                ""
                            } else {
                                autoName + " · "
                            }) + page.text.lineSequence()
                                .firstOrNull { it.isNotBlank() }.orEmpty()
                                .ifBlank { stringResource(R.string.page_empty) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCurrent) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = stringResource(R.string.page_current),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.size(2.dp))
                        Text(
                            text = stringResource(R.string.page_current),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (page.paper != null || page.background != null || page.ink != null ||
                        page.fontSp != null || page.font != null
                    ) {
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.page_overridden),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!selecting) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .pointerInput(page.id, index) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            beginDrag(page.id, index, start.y)
                                        },
                                        onDragEnd = { latestFinishDrag(false) },
                                        onDragCancel = { latestFinishDrag(false) },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            updateDrag(amount.y)
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "≡",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics {
                                    contentDescription = ""
                                }
                            )
                        }
                        Box {
                            IconButton(onClick = { menuFor = page.id }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.a11y_menu)
                                )
                            }
                            DropdownMenu(
                                expanded = menuFor == page.id,
                                onDismissRequest = { menuFor = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.page_rename)) },
                                    onClick = { menuFor = null; renamingId = page.id }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.page_duplicate)) },
                                    onClick = {
                                        menuFor = null
                                        pages.indexOfFirst { it.id == page.id }
                                            .takeIf { it >= 0 }?.let(onDuplicate)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.a11y_move_up)) },
                                    enabled = PageOrder.moveTarget(pages.size, index, -1) != null,
                                    onClick = {
                                        menuFor = null
                                        val from = pages.indexOfFirst { it.id == page.id }
                                        PageOrder.moveTarget(pages.size, from, -1)
                                            ?.let { to -> onMove(from, to) }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.a11y_move_down)) },
                                    enabled = PageOrder.moveTarget(pages.size, index, +1) != null,
                                    onClick = {
                                        menuFor = null
                                        val from = pages.indexOfFirst { it.id == page.id }
                                        PageOrder.moveTarget(pages.size, from, +1)
                                            ?.let { to -> onMove(from, to) }
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(R.string.page_delete),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = { menuFor = null; deletingId = page.id }
                                )
                            }
                        }
                    }
                }
                    if (draggingId != null && !isDragging && index == dragTarget &&
                        dragTarget > dragFromIndex
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        if (!selecting) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.pages_actions_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Rename: explicit Save/Cancel; blank saves as automatic (Page N) again.
    renamingId?.let { pageId ->
        val page = pages.firstOrNull { it.id == pageId }
        if (page != null) {
            val pageIndex = pages.indexOfFirst { it.id == pageId }
            val autoName = stringResource(R.string.page_number, pageIndex + 1)
            var draft by remember(pageId) {
                mutableStateOf(if (PageOrder.isAutoTitle(page.title)) "" else page.title)
            }
            AlertDialog(
                onDismissRequest = { renamingId = null },
                title = { Text(stringResource(R.string.page_rename)) },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text(stringResource(R.string.page_title_label)) },
                        placeholder = { Text(autoName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        onRename(pageId, draft)
                        renamingId = null
                    }) { Text(stringResource(R.string.common_save)) }
                },
                dismissButton = {
                    TextButton(onClick = { renamingId = null }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }

    // Delete: always confirmed, always naming the page; never a simple tap.
    deletingId?.let { pageId ->
        val index = pages.indexOfFirst { it.id == pageId }
        if (index >= 0) {
            val page = pages[index]
            AlertDialog(
                onDismissRequest = { deletingId = null },
                title = { Text(stringResource(R.string.page_delete)) },
                text = {
                    Text(
                        stringResource(
                            if (pages.size <= 1) R.string.page_delete_last_body
                            else R.string.page_delete_body,
                            PageOrder.displayTitle(
                                page.title, index,
                                stringResource(R.string.page_number, index + 1)
                            ),
                            index + 1
                        )
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        deletingId = null
                        onDelete(index)
                    }) {
                        Text(
                            stringResource(R.string.common_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingId = null }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }

    // Delete selected: one confirmation naming the count; only the selected
    // pages go, and deleting all of them leaves a fresh empty page.
    if (confirmingDeleteMany) {
        val count = chosen.count { id -> pages.any { it.id == id } }
        AlertDialog(
            onDismissRequest = { confirmingDeleteMany = false },
            title = { Text(stringResource(R.string.pages_delete_many_title, count)) },
            text = {
                Text(
                    stringResource(
                        if (count >= pages.size) {
                            R.string.pages_delete_many_all_body
                        } else {
                            R.string.pages_delete_many_body
                        },
                        count
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = chosen.toList()
                    confirmingDeleteMany = false
                    selecting = false
                    chosen.clear()
                    onDeleteMany(ids)
                }) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeleteMany = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (bulkOpen) {
        BulkEditDialog(
            onDismiss = { bulkOpen = false },
            onApply = { field, value, mode ->
                onBulk(chosen.toList(), field, value, mode)
                bulkOpen = false
                selecting = false
                chosen.clear()
            },
            askFirst = { field, value ->
                val request = BulkRequest(field, value)
                if (hasCustomisation(chosen.toList(), field)) {
                    confirming = request
                    false
                } else {
                    true
                }
            }
        )
    }

    confirming?.let { request ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text(stringResource(R.string.pages_bulk_confirm_title)) },
            text = { Text(stringResource(R.string.pages_bulk_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onBulk(chosen.toList(), request.field, request.value, PageDefaults.BulkMode.ALL)
                    confirming = null
                    bulkOpen = false
                    selecting = false
                    chosen.clear()
                }) { Text(stringResource(R.string.pages_bulk_all)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onBulk(chosen.toList(), request.field, request.value, PageDefaults.BulkMode.INHERITED_ONLY)
                        confirming = null
                        bulkOpen = false
                        selecting = false
                        chosen.clear()
                    }) { Text(stringResource(R.string.pages_bulk_inherited)) }
                    TextButton(onClick = { confirming = null }) { Text(stringResource(R.string.common_cancel)) }
                }
            }
        )
    }
}

private data class BulkRequest(val field: PageField, val value: String?)

/** What to change and to what: the field is chosen once, then the value. */
@Composable
private fun BulkEditDialog(
    onDismiss: () -> Unit,
    onApply: (PageField, String?, PageDefaults.BulkMode) -> Unit,
    /** Returns true when the change can go ahead without asking, false when the confirmation is up. */
    askFirst: (PageField, String?) -> Boolean
) {
    var field by remember { mutableStateOf(PageField.PAPER) }
    var value by remember { mutableStateOf<String?>(PaperStyle.RULED.key) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pages_bulk)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.pages_bulk_field), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        PageField.PAPER to R.string.page_paper,
                        PageField.BACKGROUND to R.string.page_background,
                        PageField.INK to R.string.page_text_colour,
                        PageField.SIZE to R.string.page_font_size,
                        PageField.FONT to R.string.page_lettering,
                        PageField.MARGIN_COLOR to R.string.settings_margin_color,
                        PageField.ALIGNMENT to R.string.settings_text_alignment,
                        PageField.LINE_SPACING to R.string.notes_line_spacing,
                        PageField.HEADING_SIZE to R.string.settings_heading_size,
                        PageField.ACCENT_COLOR to R.string.settings_accent_color
                    ).forEach { (option, label) ->
                        FilterChip(
                            selected = field == option,
                            onClick = {
                                field = option
                                value = when (option) {
                                    PageField.PAPER -> PaperStyle.RULED.key
                                    PageField.INK -> "auto"
                                    PageField.SIZE -> "16"
                                    PageField.FONT -> "sans"
                                    PageField.BACKGROUND -> null
                                    PageField.MARGIN_COLOR -> null
                                    PageField.BACKGROUND_IMAGE -> null
                                    PageField.ALIGNMENT -> "START"
                                    PageField.LINE_SPACING -> "1.5"
                                    PageField.HEADING_SIZE -> "1.0"
                                    PageField.ACCENT_COLOR -> null
                                }
                            },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.pages_bulk_value), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (field) {
                        PageField.PAPER -> PaperStyle.entries.forEach { paper ->
                            FilterChip(
                                selected = value == paper.key,
                                onClick = { value = paper.key },
                                label = { Text(paper.key) }
                            )
                        }
                        PageField.INK -> TextInk.entries.take(6).forEach { ink ->
                            FilterChip(
                                selected = value == ink.key,
                                onClick = { value = ink.key },
                                label = { Text(ink.key) }
                            )
                        }
                        PageField.SIZE -> listOf("14", "16", "18", "20", "24").forEach { size ->
                            FilterChip(
                                selected = value == size,
                                onClick = { value = size },
                                label = { Text(size) }
                            )
                        }
                        PageField.FONT -> listOf("sans", "serif", "mono").forEach { font ->
                            FilterChip(
                                selected = value == font,
                                onClick = { value = font },
                                label = { Text(font) }
                            )
                        }
                        PageField.ALIGNMENT -> listOf("START", "CENTER", "END", "JUSTIFY")
                            .forEach { align ->
                                FilterChip(
                                    selected = value == align,
                                    onClick = { value = align },
                                    label = { Text(align) }
                                )
                            }
                        PageField.LINE_SPACING ->
                            com.blife_os.bisto.core.NotesSettings
                                .lineSpacingChoices.forEach { spacing ->
                                    FilterChip(
                                        selected = value == spacing.toString(),
                                        onClick = { value = spacing.toString() },
                                        label = { Text(spacing.toString()) }
                                    )
                                }
                        PageField.HEADING_SIZE ->
                            com.blife_os.bisto.core.NotesSettings
                                .headingScaleChoices.forEach { scale ->
                                    FilterChip(
                                        selected = value == scale.toString(),
                                        onClick = { value = scale.toString() },
                                        label = { Text(scale.toString()) }
                                    )
                                }
                        PageField.BACKGROUND_IMAGE -> Unit
                        PageField.BACKGROUND, PageField.MARGIN_COLOR,
                        PageField.ACCENT_COLOR -> {
                            var hex by remember(field) { mutableStateOf("") }
                            androidx.compose.material3.OutlinedTextField(
                                value = hex,
                                onValueChange = { text ->
                                    hex = text
                                    com.blife_os.bisto.core.SheetTints.parseHex(text)?.let { value = text }
                                },
                                label = { Text(stringResource(R.string.page_background_hex)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (askFirst(field, value)) onApply(field, value, PageDefaults.BulkMode.ALL)
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
