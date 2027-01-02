package com.blife_os.bisto.ui.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.RoadmapMath
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.UriImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun dayLabel(millis: Long?): String {
    if (millis == null || millis == 0L) return "—"
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
}

/** The shelf of maps: each one shows its cover, its name, its tag and how far along it is. */
@Composable
fun RoadmapScreen(
    onBack: () -> Unit,
    onOpenRoadmap: (Long) -> Unit,
    viewModel: RoadmapViewModel = viewModel()
) {
    val roadmaps by viewModel.roadmaps.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    val blocksByMap = remember(blocks) { blocks.groupBy { it.roadmapId } }
    val itemsByBlock = remember(items) { items.groupBy { it.blockId } }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_roadmap),
                subtitle = stringResource(R.string.roadmap_subtitle),
                onBack = onBack,
                extraActions = {
                    androidx.compose.material3.TextButton(onClick = { importing = true }) {
                        Text(
                            text = stringResource(R.string.roadmap_blr_import),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.roadmap_add)) }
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
            if (roadmaps.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.roadmap_empty_title),
                        body = stringResource(R.string.roadmap_empty_body)
                    )
                }
            }
            items(items = roadmaps, key = { it.id }) { roadmap ->
                val mapBlocks = blocksByMap[roadmap.id].orEmpty()
                val percents = mapBlocks.map { block ->
                    RoadmapMath.blockPercent(
                        itemsByBlock[block.id].orEmpty().map { it.done to it.weight }
                    )
                }
                val overall = RoadmapMath.mapPercent(percents)
                val lastDone = mapBlocks.mapNotNull { it.lastDoneAt }.maxOrNull()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(18.dp))
                        // The roadmap's own outer colour follows it here too, so the list is not a
                        // page of identical white rows.
                        .background(
                            roadmap.outerColor?.let { Color(it).copy(alpha = 0.35f) }
                                ?: MaterialTheme.colorScheme.surface
                        )
                        .clickable { onOpenRoadmap(roadmap.id) }
                ) {
                    if (roadmap.coverUri != null) {
                        UriImage(
                            uri = roadmap.coverUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(130.dp)
                        )
                    }
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = roadmap.name,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = RoadmapMath.format(overall),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (roadmap.tag.isNotBlank()) {
                            Text(
                                text = roadmap.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.roadmap_last_done, dayLabel(lastDone)) +
                                " · " + stringResource(R.string.roadmap_last_edit, dayLabel(roadmap.updatedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.roadmap_add)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.roadmap_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.addRoadmap(name); adding = false }, enabled = name.isNotBlank()) {
                    Text(stringResource(R.string.common_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (importing) {
        RoadmapImportFlow(
            viewModel = viewModel,
            onImported = { id -> importing = false; onOpenRoadmap(id) },
            onDismiss = { importing = false }
        )
    }
}
