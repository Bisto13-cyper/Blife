package com.blife_os.bisto.ui.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.RoadmapMath
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.memory.ProgressBar

/** Inside a block: the lines of work, each with a weight, and the percentage they add up to. */
@Composable
fun RoadmapBlockScreen(
    blockId: Long,
    onBack: () -> Unit,
    viewModel: RoadmapViewModel = viewModel()
) {
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val roadmaps by viewModel.roadmaps.collectAsStateWithLifecycle()
    val block = blocks.firstOrNull { it.id == blockId }
    // Working mode is a property of the roadmap this level belongs to. This screen never read it,
    // which is why "add line" stayed visible in working mode - he raised it twice.
    val roadmap = roadmaps.firstOrNull { it.id == block?.roadmapId }
    // Working mode, or a Restricted roadmap: the lines answer, the structure does not change.
    val workMode = roadmap?.workMode == true || roadmap?.restricted == true
    val mine = remember(items, blockId) { items.filter { it.blockId == blockId } }
    val percent = RoadmapMath.blockPercent(mine.map { it.done to it.weight })
    var adding by remember { mutableStateOf(false) }
    var resultFor by remember { mutableStateOf<com.blife_os.bisto.data.entity.RoadmapItemEntity?>(null) }
    var sheetFor by remember { mutableStateOf<com.blife_os.bisto.data.entity.RoadmapItemEntity?>(null) }
    var noteFor by remember { mutableStateOf<com.blife_os.bisto.data.entity.RoadmapItemEntity?>(null) }
    var resultText by remember { mutableStateOf("") }

    sheetFor?.let { line ->
        RoadmapSheetScreen(
            item = line,
            roadmapId = block?.roadmapId ?: 0L,
            viewModel = viewModel,
            onBack = { sheetFor = null }
        )
        return
    }
    noteFor?.let { line ->
        RoadmapNoteScreen(item = line, viewModel = viewModel, onBack = { noteFor = null })
        return
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = block?.title ?: stringResource(R.string.side_roadmap),
                subtitle = RoadmapMath.format(percent),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            // In working mode there are no additions at all: the button is not there to press.
            if (!workMode) {
                ExtendedFloatingActionButton(
                    onClick = { adding = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.roadmap_item_add)) }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    if (block?.description?.isNotBlank() == true) {
                        Text(
                            text = block.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    ProgressBar(percent = percent)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.roadmap_block_lines, mine.count { it.done }, mine.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (mine.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.roadmap_items_empty),
                        body = stringResource(R.string.roadmap_items_empty_body)
                    )
                }
            }
            items(items = mine, key = { it.id }) { item ->
                val itemKind = com.blife_os.bisto.core.ItemKind.entries
                    .firstOrNull { it.name == item.kind } ?: com.blife_os.bisto.core.ItemKind.TODO
                // A sheet is a table and a note is a page: they are drawn as what they are, not as
                // another row in the list, so he can see at a glance what is inside the step.
                if (itemKind == com.blife_os.bisto.core.ItemKind.SHEET) {
                    RoadmapSheetCard(
                        item = item,
                        viewModel = viewModel,
                        onOpen = { sheetFor = item },
                        onTogglePin = {
                            if (item.xPercent >= 0.0) viewModel.pinItem(item, -1.0, -1.0)
                            else viewModel.pinItem(item, 0.12, 0.18)
                        }
                    )
                    return@items
                }
                if (itemKind == com.blife_os.bisto.core.ItemKind.NOTE) {
                    RoadmapNoteCard(
                        item = item,
                        onOpen = { noteFor = item },
                        onTogglePin = {
                            if (item.xPercent >= 0.0) viewModel.pinItem(item, -1.0, -1.0)
                            else viewModel.pinItem(item, 0.12, 0.18)
                        }
                    )
                    return@items
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lineKind = com.blife_os.bisto.core.ItemKind.entries
                        .firstOrNull { it.name == item.kind } ?: com.blife_os.bisto.core.ItemKind.TODO
                    when (lineKind) {
                        com.blife_os.bisto.core.ItemKind.TODO ->
                            Checkbox(checked = item.done, onCheckedChange = { viewModel.toggleItem(item) })
                        com.blife_os.bisto.core.ItemKind.COUNTER -> Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.TextButton(onClick = { viewModel.moveCounter(item, -1.0) }) {
                                Text("\u2212")
                            }
                            Text(
                                text = if (item.target > 0.0)
                                    "${SheetMath.formatNumber(item.current)}/${SheetMath.formatNumber(item.target)}"
                                else SheetMath.formatNumber(item.current),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (item.target > 0.0 && item.current >= item.target)
                                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            androidx.compose.material3.TextButton(onClick = { viewModel.moveCounter(item, 1.0) }) {
                                Text("+")
                            }
                        }
                        com.blife_os.bisto.core.ItemKind.REQUIRED -> {
                            if (item.confirmed) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.padding(horizontal = 10.dp).size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                androidx.compose.material3.TextButton(onClick = { viewModel.confirmRequired(item) }) {
                                    Text(stringResource(R.string.roadmap_line_confirm), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        com.blife_os.bisto.core.ItemKind.SHEET ->
                            androidx.compose.material3.TextButton(onClick = { sheetFor = item }) {
                                Text(
                                    text = stringResource(R.string.roadmap_line_open_sheet),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        com.blife_os.bisto.core.ItemKind.NOTE ->
                            androidx.compose.material3.TextButton(onClick = { noteFor = item }) {
                                Text(
                                    text = if (item.body.isBlank()) stringResource(R.string.roadmap_line_write_note)
                                    else stringResource(R.string.roadmap_line_open_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.body.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.primary
                                )
                            }
                        com.blife_os.bisto.core.ItemKind.PHOTO -> {
                            val context = androidx.compose.ui.platform.LocalContext.current
                            val pick = com.blife_os.bisto.ui.components.rememberImagePicker { uri ->
                                val stored = com.blife_os.bisto.ui.notes.NoteImages.copyInto(
                                    context,
                                    android.net.Uri.parse(uri)
                                )
                                if (stored != null) viewModel.setPicture(item, stored)
                            }
                            val file = item.imageUri?.let {
                                com.blife_os.bisto.ui.notes.NoteImages.resolve(context, it)
                            }
                            if (file != null) {
                                com.blife_os.bisto.ui.components.UriImage(
                                    uri = android.net.Uri.fromFile(file).toString(),
                                    contentDescription = item.title,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                androidx.compose.material3.TextButton(onClick = { pick() }) {
                                    Text(
                                        text = stringResource(R.string.roadmap_line_pick_picture),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        com.blife_os.bisto.core.ItemKind.REQUIRED_RESULT ->
                            androidx.compose.material3.TextButton(onClick = {
                                resultText = item.resultValue?.let { SheetMath.formatNumber(it) } ?: ""
                                resultFor = item
                            }) {
                                Text(
                                    text = item.resultValue?.let { SheetMath.formatNumber(it) }
                                        ?: stringResource(R.string.roadmap_line_record),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.resultValue != null) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        com.blife_os.bisto.core.ItemKind.PERCENT -> Text(
                            text = "${Math.round(item.percent ?: 0.0)}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                        else -> Text(
                            text = "\u2022",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        val bits = buildList {
                            if (item.weight != 1.0) add(stringResource(R.string.roadmap_item_weight, SheetMath.formatNumber(item.weight)))
                            if (item.numberValue != null) add(stringResource(R.string.roadmap_item_number, SheetMath.formatNumber(item.numberValue)))
                        }
                        if (bits.isNotEmpty()) {
                            Text(
                                text = bits.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!workMode) IconButton(onClick = { viewModel.deleteItem(item) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    val editing = resultFor
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { resultFor = null },
            title = { Text(editing.title.ifBlank { stringResource(R.string.roadmap_line_result) }) },
            text = {
                OutlinedTextField(
                    value = resultText,
                    onValueChange = { resultText = it },
                    label = { Text(stringResource(R.string.roadmap_line_result)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.recordResult(editing, SheetMath.parseNumber(resultText))
                    resultFor = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { resultFor = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (adding) {
        var title by remember { mutableStateOf("") }
        var weight by remember { mutableStateOf("1") }
        var number by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf(com.blife_os.bisto.core.ItemKind.TODO) }
        var target by remember { mutableStateOf("") }
        var result by remember { mutableStateOf("") }
        var inContainer by remember { mutableStateOf<Long?>(null) }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.roadmap_item_add)) },
            text = {
                Column {
                    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                        com.blife_os.bisto.core.ItemKind.entries.forEach { option ->
                            androidx.compose.material3.FilterChip(
                                selected = kind == option,
                                onClick = { kind = option },
                                label = { Text(lineKindLabel(option), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.memory_card_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    when (kind) {
                        com.blife_os.bisto.core.ItemKind.COUNTER -> {
                            Spacer(Modifier.size(8.dp))
                            OutlinedTextField(
                                value = target,
                                onValueChange = { target = it },
                                label = { Text(stringResource(R.string.roadmap_line_target)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        com.blife_os.bisto.core.ItemKind.REQUIRED_RESULT -> {
                            Spacer(Modifier.size(8.dp))
                            OutlinedTextField(
                                value = result,
                                onValueChange = { result = it },
                                label = { Text(stringResource(R.string.roadmap_line_result)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> Unit
                    }
                    val containers = mine.filter { it.kind == com.blife_os.bisto.core.ItemKind.CONTAINER.name }
                    if (containers.isNotEmpty() && kind != com.blife_os.bisto.core.ItemKind.CONTAINER) {
                        Text(
                            text = stringResource(R.string.roadmap_line_inside).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                            androidx.compose.material3.FilterChip(
                                selected = inContainer == null,
                                onClick = { inContainer = null },
                                label = { Text(stringResource(R.string.roadmap_line_loose), maxLines = 1, softWrap = false) }
                            )
                            containers.forEach { container ->
                                androidx.compose.material3.FilterChip(
                                    selected = inContainer == container.id,
                                    onClick = { inContainer = container.id },
                                    label = { Text(container.title.ifBlank { "?" }, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    Row {
                        OutlinedTextField(
                            value = weight,
                            onValueChange = { weight = it },
                            label = { Text(stringResource(R.string.roadmap_item_weight_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                        OutlinedTextField(
                            value = number,
                            onValueChange = { number = it },
                            label = { Text(stringResource(R.string.roadmap_item_number_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addLine(
                            blockId = blockId,
                            title = title,
                            kind = kind,
                            weight = (SheetMath.parseNumber(weight) ?: 1.0).coerceAtLeast(0.1),
                            number = SheetMath.parseNumber(number),
                            target = SheetMath.parseNumber(target) ?: 0.0,
                            result = SheetMath.parseNumber(result),
                            parentItemId = inContainer
                        )
                        adding = false
                    },
                    enabled = title.isNotBlank()
                ) { Text(stringResource(R.string.common_add)) }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/** What each kind of line is called where he picks it. */
@androidx.compose.runtime.Composable
private fun lineKindLabel(kind: com.blife_os.bisto.core.ItemKind): String = androidx.compose.ui.res.stringResource(
    when (kind) {
        com.blife_os.bisto.core.ItemKind.TEXT -> R.string.roadmap_line_text
        com.blife_os.bisto.core.ItemKind.TODO -> R.string.roadmap_line_todo
        com.blife_os.bisto.core.ItemKind.REQUIRED -> R.string.roadmap_line_required
        com.blife_os.bisto.core.ItemKind.COUNTER -> R.string.roadmap_line_counter
        com.blife_os.bisto.core.ItemKind.PERCENT -> R.string.roadmap_line_percent
        com.blife_os.bisto.core.ItemKind.SHEET -> R.string.roadmap_line_sheet
        com.blife_os.bisto.core.ItemKind.PHOTO -> R.string.roadmap_line_photo
        com.blife_os.bisto.core.ItemKind.REQUIRED_RESULT -> R.string.roadmap_line_result
        com.blife_os.bisto.core.ItemKind.CONTAINER -> R.string.roadmap_line_container
        com.blife_os.bisto.core.ItemKind.NOTE -> R.string.roadmap_line_note
    }
)

/**
 * The table inside a step, drawn as a table: its columns, its rows and the lines between them. The
 * same data the sheet screen edits, so what he sees here is what is in the sheet.
 */
/** How many rows the card shows before it says how many are left. */
private const val SHEET_CARD_ROWS = 8

@Composable
private fun RoadmapSheetCard(
    item: com.blife_os.bisto.data.entity.RoadmapItemEntity,
    viewModel: RoadmapViewModel,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit
) {
    val sheetId = item.sheetId
    val sheet by (sheetId?.let { viewModel.observeSheet(it) } ?: kotlinx.coroutines.flow.flowOf(null))
        .collectAsStateWithLifecycle(null)
    val rows by (sheetId?.let { viewModel.observeSheetRows(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList()))
        .collectAsStateWithLifecycle(emptyList())
    val columns = remember(sheet?.columnsJson) {
        com.blife_os.bisto.core.SheetCodec.decodeStrings(sheet?.columnsJson)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.roadmap_line_sheet),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (rows.size > SHEET_CARD_ROWS) {
                Text(
                    text = stringResource(R.string.roadmap_sheet_more_rows, rows.size - SHEET_CARD_ROWS),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onTogglePin) {
                Text(
                    text = stringResource(
                        if (item.xPercent >= 0.0) R.string.roadmap_unpin_from_map
                        else R.string.roadmap_pin_to_map
                    ),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            TextButton(onClick = onOpen) {
                Text(stringResource(R.string.roadmap_line_open_sheet), style = MaterialTheme.typography.labelSmall)
            }
        }
        val shown = rows.take(SHEET_CARD_ROWS)
        if (shown.isEmpty() || columns.isEmpty()) {
            Text(
                text = stringResource(R.string.roadmap_sheet_empty_grid),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        } else {
            // The header line, then one line per row, drawn with real dividers.
            // Each column is as wide as the longest thing written in it, so a sheet keeps its own
            // proportions instead of every column being the same slice of the card.
            val widths = remember(columns, shown) {
                columns.indices.map { index ->
                    val longest = (listOf(columns.getOrNull(index).orEmpty()) +
                        shown.map { row ->
                            com.blife_os.bisto.core.SheetCodec.decodeStrings(row.cellsJson).getOrNull(index).orEmpty()
                        }).maxOfOrNull { it.length } ?: 0
                    (longest.coerceIn(3, 18)).toFloat()
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                columns.forEachIndexed { index, column ->
                    Text(
                        text = column.ifBlank { "\u00A0" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(widths.getOrElse(index) { 3f })
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
            }
            HorizontalDivider()
            shown.forEach { row ->
                val cells = remember(row.cellsJson) {
                    com.blife_os.bisto.core.SheetCodec.decodeStrings(row.cellsJson)
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    columns.forEachIndexed { index, _ ->
                        Text(
                            text = cells.getOrNull(index).orEmpty().ifBlank { "\u00A0" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(widths.getOrElse(index) { 3f })
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

/** A note inside a step, drawn as a page: its own title, its own text, on paper. */
@Composable
private fun RoadmapNoteCard(
    item: com.blife_os.bisto.data.entity.RoadmapItemEntity,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
            .clickable { onOpen() }
            .padding(14.dp)
    ) {
        Text(
            text = item.title.ifBlank { stringResource(R.string.roadmap_line_note) },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = item.body.ifBlank { stringResource(R.string.roadmap_note_empty_page) },
            style = MaterialTheme.typography.bodySmall,
            color = if (item.body.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 14,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.size(8.dp))
        Row {
            TextButton(onClick = onOpen) {
                Text(
                    text = if (item.body.isBlank()) stringResource(R.string.roadmap_line_write_note)
                    else stringResource(R.string.roadmap_line_open_note),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            TextButton(onClick = onTogglePin) {
                Text(
                    text = stringResource(
                        if (item.xPercent >= 0.0) R.string.roadmap_unpin_from_map
                        else R.string.roadmap_pin_to_map
                    ),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
