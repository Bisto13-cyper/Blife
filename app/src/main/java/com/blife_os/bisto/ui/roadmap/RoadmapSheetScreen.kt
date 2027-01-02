package com.blife_os.bisto.ui.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import com.blife_os.bisto.data.entity.RoadmapSheetEntity
import com.blife_os.bisto.data.entity.RoadmapSheetRowEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import kotlinx.coroutines.flow.flowOf

/**
 * The sheet that belongs to one line of the roadmap.
 *
 * It is the roadmap's own small table: a title, columns, rows and cells, saved with the roadmap and
 * editable while the roadmap is in working mode. It is not a window onto the Sheets tab, and a
 * sheet made here never appears there.
 */
@Composable
fun RoadmapSheetScreen(
    item: RoadmapItemEntity,
    roadmapId: Long,
    viewModel: RoadmapViewModel,
    onBack: () -> Unit
) {
    var sheetId by remember(item.id) { mutableStateOf(item.sheetId) }
    androidx.compose.runtime.LaunchedEffect(item.id, item.sheetId) {
        if (sheetId == null || sheetId != item.sheetId) {
            viewModel.ensureSheet(item, roadmapId) { id -> sheetId = id }
        }
    }
    val sheet by (sheetId?.let { viewModel.observeSheet(it) } ?: flowOf(null))
        .collectAsStateWithLifecycle(null)
    val rows by (sheetId?.let { viewModel.observeSheetRows(it) } ?: flowOf(emptyList()))
        .collectAsStateWithLifecycle(emptyList())

    var newColumn by remember { mutableStateOf("") }
    // The table's own settings, in the table itself, not only in the global Sheets hub.
    var settingsOpen by remember { mutableStateOf(false) }
    var titleDraft by remember(sheet?.title) { mutableStateOf(sheet?.title.orEmpty()) }
    val columns = remember(sheet?.columnsJson) { SheetCodec.decodeStrings(sheet?.columnsJson) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BlifeTopBar(
                title = sheet?.title?.ifBlank { item.title } ?: item.title,
                subtitle = stringResource(R.string.roadmap_sheet_subtitle),
                onBack = onBack,
                extraActions = {
                    androidx.compose.material3.TextButton(onClick = { settingsOpen = true }) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.sheet_settings),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newColumn,
                        onValueChange = { newColumn = it },
                        label = { Text(stringResource(R.string.roadmap_sheet_column)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = sheet != null,
                        onClick = {
                            val name = newColumn.trim()
                            sheet?.let { viewModel.addSheetColumn(it, name.ifBlank { "${columns.size + 1}" }) }
                            newColumn = ""
                        }
                    ) { Text(stringResource(R.string.roadmap_sheet_add_column)) }
                }
            }
            items(rows, key = { it.id }) { row ->
                val cells = remember(row.cellsJson) { SheetCodec.decodeStrings(row.cellsJson) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(8.dp)
                ) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        val count = maxOf(cells.size, columns.size, 1)
                        for (index in 0 until count) {
                            OutlinedTextField(
                                value = cells.getOrNull(index).orEmpty(),
                                onValueChange = { value -> viewModel.setCell(row, index, value) },
                                label = {
                                    Text(columns.getOrNull(index)?.ifBlank { "${index + 1}" } ?: "${index + 1}")
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                modifier = Modifier
                                    .width(140.dp)
                                    .padding(end = 6.dp)
                            )
                        }
                    }
                    TextButton(onClick = { viewModel.deleteSheetRow(row) }) {
                        Text(
                            text = stringResource(R.string.roadmap_sheet_delete_row),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            item {
                TextButton(onClick = { sheetId?.let { viewModel.addSheetRow(it) } }) {
                    Text(stringResource(R.string.roadmap_sheet_add_row))
                }
            }
            item {
                Text(
                    text = stringResource(R.string.roadmap_sheet_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(24.dp))
            }
        }
    }

    if (settingsOpen && sheet != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text(stringResource(R.string.sheet_settings)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text(stringResource(R.string.memory_card_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.roadmap_sheet_own_settings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    sheet?.let { viewModel.setSheetTitle(it, titleDraft.trim()) }
                    settingsOpen = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { settingsOpen = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/**
 * A note line's own words: the roadmap's note, not a page of the Notes tab. It saves when he leaves
 * the page, and also on every pause, so a long thought is not lost by a stray back.
 */
@Composable
fun RoadmapNoteScreen(
    item: RoadmapItemEntity,
    viewModel: RoadmapViewModel,
    onBack: () -> Unit
) {
    var body by remember(item.id) { mutableStateOf(item.body) }
    val save = {
        viewModel.setNoteBody(item, body)
        onBack()
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BlifeTopBar(
                title = item.title.ifBlank { stringResource(R.string.roadmap_line_note) },
                subtitle = stringResource(R.string.roadmap_note_subtitle),
                onBack = save
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(stringResource(R.string.roadmap_note_body)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            TextButton(onClick = save, modifier = Modifier.padding(vertical = 8.dp)) {
                Text(stringResource(R.string.common_save))
            }
        }
    }
}

/** Keeps the compiler honest about the entity types this file reads. */
@Suppress("unused")
private fun sheetTypes(sheet: RoadmapSheetEntity, row: RoadmapSheetRowEntity) = sheet.id to row.id
