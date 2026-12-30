package com.blife_os.bisto.ui.sheets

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SheetHistory
import com.blife_os.bisto.data.entity.HistoryVersionEntity
import com.blife_os.bisto.data.history.HistoryRepository
import com.blife_os.bisto.ui.notes.historySizeText
import java.text.DateFormat
import java.util.Date

/**
 * Per-sheet version history, the Sheets counterpart of the Notes/Ideas
 * history sheet: save now (with a label), pin, compare with current,
 * restore (the current sheet is saved as a version first), delete.
 * Versions share the documents' store and retention policy.
 */
@Composable
fun SheetHistorySheetContent(
    viewModel: SheetEditorViewModel,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    var label by remember { mutableStateOf("") }
    var restoring by remember { mutableStateOf<HistoryVersionEntity?>(null) }
    var deleting by remember { mutableStateOf<HistoryVersionEntity?>(null) }
    var comparison by remember {
        mutableStateOf<SheetHistory.SheetCompare?>(null)
    }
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
    ) {
        Text(
            text = stringResource(R.string.history_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.history_label_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                viewModel.saveVersion(label) { result ->
                    label = ""
                    onMessage(
                        when (result) {
                            is HistoryRepository.CaptureResult.Saved ->
                                savedText
                            HistoryRepository.CaptureResult.Unchanged ->
                                unchangedText
                            else -> restoreFailedText
                        }
                    )
                }
            }) {
                Text(stringResource(R.string.history_save_version))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (versions.isEmpty()) {
            Text(
                text = stringResource(R.string.sheet_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                versions.forEach { version ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = version.label.ifBlank {
                                    DateFormat.getDateTimeInstance(
                                        DateFormat.MEDIUM, DateFormat.SHORT
                                    ).format(Date(version.createdAt))
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = DateFormat.getDateTimeInstance(
                                    DateFormat.MEDIUM, DateFormat.SHORT
                                ).format(Date(version.createdAt)) +
                                    " · " + historySizeText(version.sizeBytes) +
                                    if (version.pinned) {
                                        " · " + stringResource(
                                            R.string.history_pinned
                                        )
                                    } else {
                                        ""
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            viewModel.setVersionPinned(
                                version.id, !version.pinned
                            )
                        }) {
                            Text(
                                stringResource(
                                    if (version.pinned) {
                                        R.string.history_unpin
                                    } else {
                                        R.string.history_pin
                                    }
                                )
                            )
                        }
                    }
                    Row {
                        TextButton(onClick = {
                            comparing = true
                            viewModel.compareVersion(version.id) { result ->
                                comparison = result
                                comparing = false
                            }
                        }) {
                            Text(stringResource(R.string.history_compare))
                        }
                        TextButton(onClick = { restoring = version }) {
                            Text(stringResource(R.string.history_restore))
                        }
                        TextButton(onClick = { deleting = version }) {
                            Text(
                                stringResource(R.string.history_delete_version)
                            )
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) {
                Text(stringResource(R.string.common_done))
            }
        }
    }

    restoring?.let { version ->
        AlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text(stringResource(R.string.history_restore_title)) },
            text = {
                Text(stringResource(R.string.sheet_history_restore_body))
            },
            confirmButton = {
                TextButton(onClick = {
                    restoring = null
                    viewModel.restoreVersion(version.id) { result ->
                        if (result == null) {
                            onMessage(restoreFailedText)
                        } else if (result.missingReferences.isNotEmpty()) {
                            pendingMissingRefs =
                                result.missingReferences.size
                        } else {
                            onMessage(restoredText)
                        }
                    }
                }) {
                    Text(stringResource(R.string.history_restore))
                }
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
                        if (version.pinned) {
                            R.string.history_delete_pinned_body
                        } else {
                            R.string.history_delete_version_body
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    viewModel.deleteVersion(version.id)
                }) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    comparison?.let { compare ->
        val identical = !compare.titleChanged && !compare.columnsChanged &&
            compare.rowsAdded == 0 && compare.rowsRemoved == 0 &&
            compare.rowsChanged == 0
        AlertDialog(
            onDismissRequest = { comparison = null },
            title = { Text(stringResource(R.string.history_compare_title)) },
            text = {
                Column {
                    if (identical) {
                        Text(stringResource(R.string.sheet_history_identical))
                    } else {
                        Text(
                            stringResource(
                                R.string.sheet_history_compare_summary,
                                compare.rowsBefore, compare.rowsNow,
                                compare.rowsAdded, compare.rowsRemoved,
                                compare.rowsChanged
                            )
                        )
                        if (compare.titleChanged) {
                            Text(
                                stringResource(
                                    R.string.sheet_history_title_changed
                                )
                            )
                        }
                        if (compare.columnsChanged) {
                            Text(
                                stringResource(
                                    R.string.sheet_history_columns_changed
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { comparison = null }) {
                    Text(stringResource(R.string.common_done))
                }
            }
        )
    }
    if (comparing) {
        // The compare read is a local blob lookup; no spinner needed,
        // the dialog appears when it returns.
    }
}
