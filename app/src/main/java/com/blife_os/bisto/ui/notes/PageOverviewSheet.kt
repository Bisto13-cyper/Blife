package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageField
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.data.entity.NotePageEntity

/**
 * The pages of the open note, seen from outside: tap one to go to it, hold one to start selecting,
 * and change several at once. Nothing here rewrites a page that chose its own look without asking
 * first.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PageOverviewContent(
    pages: List<NotePageEntity>,
    currentIndex: Int,
    onOpen: (Int) -> Unit,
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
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
            }
        }
        Text(
            text = stringResource(R.string.pages_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(8.dp))

        pages.forEachIndexed { index, page ->
            val selected = page.id in chosen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    )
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
                            selecting = true
                            if (!selected) chosen.add(page.id)
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        text = stringResource(R.string.page_number, index + 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index == currentIndex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = page.text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
                            .ifBlank { stringResource(R.string.page_empty) },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (page.paper != null || page.background != null || page.ink != null ||
                    page.fontSp != null || page.font != null
                ) {
                    Text(
                        text = stringResource(R.string.page_overridden),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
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
