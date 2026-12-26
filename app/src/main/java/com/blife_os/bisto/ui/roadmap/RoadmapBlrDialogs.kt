package com.blife_os.bisto.ui.roadmap

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Blr
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.ui.notes.NoteImages

/**
 * Exporting a roadmap as a `.blr` file.
 *
 * He chooses whether the file carries his progress or only the blueprint, and every picture the
 * roadmap shows is carried inside the file. If a picture cannot be read, the export says so before
 * finishing rather than writing a file that arrives with empty squares.
 */
@Composable
fun RoadmapExportDialog(
    roadmap: RoadmapEntity,
    viewModel: RoadmapViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var withProgress by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var missing by remember { mutableStateOf<List<String>>(emptyList()) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }

    val saver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pending
        if (uri != null && bytes != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }.isSuccess
            if (!written) problem = context.getString(R.string.roadmap_blr_write_failed)
        }
        pending = null
        if (problem == null) onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.roadmap_blr_export)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.roadmap_blr_include_progress),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = withProgress, onCheckedChange = { withProgress = it })
                }
                Text(
                    text = stringResource(
                        if (withProgress) R.string.roadmap_blr_with_progress_hint
                        else R.string.roadmap_blr_blueprint_hint
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.roadmap_blr_carries_pictures),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                missing.takeIf { it.isNotEmpty() }?.let { names ->
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.roadmap_blr_missing, names.joinToString(", ")),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                problem?.let { message ->
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    problem = null
                    viewModel.exportBlr(
                        roadmap = roadmap,
                        withProgress = withProgress,
                        readAsset = { stored -> NoteImages.read(context, stored) },
                        onReady = { bytes, notFound ->
                            busy = false
                            missing = notFound
                            pending = bytes
                            saver.launch(safeFileName(roadmap.name) + ".blr")
                        },
                        onFailed = { message ->
                            busy = false
                            problem = message
                        }
                    )
                }
            ) {
                Text(
                    stringResource(
                        if (busy) R.string.roadmap_blr_working else R.string.roadmap_blr_export
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/** A name a file system will accept, from a name he typed. */
private fun safeFileName(name: String): String {
    val cleaned = name.trim().map { if (it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ') it else '_' }
    val text = String(cleaned.toCharArray()).trim().replace(' ', '-')
    return text.ifBlank { "roadmap" }.take(48)
}

/**
 * Importing a `.blr` file.
 *
 * The file is checked before anything is written: the magic bytes, the version, the checksum. Then
 * a preview shows what is inside, and he chooses how to use it - Editable, as if he had built it
 * himself, or Restricted, where he can work the roadmap but not change its design.
 */
@Composable
fun RoadmapImportFlow(
    viewModel: RoadmapViewModel,
    onImported: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var file by remember { mutableStateOf<Blr.File?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null) {
            problem = context.getString(R.string.roadmap_blr_read_failed)
            return@rememberLauncherForActivityResult
        }
        val result = Blr.decode(bytes)
        val decoded = result.file
        if (decoded == null) {
            problem = context.getString(
                R.string.roadmap_blr_bad_file,
                result.error?.message ?: context.getString(R.string.roadmap_blr_bad_unknown)
            )
        } else {
            file = decoded
        }
    }

    // The picker opens as soon as the flow starts: choosing the file is the first step.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (file == null && problem == null) {
            runCatching { picker.launch(arrayOf("*/*")) }
        }
    }

    val chosen = file
    if (chosen == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.roadmap_blr_import)) },
            text = {
                Column {
                    Text(stringResource(R.string.roadmap_blr_choose_file), style = MaterialTheme.typography.bodyMedium)
                    problem?.let { message ->
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { problem = null; runCatching { picker.launch(arrayOf("*/*")) } }) {
                    Text(stringResource(R.string.roadmap_blr_choose_file_action))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        )
        return
    }

    val blueprint = chosen.blueprint
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.roadmap_blr_preview)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(blueprint.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(
                        R.string.roadmap_blr_preview_counts,
                        blueprint.blocks.size,
                        blueprint.items.size,
                        blueprint.assets.size
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(
                        if (chosen.withProgress) R.string.roadmap_blr_preview_progress
                        else R.string.roadmap_blr_preview_no_progress
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_blr_mode_explain),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                problem?.let { message ->
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    viewModel.importBlr(
                        file = chosen,
                        restricted = false,
                        storeAsset = { name, bytes -> NoteImages.store(context, name, bytes) },
                        onImported = { id -> onImported(id) },
                        onFailed = { message -> busy = false; problem = message }
                    )
                }
            ) { Text(stringResource(R.string.roadmap_blr_editable)) }
        },
        dismissButton = {
            Row {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        viewModel.importBlr(
                            file = chosen,
                            restricted = true,
                            storeAsset = { name, bytes -> NoteImages.store(context, name, bytes) },
                            onImported = { id -> onImported(id) },
                            onFailed = { message -> busy = false; problem = message }
                        )
                    }
                ) { Text(stringResource(R.string.roadmap_blr_restricted)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        }
    )
}
