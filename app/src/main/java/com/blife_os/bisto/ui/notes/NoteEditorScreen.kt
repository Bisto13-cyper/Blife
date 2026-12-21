package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.ui.components.NoteTopBar

/**
 * A note is the whole screen: its title lives in the top bar next to the way out, and the body
 * fills the page. There is no toolbar, because the formatting happens while he types: "1.", "I.",
 * "•", "°" and "٭" become list items on their own, and "---" draws a line.
 */
@Composable
fun NoteEditorScreen(
    noteId: Long,
    onBack: () -> Unit,
    viewModel: NotesTabViewModel = viewModel()
) {
    val note by viewModel.editing.collectAsStateWithLifecycle()
    var body by remember { mutableStateOf(TextFieldValue("")) }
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
        containerColor = Color.Transparent,
        topBar = {
            NoteTopBar(
                title = current?.title.orEmpty(),
                placeholder = stringResource(R.string.notes_untitled),
                onTitleChange = { text -> viewModel.edit { it.copy(title = text) } },
                onBack = onBack
            ) {
                IconButton(onClick = {
                    val pinned = current?.pinned ?: return@IconButton
                    viewModel.edit { it.copy(pinned = !pinned) }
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
        }
    ) { padding ->
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 18.dp)
                .background(MaterialTheme.colorScheme.background)
        ) {
            BasicTextField(
                value = body,
                onValueChange = { value ->
                    val edit = ListFormat.autoFormat(body.text, value.text, value.selection.start)
                    body = if (edit != null) {
                        TextFieldValue(edit.text, TextRange(edit.selectionStart))
                    } else {
                        value
                    }
                    if (body.text != current.bodyMarkdown) {
                        viewModel.edit { it.copy(bodyMarkdown = body.text) }
                    }
                },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                visualTransformation = InkVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Default
                ),
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            // Colour the words, not the line: select them, then tap a dot.
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoteInk.entries.forEach { ink ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(inkColor(ink))
                            .clickable {
                                val edit = NoteInkMarkup.paint(
                                    body.text,
                                    body.selection.min,
                                    body.selection.max,
                                    ink
                                )
                                if (edit != null) {
                                    body = TextFieldValue(
                                        edit.text,
                                        TextRange(edit.selectionStart, edit.selectionEnd)
                                    )
                                    viewModel.edit { it.copy(bodyMarkdown = edit.text) }
                                }
                            }
                    )
                }
            }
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
