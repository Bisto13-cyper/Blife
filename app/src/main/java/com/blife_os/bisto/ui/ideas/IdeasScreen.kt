package com.blife_os.bisto.ui.ideas

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.Alignment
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
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.data.entity.GoalEntity
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.MilestoneEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IdeasViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database

    val ideas: StateFlow<List<IdeaEntity>> = db.ideaDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val goals: StateFlow<List<GoalEntity>> = db.goalDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _milestones = MutableStateFlow<Map<Long, List<MilestoneEntity>>>(emptyMap())
    val milestones: StateFlow<Map<Long, List<MilestoneEntity>>> = _milestones.asStateFlow()

    private val _expanded = MutableStateFlow<Set<Long>>(emptySet())
    val expanded: StateFlow<Set<Long>> = _expanded.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _milestones.value = db.milestoneDao().listAll().groupBy { it.goalId }
        }
    }

    fun toggleGoal(goalId: Long) {
        _expanded.value = if (_expanded.value.contains(goalId)) _expanded.value - goalId
        else _expanded.value + goalId
    }

    fun addIdea(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { db.ideaDao().insert(IdeaEntity(title = title.trim())) }
    }

    fun cycleStatus(idea: IdeaEntity) {
        val next = when (idea.status) {
            IdeaStatus.IDEA -> IdeaStatus.PLANNED
            IdeaStatus.PLANNED -> IdeaStatus.STARTED
            IdeaStatus.STARTED -> IdeaStatus.PARKED
            IdeaStatus.PARKED -> IdeaStatus.IDEA
        }
        viewModelScope.launch { db.ideaDao().update(idea.copy(status = next)) }
    }

    fun deleteIdea(idea: IdeaEntity) {
        viewModelScope.launch { db.ideaDao().delete(idea) }
    }

    fun addGoal(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { db.goalDao().insert(GoalEntity(title = title.trim())) }
    }

    fun addMilestone(goalId: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val existing = db.milestoneDao().forGoal(goalId)
            db.milestoneDao().insert(
                MilestoneEntity(goalId = goalId, title = title.trim(), position = existing.size)
            )
            refresh()
        }
    }

    fun toggleMilestone(milestone: MilestoneEntity) {
        viewModelScope.launch {
            db.milestoneDao().update(milestone.copy(done = !milestone.done))
            refresh()
        }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch {
            db.goalDao().delete(goal)
            refresh()
        }
    }
}

@Composable
fun IdeasScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: IdeasViewModel = viewModel()
) {
    val ideas by viewModel.ideas.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val expanded by viewModel.expanded.collectAsStateWithLifecycle()

    var showIdea by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }
    var milestoneFor by remember { mutableStateOf<GoalEntity?>(null) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.ideas_title),
                subtitle = stringResource(R.string.ideas_subtitle),
                onBack = onBack,
                onSearch = onOpenSearch
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showIdea = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.idea_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = Color.Transparent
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
            item { SectionHeader(stringResource(R.string.ideas_section)) }
            if (ideas.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.ideas_empty_title),
                        body = stringResource(R.string.ideas_empty_body)
                    )
                }
            }
            items(items = ideas, key = { "idea-${it.id}" }) { idea ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).clickable { viewModel.cycleStatus(idea) }) {
                        Text(text = idea.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = statusText(idea.status),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { viewModel.deleteIdea(idea) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.idea_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            item {
                SectionHeader(stringResource(R.string.goals_section))
                TextButton(onClick = { showGoal = true }) { Text(stringResource(R.string.goal_add)) }
            }
            items(items = goals, key = { "goal-${it.id}" }) { goal ->
                val lines = milestones[goal.id].orEmpty()
                val isOpen = expanded.contains(goal.id)
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.toggleGoal(goal.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = goal.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = stringResource(R.string.goal_progress, lines.count { it.done }, lines.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { milestoneFor = goal }) {
                            Text(stringResource(R.string.milestone_add))
                        }
                    }
                    if (isOpen) {
                        lines.forEach { milestone ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = milestone.done,
                                    onCheckedChange = { viewModel.toggleMilestone(milestone) }
                                )
                                Text(
                                    text = milestone.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        TextButton(onClick = { viewModel.deleteGoal(goal) }) {
                            Text(stringResource(R.string.goal_delete))
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }

    if (showIdea) {
        SimpleTextDialog(
            title = stringResource(R.string.idea_add),
            label = stringResource(R.string.idea_field_title),
            onDismiss = { showIdea = false },
            onSave = { viewModel.addIdea(it); showIdea = false }
        )
    }
    if (showGoal) {
        SimpleTextDialog(
            title = stringResource(R.string.goal_add),
            label = stringResource(R.string.goal_field_title),
            onDismiss = { showGoal = false },
            onSave = { viewModel.addGoal(it); showGoal = false }
        )
    }
    milestoneFor?.let { goal ->
        SimpleTextDialog(
            title = stringResource(R.string.milestone_add),
            label = stringResource(R.string.milestone_field_title),
            onDismiss = { milestoneFor = null },
            onSave = { viewModel.addMilestone(goal.id, it); milestoneFor = null }
        )
    }
}

@Composable
private fun statusText(status: IdeaStatus): String = when (status) {
    IdeaStatus.IDEA -> stringResource(R.string.idea_status_idea)
    IdeaStatus.PLANNED -> stringResource(R.string.idea_status_planned)
    IdeaStatus.STARTED -> stringResource(R.string.idea_status_started)
    IdeaStatus.PARKED -> stringResource(R.string.idea_status_parked)
}

@Composable
private fun SimpleTextDialog(
    title: String,
    label: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
