package com.blife_os.bisto.ui.pomodoro

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class PomodoroViewModel(application: Application) : AndroidViewModel(application) {

    private val time = (application as BlifeApplication).timeRepository
    private val notes = (application as BlifeApplication).notesRepository

    val projects: StateFlow<List<ProjectEntity>> = notes.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _targetMinutes = MutableStateFlow(25)
    val targetMinutes: StateFlow<Int> = _targetMinutes.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _remainingSeconds = MutableStateFlow(0)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

    private val _finished = MutableStateFlow(false)
    val finished: StateFlow<Boolean> = _finished.asStateFlow()

    fun setTarget(minutes: Int) {
        if (_running.value) return
        _targetMinutes.value = minutes
        _remainingSeconds.value = minutes * 60
    }

    fun start(label: String, projectId: Long?) {
        if (_running.value) return
        viewModelScope.launch {
            time.start(label.ifBlank { getApplication<Application>().getString(R.string.pomodoro_default_label) }, projectId)
            _finished.value = false
            _remainingSeconds.value = _targetMinutes.value * 60
            _running.value = true
        }
    }

    fun stop() {
        if (!_running.value) return
        viewModelScope.launch {
            time.stopRunning()
            _running.value = false
            _remainingSeconds.value = 0
        }
    }

    fun tick() {
        if (!_running.value) return
        val left = _remainingSeconds.value - 1
        _remainingSeconds.value = left.coerceAtLeast(0)
        if (left <= 0) {
            viewModelScope.launch {
                time.stopRunning()
                _running.value = false
                _finished.value = true
            }
        }
    }

    fun consumeFinished() {
        _finished.value = false
    }

    fun todayMinutes(onReady: (Int) -> Unit) {
        viewModelScope.launch { onReady(time.minutesToday(LocalDate.now())) }
    }
}

@Composable
fun PomodoroScreen(
    onBack: () -> Unit,
    viewModel: PomodoroViewModel = viewModel()
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val target by viewModel.targetMinutes.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle()
    val remaining by viewModel.remainingSeconds.collectAsStateWithLifecycle()
    val finished by viewModel.finished.collectAsStateWithLifecycle()

    var label by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<Long?>(null) }
    var todayTotal by remember { mutableStateOf(0) }

    LaunchedEffect(running) {
        while (running) {
            delay(1_000)
            viewModel.tick()
        }
    }
    LaunchedEffect(finished, running) {
        if (finished) viewModel.consumeFinished()
        viewModel.todayMinutes { todayTotal = it }
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.pomodoro_title),
                subtitle = stringResource(R.string.pomodoro_subtitle, target),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = formatClock(if (running) remaining else target * 60),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.pomodoro_today, todayTotal / 60, todayTotal % 60),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(16.dp))

            if (!running) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(25, 50).forEach { minutes ->
                        FilterChip(
                            selected = target == minutes,
                            onClick = { viewModel.setTarget(minutes) },
                            label = { Text("$minutes") }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.pomodoro_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (projects.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                Spacer(Modifier.size(16.dp))
                Button(onClick = { viewModel.start(label, projectId) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pomodoro_start))
                }
            } else {
                OutlinedButton(onClick = viewModel::stop, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.pomodoro_stop))
                }
            }
        }
    }
}

private fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}
