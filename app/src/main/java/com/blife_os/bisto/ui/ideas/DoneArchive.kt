package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blife_os.bisto.R
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.repository.toLike
import com.blife_os.bisto.ui.components.SettingsCardGroup
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNavRow
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection

/**
 * The Ideas Done archive (spec §4): completed ideas, kept with their
 * content, attachments and metadata — never auto-deleted, never mixed
 * into the active shelf/search/board. The same archive opens from the
 * Ideas interface's Done entry and from Ideas Settings; both show this
 * one list over the same data.
 *
 * Actions per idea: open/view, Restore (back to the status it was
 * completed from, intact), and Permanent Delete behind a confirmation.
 * Search covers title, body and tags, as on the shelf.
 */
@Composable
fun DoneArchiveDialog(
    ideas: List<IdeaEntity>,
    /** Live mention titles, so archive search matches @Title text. */
    mentionLabels: Map<String, String?> = emptyMap(),
    onOpen: (Long) -> Unit,
    onRestore: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<IdeaEntity?>(null) }
    val byId = remember(ideas) { ideas.associateBy { it.id } }
    val shown = remember(ideas, query, mentionLabels) {
        IdeaWorkflows.searchArchive(ideas.map { it.toLike() }, query) { ref ->
            mentionLabels[ref.toString()]
        }
            .mapNotNull { byId[it.id] }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(WindowInsets.displayCutout)
                            .union(WindowInsets.navigationBars)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.a11y_close)
                        )
                    }
                    Text(
                        text = stringResource(R.string.ideas_done_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    SettingsNote(stringResource(R.string.settings_ideas_done_body))
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.ideas_done_search)) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = stringResource(
                                    R.string.ideas_done_search
                                )
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(
                                            R.string.a11y_close
                                        )
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (shown.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 24.dp)
                    ) {
                        Text(
                            text = if (query.isBlank()) {
                                stringResource(R.string.ideas_done_empty)
                            } else {
                                stringResource(R.string.search_no_results)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout
                            .PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        items(items = shown, key = { "done-" + it.id }) { idea ->
                            ArchivedIdeaRow(
                                idea = idea,
                                onOpen = { onOpen(idea.id) },
                                onRestore = { onRestore(idea.id) },
                                onDelete = { deleting = idea }
                            )
                        }
                    }
                }
            }
        }
    }

    deleting?.let { idea ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.common_delete)) },
            text = {
                Text(
                    stringResource(
                        R.string.ideas_done_delete_body,
                        idea.title.ifBlank {
                            stringResource(R.string.ideas_untitled)
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    onDelete(idea.id)
                }) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ArchivedIdeaRow(
    idea: IdeaEntity,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = (if (idea.icon.isNotBlank()) idea.icon + " " else "") +
                    idea.title.ifBlank { stringResource(R.string.ideas_untitled) },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.size(3.dp))
            Text(
                text = listOfNotNull(
                    idea.completedAt?.let {
                        stringResource(
                            R.string.ideas_done_completed_on,
                            formatIdeaMoment(it)
                        )
                    },
                    stringResource(
                        R.string.ideas_done_created,
                        formatIdeaMoment(idea.createdAt)
                    )
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (idea.tags.isNotBlank()) {
                Text(
                    text = com.blife_os.bisto.core.Tags.parse(idea.tags)
                        .joinToString("  ") { "#$it" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        TextButton(onClick = onRestore) {
            Text(stringResource(R.string.ideas_done_restore))
        }
        TextButton(onClick = onDelete) {
            Text(
                stringResource(R.string.common_delete),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * The Ideas Settings category content: the Done archive entry, opening
 * the same archive as the Ideas interface's Done button.
 */
@Composable
fun IdeasDoneSettingsContent(
    archivedCount: Int,
    onOpenArchive: () -> Unit
) {
    SettingsSection(
        stringResource(R.string.settings_cat_ideas),
        stringResource(R.string.settings_ideas_done_body)
    ) {
        SettingsNavRow(
            title = stringResource(R.string.settings_ideas_done_archive),
            body = stringResource(R.string.ideas_done_open) + " · " + archivedCount,
            onClick = onOpenArchive
        )
    }
    Spacer(Modifier.size(8.dp))
    SettingsCardGroup {
        SettingsNote(stringResource(R.string.settings_ideas_done_body))
        SettingsDivider()
        SettingsNote(stringResource(R.string.ideas_done_empty))
    }
}
