package com.blife_os.bisto.ui.achievements

import android.app.Application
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.data.entity.AchievementEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class AchievementsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).achievementsRepository
    private val notes = (application as BlifeApplication).notesRepository
    val today: LocalDate = LocalDate.now()

    val achievements: StateFlow<List<AchievementEntity>> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = notes.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(title: String, note: String, date: LocalDate, projectId: Long?) {
        viewModelScope.launch {
            repository.add(
                title = title,
                note = note,
                date = date,
                sourceType = if (projectId != null) "project" else null,
                sourceId = projectId
            )
        }
    }

    fun delete(achievement: AchievementEntity) {
        viewModelScope.launch { repository.delete(achievement) }
    }
}

@Composable
fun AchievementsScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: AchievementsViewModel = viewModel()
) {
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.achievements_title),
                subtitle = stringResource(R.string.achievements_subtitle),
                onBack = onBack,
                onSearch = onOpenSearch
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.achievement_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        if (achievements.isEmpty()) {
            EmptyState(
                modifier = Modifier.padding(padding).padding(16.dp),
                title = stringResource(R.string.achievements_empty_title),
                body = stringResource(R.string.achievements_empty_body)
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
                items(items = achievements, key = { it.id }) { achievement ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = achievement.date.format(
                                    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = achievement.title, style = MaterialTheme.typography.titleMedium)
                            if (achievement.note.isNotBlank()) {
                                Spacer(Modifier.size(2.dp))
                                Text(
                                    text = achievement.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val linked = achievement.sourceId?.let { id ->
                                projects.firstOrNull { it.id == id }?.name
                            }
                            if (linked != null) {
                                Spacer(Modifier.size(2.dp))
                                Text(
                                    text = stringResource(R.string.achievement_linked, linked),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.delete(achievement) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.achievement_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }

    if (showAdd) {
        AddAchievementDialog(
            projects = projects,
            onDismiss = { showAdd = false },
            onSave = { title, note, projectId ->
                viewModel.add(title, note, viewModel.today, projectId)
                showAdd = false
            }
        )
    }
}

@Composable
private fun AddAchievementDialog(
    projects: List<ProjectEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.achievement_new)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.achievement_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.achievement_field_note)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (projects.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.achievement_link_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = projectId == null,
                            onClick = { projectId = null },
                            label = { Text(stringResource(R.string.achievement_no_link)) }
                        )
                        projects.forEach { project ->
                            FilterChip(
                                selected = projectId == project.id,
                                onClick = { projectId = project.id },
                                label = { Text(project.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, note, projectId) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
