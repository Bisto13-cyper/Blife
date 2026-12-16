package com.blife_os.bisto.ui.projects

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.MarkdownBlock
import com.blife_os.bisto.core.MarkdownLite
import com.blife_os.bisto.core.model.ProjectStatus
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).notesRepository

    private val _project = MutableStateFlow<ProjectEntity?>(null)
    val project: StateFlow<ProjectEntity?> = _project.asStateFlow()

    private val projectIdState = MutableStateFlow(0L)
    private var projectId = 0L

    fun load(id: Long) {
        if (projectId == id) return
        projectId = id
        projectIdState.value = id
        viewModelScope.launch { _project.value = repository.project(id) }
    }

    val notes: StateFlow<List<NoteEntity>> = projectIdState
        .flatMapLatest { id -> repository.observeNotes(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setStatus(status: ProjectStatus) {
        val current = _project.value ?: return
        viewModelScope.launch {
            val updated = current.copy(status = status, updatedAt = System.currentTimeMillis())
            repository.updateProject(updated)
            _project.value = updated
        }
    }

    fun addNote(title: String, body: String) {
        viewModelScope.launch { repository.addNote(projectId, title, body) }
    }

    fun updateNote(note: NoteEntity, title: String, body: String) {
        viewModelScope.launch {
            repository.updateNote(note.copy(title = title, bodyMarkdown = body, updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { repository.deleteNote(note) }
    }
}

@Composable
fun ProjectDetailScreen(
    projectId: Long,
    onBack: () -> Unit,
    viewModel: ProjectDetailViewModel = viewModel()
) {
    LaunchedEffect(projectId) { viewModel.load(projectId) }
    val project by viewModel.project.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = project?.name ?: stringResource(R.string.projects_title),
                subtitle = project?.description?.takeIf { it.isNotBlank() },
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.note_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectStatus.entries.forEach { status ->
                        FilterChip(
                            selected = project?.status == status,
                            onClick = { viewModel.setStatus(status) },
                            label = { Text(statusLabel(status)) }
                        )
                    }
                }
            }
            if (notes.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.notes_empty_title),
                        body = stringResource(R.string.notes_empty_body)
                    )
                }
            } else {
                items(items = notes, key = { it.id }) { note ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .clickable { editing = note }
                    ) {
                        Text(text = note.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.size(4.dp))
                        MarkdownText(markdown = note.bodyMarkdown, maxLines = 6)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }

    if (creating || editing != null) {
        val note = editing
        NoteDialog(
            initialTitle = note?.title.orEmpty(),
            initialBody = note?.bodyMarkdown.orEmpty(),
            onDismiss = { creating = false; editing = null },
            onSave = { title, body ->
                if (note == null) viewModel.addNote(title, body) else viewModel.updateNote(note, title, body)
                creating = false
                editing = null
            },
            onDelete = note?.let { existing -> { viewModel.deleteNote(existing); editing = null } }
        )
    }
}

@Composable
private fun NoteDialog(
    initialTitle: String,
    initialBody: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember { mutableStateOf(initialTitle) }
    var body by remember { mutableStateOf(initialBody) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.note_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(stringResource(R.string.note_field_body)) },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.note_markdown_help),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, body) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.delete_task)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}

@Composable
fun MarkdownText(markdown: String, maxLines: Int = Int.MAX_VALUE) {
    val blocks = remember(markdown) { MarkdownLite.parse(markdown) }
    Column {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    text = block.text,
                    style = if (block.level <= 2) MaterialTheme.typography.titleMedium
                    else MaterialTheme.typography.bodyLarge,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )

                is MarkdownBlock.Paragraph -> Text(
                    text = block.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )

                is MarkdownBlock.Bullet -> Text(
                    text = "• ".repeat(block.indent + 1) + block.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = maxLines
                )

                is MarkdownBlock.Numbered -> Text(
                    text = "  ".repeat(block.indent) + "${block.number}. ${block.text}",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = maxLines
                )

                is MarkdownBlock.Quote -> Text(
                    text = "“${block.text}”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = maxLines
                )

                is MarkdownBlock.Code -> Text(
                    text = block.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = maxLines,
                    modifier = Modifier.padding(start = 8.dp)
                )

                MarkdownBlock.Divider -> HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                MarkdownBlock.Blank -> Spacer(Modifier.size(4.dp))
            }
        }
    }
}
