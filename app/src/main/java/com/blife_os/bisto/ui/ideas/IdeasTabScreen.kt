package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.ui.components.EmptyState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** The Ideas tab: a shelf of written ideas, each one opening into the notebook editor. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun IdeasTabScreen(
    onOpenIdea: (Long) -> Unit,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val ideas by viewModel.ideas.collectAsStateWithLifecycle()

    var selecting by remember { mutableStateOf(false) }
    val chosen = remember { mutableStateListOf<Long>() }
    var tagging by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    val bar by viewModel.bar.collectAsStateWithLifecycle()
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL

    fun toggle(id: Long) {
        if (chosen.contains(id)) chosen.remove(id) else chosen.add(id)
        if (chosen.isEmpty()) selecting = false
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (selecting) {
                com.blife_os.bisto.ui.components.SelectionBar(
                    count = chosen.size,
                    onTag = { tagging = true },
                    onDelete = { confirmingDelete = true },
                    onCancel = { selecting = false; chosen.clear() }
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.create(onCreated = onOpenIdea) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.ideas_new)) }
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
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ideas_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { styling = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.tab_style_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.ideas_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ideas.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.ideas_empty),
                        body = stringResource(R.string.ideas_empty_body)
                    )
                }
            }
            items(items = ideas, key = { it.id }) { idea ->
                IdeaCard(
                    idea = idea,
                    selecting = selecting,
                    selected = chosen.contains(idea.id),
                    onClick = {
                        if (selecting) toggle(idea.id) else onOpenIdea(idea.id)
                    },
                    onLongClick = {
                        selecting = true
                        if (!chosen.contains(idea.id)) chosen.add(idea.id)
                    }
                )
            }
        }
    }

    if (tagging) {
        com.blife_os.bisto.ui.components.TagDialog(
            onTag = { tag -> viewModel.tagMany(chosen.toList(), tag); selecting = false; chosen.clear() },
            onDismiss = { tagging = false }
        )
    }
    if (confirmingDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.selection_delete_title)) },
            text = { Text(stringResource(R.string.selection_delete_body, chosen.size)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.deleteMany(chosen.toList())
                    confirmingDelete = false
                    selecting = false
                    chosen.clear()
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (styling) {
        ModalBottomSheet(
            onDismissRequest = { styling = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            com.blife_os.bisto.ui.settings.TabStyleSheetContent(
                style = pageStyle,
                ground = ground,
                bar = bar,
                onUpdateStyle = { block -> viewModel.updatePage(block) },
                onToggleAction = { action ->
                    viewModel.setBar(com.blife_os.bisto.core.EditorToolbarModel.toggle(bar, action))
                }
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun IdeaCard(
    idea: IdeaEntity,
    selecting: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surface
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
            }
            Text(
                text = idea.title.ifBlank { stringResource(R.string.ideas_untitled) },
            style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (idea.tags.isNotBlank()) {
            Spacer(Modifier.size(4.dp))
            Text(
                text = com.blife_os.bisto.core.Tags.parse(idea.tags).joinToString("  ") { "#$it" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val preview = idea.notes.lines().firstOrNull { it.isNotBlank() }
        if (preview != null) {
            Spacer(Modifier.size(4.dp))
            Text(
                text = ListFormat.stripMarker(preview).ifBlank { preview },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val lineCount = idea.notes.lines().count { it.isNotBlank() }
        if (lineCount > 0) {
            Spacer(Modifier.size(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.ideas_lines, lineCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
