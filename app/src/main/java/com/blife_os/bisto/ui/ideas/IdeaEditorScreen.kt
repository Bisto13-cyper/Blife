package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.ListStyle
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.MarkerToolbar

/**
 * The notebook editor. The toolbar puts a marker at the front of every line the caret touches,
 * which is the whole point: a list can be dots, open dots, the Arabic star, numbers that start
 * wherever the writer says, or Roman numerals.
 */
@Composable
fun IdeaEditorScreen(
    ideaId: Long,
    onBack: () -> Unit,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val idea by viewModel.editing.collectAsStateWithLifecycle()
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var startNumber by remember { mutableIntStateOf(1) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(ideaId) { viewModel.load(ideaId) }
    LaunchedEffect(idea?.id) {
        val current = idea ?: return@LaunchedEffect
        if (!loaded) {
            body = TextFieldValue(current.notes, TextRange(current.notes.length))
            loaded = true
        }
    }

    val current = idea

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.ideas_editor_title),
                subtitle = current?.title?.ifBlank { null },
                onBack = onBack,
                extraActions = {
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
                onValueChange = { viewModel.edit { idea -> idea.copy(title = it) } },
                label = { Text(stringResource(R.string.ideas_title_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(10.dp))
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
                    viewModel.edit { idea -> idea.copy(notes = edit.text) }
                }
            )
            Spacer(Modifier.size(8.dp))
            OutlinedTextField(
                value = body,
                onValueChange = { value ->
                    body = value
                    viewModel.edit { idea -> idea.copy(notes = value.text) }
                },
                label = { Text(stringResource(R.string.ideas_body_field)) },
                minLines = 14,
                maxLines = 40,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = stringResource(R.string.ideas_marker_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.common_delete)) },
            text = { Text(stringResource(R.string.ideas_delete_body)) },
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
