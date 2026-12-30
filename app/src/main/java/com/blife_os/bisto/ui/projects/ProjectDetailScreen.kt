package com.blife_os.bisto.ui.projects

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Person
import com.blife_os.bisto.ui.components.Avatar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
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
import com.blife_os.bisto.core.StepState
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.data.entity.ProjectStepEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.ui.components.RelatedItemsSection
import com.blife_os.bisto.ui.components.SectionHeader
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.components.rememberImagePicker
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.IconButton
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
        viewModelScope.launch {
            val orphaned = repository.deleteNote(note)
            val context = getApplication<android.app.Application>()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                orphaned.forEach { target ->
                    // Attachments too: the set is already guard-checked
                    // (history/settings/live references) by deleteDocument.
                    if ((target.startsWith("images/") ||
                            target.startsWith("attachments/")) && ".." !in target
                    ) {
                        runCatching {
                            com.blife_os.bisto.ui.notes.NoteImages.resolve(context, target)?.delete()
                        }
                    }
                }
            }
        }
    }

    val members: StateFlow<List<ProjectMemberEntity>> = projectIdState
        .flatMapLatest { id -> repository.observeMembers(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val work: StateFlow<List<TaskEntity>> = projectIdState
        .flatMapLatest { id -> repository.observeProjectTasks(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setCover(uri: String?) {
        val current = _project.value ?: return
        viewModelScope.launch {
            repository.setProjectCover(current, uri)
            _project.value = current.copy(coverUri = uri)
        }
    }

    fun addMember(name: String, role: String, photoUri: String?) {
        viewModelScope.launch { repository.addMember(projectId, name, role, photoUri) }
    }

    fun updateMember(member: ProjectMemberEntity) {
        viewModelScope.launch { repository.updateMember(member) }
    }

    fun deleteMember(member: ProjectMemberEntity) {
        viewModelScope.launch { repository.deleteMember(member) }
    }

    fun setTaskPhoto(task: TaskEntity, uri: String?) {
        viewModelScope.launch { repository.setTaskPhoto(task, uri) }
    }

    val steps: StateFlow<List<ProjectStepEntity>> = projectIdState
        .flatMapLatest { id -> repository.observeSteps(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val people: StateFlow<List<PersonEntity>> = repository.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addStep(title: String) {
        viewModelScope.launch { repository.addStep(projectId, title) }
    }

    fun cycleStep(step: ProjectStepEntity) {
        viewModelScope.launch { repository.updateStep(step.copy(state = StepState.fromName(step.state).next().name)) }
    }

    fun deleteStep(step: ProjectStepEntity) {
        viewModelScope.launch { repository.deleteStep(step) }
    }
}

@Composable
fun ProjectDetailScreen(
    projectId: Long,
    onBack: () -> Unit,
    onOpenRelated: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null,
    viewModel: ProjectDetailViewModel = viewModel()
) {
    LaunchedEffect(projectId) { viewModel.load(projectId) }
    val project by viewModel.project.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var memberDialog by remember { mutableStateOf(false) }
    val members by viewModel.members.collectAsStateWithLifecycle()
    val work by viewModel.work.collectAsStateWithLifecycle()
    val pickCover = rememberImagePicker { uri -> viewModel.setCover(uri) }
    val steps by viewModel.steps.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    var workersOpen by remember { mutableStateOf(false) }
    var addingStep by remember { mutableStateOf(false) }
    var workerDetail by remember { mutableStateOf<ProjectMemberEntity?>(null) }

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
        containerColor = Color.Transparent
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    val cover = project?.coverUri
                    if (cover != null) {
                        UriImage(uri = cover, contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                    TextButton(onClick = pickCover) {
                        Text(
                            stringResource(
                                if (cover == null) R.string.project_cover_pick else R.string.project_cover_change
                            )
                        )
                    }
                }
            }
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
            item {
                SectionHeader(text = stringResource(R.string.project_steps))
                if (steps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.project_steps_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            itemsIndexed(items = steps, key = { _, step -> "step-${step.id}" }) { index, step ->
                StepRow(
                    number = index + 1,
                    step = step,
                    onCycle = { viewModel.cycleStep(step) },
                    onDelete = { viewModel.deleteStep(step) }
                )
            }
            item {
                TextButton(onClick = { addingStep = true }) {
                    Text(stringResource(R.string.project_step_add))
                }
            }
            item {
                SectionHeader(text = stringResource(R.string.project_people))
                if (members.isEmpty()) {
                    Text(
                        text = stringResource(R.string.project_people_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(items = members, key = { "member-${it.id}" }) { member ->
                MemberRow(
                    member = member,
                    onSave = { viewModel.updateMember(it) },
                    onDelete = { viewModel.deleteMember(it) }
                )
            }
            item {
                TextButton(onClick = { memberDialog = true }) {
                    Text(stringResource(R.string.member_add))
                }
            }
            item {
                SectionHeader(text = stringResource(R.string.project_work))
                if (work.isEmpty()) {
                    Text(
                        text = stringResource(R.string.project_work_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(items = work, key = { "task-${it.id}" }) { task ->
                WorkRow(task = task, onPhoto = { uri -> viewModel.setTaskPhoto(task, uri) })
            }
            item {
                // Linked ideas/people/notes/sheets from the shared relations
                // table (Phase 7): the same links the other side sees.
                project?.let { current ->
                    RelatedItemsSection(
                        ref = EntityRef(EntityKind.PROJECT, current.stableId),
                        onOpen = onOpenRelated
                    )
                }
            }
            item { SectionHeader(text = stringResource(R.string.project_notes)) }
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
            // The workers circle: it floats over the page and drops the whole crew down.
            SmallFloatingActionButton(
                onClick = { workersOpen = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = padding.calculateTopPadding() + 72.dp, end = 12.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = stringResource(R.string.project_workers),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (workersOpen) {
        WorkersDialog(
            members = members,
            people = people,
            onDismiss = { workersOpen = false },
            onOpen = { member ->
                workersOpen = false
                workerDetail = member
            }
        )
    }

    if (workerDetail != null) {
        WorkerDetailDialog(
            member = workerDetail!!,
            person = people.firstOrNull { it.id == workerDetail?.personId },
            onDismiss = { workerDetail = null }
        )
    }

    if (addingStep) {
        AddStepDialog(
            onDismiss = { addingStep = false },
            onAdd = { title -> viewModel.addStep(title); addingStep = false }
        )
    }

    if (memberDialog) {
        MemberDialog(
            onDismiss = { memberDialog = false },
            onSave = { name, role, photo ->
                viewModel.addMember(name, role, photo)
                memberDialog = false
            }
        )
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

@Composable
private fun MemberRow(
    member: ProjectMemberEntity,
    onSave: (ProjectMemberEntity) -> Unit,
    onDelete: (ProjectMemberEntity) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (member.photoUri != null) {
                UriImage(
                    uri = member.photoUri,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(CircleShape)
                )
            } else {
                Text(text = member.name.take(1).uppercase(), style = MaterialTheme.typography.titleSmall)
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f).clickable { editing = true }) {
            Text(text = member.name, style = MaterialTheme.typography.bodyLarge)
            if (member.role.isNotBlank()) {
                Text(
                    text = member.role,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = { onDelete(member) }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
        }
    }
    if (editing) {
        MemberDialog(
            initial = member,
            onDismiss = { editing = false },
            onSave = { name, role, photo ->
                onSave(member.copy(name = name, role = role, photoUri = photo))
                editing = false
            }
        )
    }
}

@Composable
private fun WorkRow(task: TaskEntity, onPhoto: (String?) -> Unit) {
    val pick = rememberImagePicker { uri -> onPhoto(uri) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (task.photoUri != null) {
                UriImage(
                    uri = task.photoUri,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                TextButton(onClick = pick) { Text("+") }
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = task.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                text = task.status.name.lowercase().replace('_', ' '),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (task.photoUri != null) {
            IconButton(onClick = { onPhoto(null) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
            }
        }
    }
}

@Composable
private fun MemberDialog(
    initial: ProjectMemberEntity? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var role by remember { mutableStateOf(initial?.role.orEmpty()) }
    var photo by remember { mutableStateOf(initial?.photoUri) }
    val pick = rememberImagePicker { uri -> photo = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.member_add)) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photo != null) {
                            UriImage(uri = photo, contentDescription = null, modifier = Modifier.size(48.dp).clip(CircleShape))
                        } else {
                            Text(text = name.take(1).uppercase().ifBlank { "?" }, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Spacer(Modifier.size(10.dp))
                    TextButton(onClick = pick) { Text(stringResource(R.string.member_photo)) }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.member_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text(stringResource(R.string.member_role)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), role.trim(), photo) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun StepRow(
    number: Int,
    step: ProjectStepEntity,
    onCycle: () -> Unit,
    onDelete: () -> Unit
) {
    val state = StepState.fromName(step.state)
    val (glyph, tint) = when (state) {
        StepState.NONE -> "" to MaterialTheme.colorScheme.onSurfaceVariant
        StepState.DONE -> "\u2713" to Color(0xFF4CB782)
        StepState.WRONG -> "\u2715" to Color(0xFFE4574F)
        StepState.PAUSED -> "\u2016" to Color(0xFFE7B24B)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$number.",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(28.dp)
        )
        Text(
            text = step.title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = if (state == StepState.NONE) 0.12f else 0.22f))
                .clickable(onClick = onCycle),
            contentAlignment = Alignment.Center
        ) {
            Text(text = glyph, style = MaterialTheme.typography.titleMedium, color = tint)
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = stringResource(R.string.common_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun WorkersDialog(
    members: List<ProjectMemberEntity>,
    people: List<PersonEntity>,
    onDismiss: () -> Unit,
    onOpen: (ProjectMemberEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.project_workers)) },
        text = {
            if (members.isEmpty()) {
                Text(
                    text = stringResource(R.string.project_people_empty),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = members, key = { it.id }) { member ->
                        Column(
                            modifier = Modifier.clickable { onOpen(member) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Avatar(name = member.name, photo = member.photoUri, size = 62)
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val person = people.firstOrNull { it.id == member.personId }
                            if (person?.tag?.isNotBlank() == true) {
                                Text(
                                    text = person.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun WorkerDetailDialog(
    member: ProjectMemberEntity,
    person: PersonEntity?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(member.name) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(name = member.name, photo = member.photoUri, size = 64)
                    Spacer(Modifier.size(12.dp))
                    Column {
                        if (member.role.isNotBlank()) {
                            Text(text = member.role, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (person?.tag?.isNotBlank() == true) {
                            Text(
                                text = person.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (person != null) {
                    if (person.description.isNotBlank()) {
                        Spacer(Modifier.size(10.dp))
                        Text(text = person.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (person.phone.isNotBlank()) {
                        Spacer(Modifier.size(6.dp))
                        Text(text = person.phone, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (person.note.isNotBlank()) {
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = person.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun AddStepDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.project_step_add)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.project_step_title)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onAdd(title) }, enabled = title.isNotBlank()) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
