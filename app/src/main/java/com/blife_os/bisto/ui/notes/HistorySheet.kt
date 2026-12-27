package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.HistoryCore
import com.blife_os.bisto.data.entity.HistoryVersionEntity
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Human size for history accounting, shared by the sheet and Settings. */
@Composable
fun historySizeText(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> stringResource(
        R.string.history_mb, (bytes / (1024 * 1024)).toInt().coerceAtLeast(1)
    )
    bytes >= 1024 -> stringResource(
        R.string.history_kb, (bytes / 1024).toInt().coerceAtLeast(1)
    )
    else -> stringResource(R.string.history_bytes, bytes.toInt())
}

/**
 * Per-document version history (Phase 8): list, save now, pin, compare
 * with current, restore (safety version first), delete. Shared by Notes
 * and Ideas through the base ViewModel, like the editor itself.
 */
@Composable
fun HistorySheetContent(
    viewModel: DocumentTabViewModel,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("") }
    var restoring by remember { mutableStateOf<HistoryVersionEntity?>(null) }
    var deleting by remember { mutableStateOf<HistoryVersionEntity?>(null) }
    var comparison by remember { mutableStateOf<HistoryCore.Comparison?>(null) }
    var comparing by remember { mutableStateOf(false) }

    val savedText = stringResource(R.string.history_saved)
    val unchangedText = stringResource(R.string.history_unchanged)
    val restoredText = stringResource(R.string.history_restored)
    val restoreFailedText = stringResource(R.string.history_restore_failed)
    var pendingMissingRefs by remember { mutableStateOf(0) }
    val missingRefsText = if (pendingMissingRefs > 0) {
        stringResource(R.string.history_missing_refs, pendingMissingRefs)
    } else {
        ""
    }
    LaunchedEffect(pendingMissingRefs) {
        if (pendingMissingRefs > 0 && missingRefsText.isNotEmpty()) {
            onMessage(restoredText + " " + missingRefsText)
            pendingMissingRefs = 0
        }
    }

    LaunchedEffect(Unit) { viewModel.refreshVersions() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .heightIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            stringResource(R.string.history_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.history_label_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                viewModel.saveVersionNow(label.trim()) { saved ->
                    onMessage(if (saved) savedText else unchangedText)
                    if (saved) label = ""
                }
            }) { Text(stringResource(R.string.history_save_version)) }
        }
        Spacer(Modifier.height(8.dp))
        if (versions.isEmpty()) {
            Text(
                stringResource(R.string.history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        versions.forEach { version ->
            VersionRow(
                version = version,
                onPin = { viewModel.setVersionPinned(version.id, !version.pinned) },
                onCompare = {
                    comparing = true
                    scope.launch {
                        comparison = viewModel.compareVersionWithCurrent(version.id)
                        comparing = false
                    }
                },
                onRestore = { restoring = version },
                onDelete = { deleting = version }
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text(stringResource(R.string.common_done)) }
        }
    }

    restoring?.let { version ->
        AlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text(stringResource(R.string.history_restore_title)) },
            text = { Text(stringResource(R.string.history_restore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    restoring = null
                    viewModel.restoreVersion(version.id) { result ->
                        when {
                            result == null -> onMessage(restoreFailedText)
                            result.missingReferences.isNotEmpty() ->
                                pendingMissingRefs = result.missingReferences.size
                            else -> onMessage(restoredText)
                        }
                        if (result != null) onClose()
                    }
                }) { Text(stringResource(R.string.history_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { restoring = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    deleting?.let { version ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.history_delete_version)) },
            text = {
                Text(
                    stringResource(
                        if (version.pinned) R.string.history_delete_pinned_body
                        else R.string.history_delete_version_body
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    viewModel.deleteVersion(version.id)
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (comparing || comparison != null) {
        AlertDialog(
            onDismissRequest = { comparison = null; comparing = false },
            title = { Text(stringResource(R.string.history_compare_title)) },
            text = {
                val result = comparison
                Column(
                    Modifier
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when {
                        result == null -> Text("…")
                        result.identical -> Text(stringResource(R.string.history_identical))
                        else -> {
                            if (result.titleBefore != result.titleAfter) {
                                Text(
                                    "${result.titleBefore} → ${result.titleAfter}",
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            result.changes.forEach { change ->
                                Text(
                                    stringResource(
                                        when (change.kind) {
                                            HistoryCore.ChangeKind.ADDED -> R.string.history_added
                                            HistoryCore.ChangeKind.REMOVED -> R.string.history_removed
                                            HistoryCore.ChangeKind.CHANGED -> R.string.history_changed
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val shown = when (change.kind) {
                                    HistoryCore.ChangeKind.ADDED -> change.after
                                    HistoryCore.ChangeKind.REMOVED -> change.before
                                    HistoryCore.ChangeKind.CHANGED -> {
                                        val before = change.before
                                        val after = change.after
                                        if (before != null && after != null) {
                                            val (removed, added) =
                                                HistoryCore.lineDiff(before, after)
                                            (removed.map { "− $it" } + added.map { "+ $it" })
                                                .joinToString("\n")
                                                .ifBlank { after }
                                        } else {
                                            after ?: before
                                        }
                                    }
                                }
                                Text(
                                    shown?.take(600)
                                        ?: stringResource(R.string.history_block_missing),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { comparison = null; comparing = false }) {
                    Text(stringResource(R.string.common_done))
                }
            }
        )
    }
}

@Composable
private fun VersionRow(
    version: HistoryVersionEntity,
    onPin: () -> Unit,
    onCompare: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val whenText = remember(version.createdAt) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(version.createdAt))
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    version.label.ifBlank { whenText },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (version.pinned) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    listOfNotNull(
                        if (version.label.isNotBlank()) whenText else null,
                        historySizeText(version.sizeBytes),
                        if (version.pinned) stringResource(R.string.history_pinned) else null
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row {
            TextButton(onClick = onPin) {
                Text(
                    stringResource(
                        if (version.pinned) R.string.history_unpin else R.string.history_pin
                    )
                )
            }
            TextButton(onClick = onCompare) {
                Text(stringResource(R.string.history_compare))
            }
            TextButton(onClick = onRestore) {
                Text(stringResource(R.string.history_restore))
            }
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.common_delete))
            }
        }
    }
}
