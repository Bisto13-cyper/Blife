package com.blife_os.bisto.ui.time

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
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
import com.blife_os.bisto.core.CycleDay
import com.blife_os.bisto.core.TimeAggregator
import com.blife_os.bisto.core.TimeSession
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.TimeEntryEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TimeSummary(
    val minutesToday: Int = 0,
    val week: List<Pair<LocalDate, Int>> = emptyList(),
    val projectTotals: List<Pair<Long, Int>> = emptyList(),
    val cycle: Pair<String, CycleDay>? = null
)

class TimeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).timeRepository
    private val notes = (application as BlifeApplication).notesRepository
    val today: LocalDate = LocalDate.now()

    val running: StateFlow<TimeEntryEntity?> = repository.observeRunning()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val entries: StateFlow<List<TimeEntryEntity>> = repository.observeBetween(today, today)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = notes.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _summary = MutableStateFlow(TimeSummary())
    val summary: StateFlow<TimeSummary> = _summary.asStateFlow()

    private val _now = MutableStateFlow(System.currentTimeMillis())
    val now: StateFlow<Long> = _now.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                _now.value = System.currentTimeMillis()
                delay(1_000)
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val week = repository.sessions(today.minusDays(6), today)
            _summary.value = TimeSummary(
                minutesToday = TimeAggregator.minutesOn(week, today),
                week = TimeAggregator.lastDays(week, today, 7),
                projectTotals = TimeAggregator.perProject(week, System.currentTimeMillis()).toList(),
                cycle = repository.cycleDay(today)
            )
        }
    }

    fun start(label: String, projectId: Long?) {
        val clean = label.trim().ifEmpty { getApplication<Application>().getString(R.string.time_untitled) }
        viewModelScope.launch {
            repository.start(clean, projectId)
            refresh()
        }
    }

    fun stop() {
        viewModelScope.launch {
            repository.stopRunning()
            refresh()
        }
    }

    fun delete(entry: TimeEntryEntity) {
        viewModelScope.launch {
            repository.delete(entry)
            refresh()
        }
    }

    fun elapsedMinutes(entry: TimeEntryEntity, nowMillis: Long): Int =
        TimeAggregator.elapsedMinutes(
            TimeSession(entry.id, entry.startedAt, entry.endedAt, entry.projectId, entry.taskId),
            nowMillis
        )
}

@Composable
fun TimeScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPomodoro: () -> Unit,
    viewModel: TimeViewModel = viewModel()
) {
    val running by viewModel.running.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()

    var label by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.time_title),
                subtitle = stringResource(R.string.time_today_total, TimeAggregator.formatTotal(summary.minutesToday)),
                onBack = onBack,
                onSearch = onOpenSearch,
                extraActions = {
                    TextButton(onClick = onOpenPomodoro) {
                        Text(stringResource(R.string.pomodoro_title))
                    }
                }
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
                bottom = padding.calculateBottomPadding() + 24.dp
            )
        ) {
            summary.cycle?.let { (ruleTitle, day) ->
                item {
                    SectionHeader(stringResource(R.string.time_cycle_today))
                    Text(
                        text = stringResource(
                            R.string.time_cycle_line,
                            ruleTitle,
                            day.label,
                            day.stepIndex + 1,
                            day.totalSteps
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (day.repeats) {
                            stringResource(R.string.time_cycle_repeats, day.nextLabel ?: "")
                        } else {
                            stringResource(R.string.time_cycle_once)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SectionHeader(stringResource(R.string.time_timer))
                if (running != null) {
                    val open = running!!
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = open.label.ifBlank { stringResource(R.string.time_untitled) },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = TimeAggregator.formatTotal(viewModel.elapsedMinutes(open, now)),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(onClick = viewModel::stop) {
                            Text(stringResource(R.string.time_stop))
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(stringResource(R.string.time_label_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (projects.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = projectId == null,
                                onClick = { projectId = null },
                                label = { Text(stringResource(R.string.time_no_project)) }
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
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        viewModel.start(label, projectId)
                        label = ""
                    }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.time_start))
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.time_entries_today))
                if (entries.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.time_empty_title),
                        body = stringResource(R.string.time_empty_body)
                    )
                }
            }
            items(items = entries, key = { it.id }) { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.label.ifBlank { stringResource(R.string.time_untitled) },
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = remember(entry.startedAt) {
                                java.time.Instant.ofEpochMilli(entry.startedAt)
                                    .atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (entry.endedAt == null) stringResource(R.string.time_running)
                        else TimeAggregator.formatTotal(viewModel.elapsedMinutes(entry, now)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = { viewModel.delete(entry) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.time_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            if (summary.projectTotals.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.time_by_project)) }
                items(items = summary.projectTotals, key = { "p-${it.first}" }) { (id, minutes) ->
                    val name = projects.firstOrNull { it.id == id }?.name ?: stringResource(R.string.time_no_project)
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(text = name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = TimeAggregator.formatTotal(minutes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.time_last_seven)) }
            items(items = summary.week, key = { "d-${it.first}" }) { (day, minutes) ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(
                        text = day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = TimeAggregator.formatTotal(minutes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
