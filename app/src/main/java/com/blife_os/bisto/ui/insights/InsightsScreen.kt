package com.blife_os.bisto.ui.insights

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BudgetMath
import com.blife_os.bisto.core.DayCount
import com.blife_os.bisto.core.SleepStats
import com.blife_os.bisto.core.TimeAggregator
import com.blife_os.bisto.core.WeeklyReviewBuilder
import com.blife_os.bisto.core.WeeklySummary
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.SectionHeader
import com.blife_os.bisto.ui.theme.BlifePalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class InsightsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BlifeApplication
    val today: LocalDate = LocalDate.now()

    private val _summary = MutableStateFlow<WeeklySummary?>(null)
    val summary: StateFlow<WeeklySummary?> = _summary.asStateFlow()

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val (start, end) = WeeklyReviewBuilder.weekOf(today)
            val done = app.database.taskDao().countsPerDay(TaskStatus.DONE, today.minusDays(84))
                .map { DayCount(it.date, it.total) }
            val rolled = app.database.taskDao().rolledBetween(TaskStatus.TODO, start, end)
            val minutes = com.blife_os.bisto.core.TimeMath.totalMinutes(
                app.timeRepository.sessions(start, end).map { it.startedAt to (it.endedAt ?: it.startedAt) }
            )
            val nights = app.sleepRepository.nights(
                app.database.sleepLogDao().listBetween(start, end)
            )
            val sleepAverage = SleepStats.averageMinutes(nights)
            val spent = app.moneyRepository.summary(YearMonth.now()).spentMinor
            val achievements = app.database.achievementDao().listAll()
                .count { !it.date.isBefore(start) && !it.date.isAfter(end) }
            _summary.value = WeeklyReviewBuilder.build(
                today = today,
                donePerDay = done,
                rolledCount = rolled,
                minutesTracked = minutes,
                sleepAverageMinutes = sleepAverage,
                spentMinor = spent,
                achievements = achievements
            )
        }
    }

    fun exportJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(app.backupRepository.exportJson())
            _message.value = R.string.insights_export_ready
        }
    }

    fun exportMarkdown(onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(app.backupRepository.exportMarkdown())
            _message.value = R.string.insights_export_ready
        }
    }

    fun importJson(text: String) {
        viewModelScope.launch {
            val count = runCatching { app.backupRepository.importJson(text) }.getOrDefault(0)
            _message.value = R.string.insights_import_done
            refresh()
            if (count == 0) _message.value = R.string.insights_import_empty
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}

@Composable
fun InsightsScreen(onBack: () -> Unit, viewModel: InsightsViewModel = viewModel()) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(message) {
        val resId = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(resId))
        viewModel.consumeMessage()
    }

    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = pendingExport
        if (uri != null && text != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
        }
        pendingExport = null
    }
    val openFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            if (text != null) viewModel.importJson(text)
        }
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.insights_title),
                subtitle = stringResource(R.string.insights_subtitle),
                onBack = onBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
            item {
                SectionHeader(stringResource(R.string.insights_heatmap))
                Heatmap(summary?.heatmap.orEmpty())
            }
            item {
                SectionHeader(stringResource(R.string.insights_week))
                val week = summary
                if (week != null) {
                    RowLine(stringResource(R.string.insights_tasks_done), week.tasksDone.toString())
                    RowLine(stringResource(R.string.insights_rolled), week.tasksRolled.toString())
                    RowLine(stringResource(R.string.insights_tracked), TimeAggregator.formatTotal(week.minutesTracked))
                    RowLine(stringResource(R.string.insights_sleep), SleepStats.formatDuration(week.sleepAverageMinutes))
                    RowLine(stringResource(R.string.insights_spent), BudgetMath.formatMoney(week.spentMinor))
                    RowLine(stringResource(R.string.insights_achievements), week.achievements.toString())
                }
            }
            item {
                SectionHeader(stringResource(R.string.insights_backup))
                Text(
                    text = stringResource(R.string.insights_backup_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = {
                        viewModel.exportJson { text ->
                            pendingExport = text
                            saveFile.launch("blife-backup.json")
                        }
                    }) { Text(stringResource(R.string.insights_export_json)) }
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(onClick = {
                        viewModel.exportMarkdown { text ->
                            pendingExport = text
                            saveFile.launch("blife-backup.md")
                        }
                    }) { Text(stringResource(R.string.insights_export_md)) }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = { openFile.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                    Text(stringResource(R.string.insights_import))
                }
            }
        }
    }
}

@Composable
private fun RowLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun Heatmap(days: List<DayCount>) {
    val accent = BlifePalette.Accent
    val empty = BlifePalette.SurfaceRaised
    val max = maxOf(days.maxOfOrNull { it.total } ?: 0, 1)
    Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
        if (days.isEmpty()) return@Canvas
        val cell = size.width / (days.size.coerceAtLeast(1) + 1f)
        val gap = cell * 0.18f
        days.forEachIndexed { index, day ->
            val intensity = day.total.toFloat() / max
            val color = if (day.total == 0) empty else accent.copy(alpha = 0.25f + 0.75f * intensity)
            drawRect(
                color = color,
                topLeft = Offset(cell * (index + 0.5f), 0f),
                size = Size(cell - gap, size.height)
            )
        }
    }
}
