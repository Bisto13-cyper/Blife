package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.MarkerToolbar
import com.blife_os.bisto.ui.projects.MarkdownText

/** A full note: title, a Markdown body, a pin, and the same marker toolbar as the idea editor. */
@Composable
fun NoteEditorScreen(
    noteId: Long,
    onBack: () -> Unit,
    viewModel: NotesTabViewModel = viewModel()
) {
    val note by viewModel.editing.collectAsStateWithLifecycle()
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var startNumber by remember { mutableIntStateOf(1) }
    var previewing by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) { viewModel.load(noteId) }
    LaunchedEffect(note?.id) {
        val current = note ?: return@LaunchedEffect
        if (!loaded) {
            body = TextFieldValue(current.bodyMarkdown, TextRange(current.bodyMarkdown.length))
            loaded = true
        }
    }

    val current = note

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.notes_tab_title),
                subtitle = current?.title?.ifBlank { null },
                onBack = onBack,
                extraActions = {
                    IconButton(onClick = { previewing = !previewing }) {
                        Text(stringResource(if (previewing) R.string.note_edit else R.string.note_preview))
                    }
                    IconButton(onClick = {
                        val target = current ?: return@IconButton
                        viewModel.edit { it.copy(pinned = !target.pinned) }
                    }) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = stringResource(R.string.note_pin),
                            tint = if (current?.pinned == true) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { confirmingDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = current.title,
                onValueChange = { viewModel.edit { note -> note.copy(title = it) } },
                label = { Text(stringResource(R.string.ideas_title_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(10.dp))
            if (previewing) {
                MarkdownText(markdown = body.text)
            } else {
                MarkerToolbar(
                    startNumber = startNumber,
                    onStartNumber = { startNumber = it },
                    onMarker = { style ->
                        val edit = ListFormat.apply(
                            text = body.text,
                            selectionStart = body.selection.start,
                            selectionEnd = body.selection.end,
                            style = style,
                            startNumber = startNumber
                        )
                        body = TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd))
                        viewModel.edit { note -> note.copy(bodyMarkdown = edit.text) }
                    }
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { value ->
                        body = value
                        viewModel.edit { note -> note.copy(bodyMarkdown = value.text) }
                    },
                    label = { Text(stringResource(R.string.ideas_body_field)) },
                    minLines = 16,
                    maxLines = 40,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.common_delete)) },
            text = { Text(stringResource(R.string.notes_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    viewModel.delete(onDone = onBack)
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
