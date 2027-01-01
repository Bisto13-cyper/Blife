package com.blife_os.bisto.ui.projects

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.ui.components.AvatarStack
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Person
import com.blife_os.bisto.ui.components.UriImage
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.model.ProjectStatus
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).notesRepository

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val members: StateFlow<List<ProjectMemberEntity>> = repository.observeAllMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(name: String, description: String, status: ProjectStatus) {
        viewModelScope.launch { repository.createProject(name, description, status) }
    }
}

@Composable
fun ProjectsScreen(
    onBack: (() -> Unit)? = null,
    onOpenProject: (Long) -> Unit,
    onOpenPeople: () -> Unit = {},
    /** In the shell the one top bar is the shell's (item 8). */
    embedded: Boolean = false,
    viewModel: ProjectsViewModel = viewModel()
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val membersByProject = remember(members) { members.groupBy { it.projectId } }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (!embedded) BlifeTopBar(
                title = stringResource(R.string.projects_title),
                subtitle = stringResource(R.string.projects_subtitle),
                onBack = onBack,
                leading = {
                    IconButton(onClick = onOpenPeople) {
                        Icon(
                            Icons.Filled.Person,
                            contentDescription = stringResource(R.string.people_title)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.project_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        if (projects.isEmpty()) {
            EmptyState(
                modifier = Modifier.padding(padding).padding(16.dp),
                title = stringResource(R.string.projects_empty_title),
                body = stringResource(R.string.projects_empty_body)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 96.dp
                )
            ) {
                items(items = projects, key = { it.id }) { project ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onOpenProject(project.id) }
                    ) {
                        // The cover he picked shows on the card itself, like a profile picture.
                        if (project.coverUri != null) {
                            UriImage(
                                uri = project.coverUri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().height(150.dp)
                            )
                        }
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = statusLabel(project.status),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (project.description.isNotBlank()) {
                            Spacer(Modifier.size(4.dp))
                            Text(
                                text = project.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val crew = membersByProject[project.id].orEmpty()
                        Spacer(Modifier.size(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarStack(
                                names = crew.map { it.name },
                                photos = crew.map { it.photoUri }
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = stringResource(R.string.project_workers_count, crew.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(stringResource(R.string.project_add)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.project_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.project_description)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.create(name, description, ProjectStatus.ACTIVE)
                    showAdd = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
internal fun statusLabel(status: ProjectStatus): String = when (status) {
    ProjectStatus.ACTIVE -> stringResource(R.string.project_active)
    ProjectStatus.PAUSED -> stringResource(R.string.project_paused)
    ProjectStatus.DONE -> stringResource(R.string.project_done)
}
