package com.blife_os.bisto.ui.roadmap

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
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
    val block = blocks.firstOrNull { it.id == blockId }
    val mine = remember(items, blockId) { items.filter { it.blockId == blockId } }
    val percent = RoadmapMath.blockPercent(mine.map { it.done to it.weight })
    var adding by remember { mutableStateOf(false) }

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
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.roadmap_item_add)) }
            )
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = item.done, onCheckedChange = { viewModel.toggleItem(item) })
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
                    IconButton(onClick = { viewModel.deleteItem(item) }) {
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

    if (adding) {
        var title by remember { mutableStateOf("") }
        var weight by remember { mutableStateOf("1") }
        var number by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.roadmap_item_add)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.memory_card_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        viewModel.addItem(
                            blockId,
                            title,
                            (SheetMath.parseNumber(weight) ?: 1.0).coerceAtLeast(0.1),
                            SheetMath.parseNumber(number)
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
