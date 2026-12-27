package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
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

/**
 * The page selector behind the top-bar pill: every page of the open document, by number
 * and title, with the current page marked. Tap a page to go straight to it, type a number
 * in "Go to Page" to jump, add a page, or manage one page — rename, duplicate, move,
 * delete — from its overflow menu or by holding it. Selecting several pages to change
 * their look together is still here, behind the explicit Select button, so a long press
 * always means "this page's actions". Nothing here rewrites a page that chose its own
 * look without asking first.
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
    val untitled = stringResource(R.string.page_untitled)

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
                TextButton(onClick = { bulkOpen = true }, enabled = chosen.isNotEmpty()) {
                    Text(stringResource(R.string.pages_bulk))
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
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
        ) {
            itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                val selected = page.id in chosen
                val isCurrent = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                selected -> MaterialTheme.colorScheme.primaryContainer
                                isCurrent -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                        )
                        .semantics { this.selected = isCurrent }
                        .combinedClickable(
                            onClick = {
                                if (selecting) {
                                    if (selected) chosen.remove(page.id) else chosen.add(page.id)
                                    if (chosen.isEmpty()) selecting = false
                                } else {
                                    onOpen(index)
                                }
                            },
                            onLongClick = {
                                if (selecting) {
                                    if (selected) chosen.remove(page.id) else chosen.add(page.id)
                                } else {
                                    menuFor = page.id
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
                            text = PageOrder.displayTitle(page.title, untitled),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.page_number, index + 1) + " · " +
                                page.text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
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

    // Rename: explicit Save/Cancel; blank saves as untitled again.
    renamingId?.let { pageId ->
        val page = pages.firstOrNull { it.id == pageId }
        if (page != null) {
            var draft by remember(pageId) { mutableStateOf(page.title) }
            AlertDialog(
                onDismissRequest = { renamingId = null },
                title = { Text(stringResource(R.string.page_rename)) },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text(stringResource(R.string.page_title_label)) },
                        placeholder = { Text(untitled) },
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
                            PageOrder.displayTitle(page.title, untitled),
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
                        PageField.FONT to R.string.page_lettering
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
                        PageField.BACKGROUND -> {
                            var hex by remember { mutableStateOf("") }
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
