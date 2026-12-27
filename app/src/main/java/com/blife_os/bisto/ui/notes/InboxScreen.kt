package com.blife_os.bisto.ui.notes

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.data.entity.QuickNoteEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class InboxViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).notesRepository

    val inbox: StateFlow<List<QuickNoteEntity>> = repository.observeInbox()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    fun capture(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.capture(text)
            _message.value = R.string.capture_saved
        }
    }

    fun toTask(note: QuickNoteEntity) {
        viewModelScope.launch {
            repository.quickNoteToTask(note)
            _message.value = R.string.note_to_task_done
        }
    }

    fun toIdea(note: QuickNoteEntity) {
        viewModelScope.launch {
            repository.quickNoteToIdea(note)
            _message.value = R.string.note_to_idea_done
        }
    }

    fun toProject(note: QuickNoteEntity) {
        viewModelScope.launch {
            repository.quickNoteToProject(note)
            _message.value = R.string.note_to_project_done
        }
    }

    fun delete(note: QuickNoteEntity) {
        viewModelScope.launch { repository.deleteQuickNote(note) }
    }

    fun consumeMessage() {
        _message.value = null
    }
}

@Composable
fun InboxScreen(
    onBack: (() -> Unit)? = null,
    onOpenSearch: () -> Unit,
    onOpenProjects: (() -> Unit)? = null,
    viewModel: InboxViewModel = viewModel()
) {
    val notes by viewModel.inbox.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(message) {
        val resId = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(resId))
        viewModel.consumeMessage()
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.inbox_title),
                subtitle = stringResource(R.string.inbox_subtitle),
                onBack = onBack,
                onSearch = onOpenSearch,
                extraActions = {
                    TextButton(onClick = { onOpenProjects?.invoke() }) {
                        Text(stringResource(R.string.projects_title))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.capture_hint)) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            viewModel.capture(draft)
                            draft = ""
                        }
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = stringResource(R.string.capture_save))
                    }
                },
                minLines = 1,
                maxLines = 4
            )
            Spacer(Modifier.size(8.dp))

            if (notes.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.inbox_empty_title),
                    body = stringResource(R.string.inbox_empty_body)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
                ) {
                    items(items = notes, key = { it.id }) { note ->
                        NoteRow(
                            note = note,
                            onToIdea = { viewModel.toIdea(note) },
                            onToTask = { viewModel.toTask(note) },
                            onToProject = { viewModel.toProject(note) },
                            onDelete = { viewModel.delete(note) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    note: QuickNoteEntity,
    onToIdea: () -> Unit,
    onToTask: () -> Unit,
    onToProject: () -> Unit,
    onDelete: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            text = note.text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.size(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = remember(note.createdAt) {
                    Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("d MMM · HH:mm"))
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (note.convertedTo != null) {
                Text(
                    text = stringResource(R.string.note_converted),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onToIdea) { Text(stringResource(R.string.note_to_idea)) }
            TextButton(onClick = onToTask) { Text(stringResource(R.string.note_to_task)) }
            TextButton(onClick = onToProject) { Text(stringResource(R.string.note_to_project)) }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete_task),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
