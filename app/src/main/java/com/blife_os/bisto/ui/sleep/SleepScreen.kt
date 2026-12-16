package com.blife_os.bisto.ui.sleep

import android.app.Application
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SleepNight
import com.blife_os.bisto.core.SleepStats
import com.blife_os.bisto.data.entity.SleepLogEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader
import com.blife_os.bisto.ui.theme.BlifePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class SleepViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).sleepRepository
    val today: LocalDate = LocalDate.now()

    val nights: StateFlow<List<SleepLogEntity>> = repository.observeRecent(30, today)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _open = MutableStateFlow<SleepLogEntity?>(null)
    val open: StateFlow<SleepLogEntity?> = _open.asStateFlow()

    private val _range = MutableStateFlow(7)
    val range: StateFlow<Int> = _range.asStateFlow()

    private val _now = MutableStateFlow(System.currentTimeMillis())
    val now: StateFlow<Long> = _now.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                _now.value = System.currentTimeMillis()
                _open.value = repository.openNight()
                delay(30_000)
            }
        }
        viewModelScope.launch { _open.value = repository.openNight() }
    }

    fun setRange(days: Int) {
        _range.value = days
    }

    fun goingToSleep() {
        viewModelScope.launch {
            repository.startSleep()
            _open.value = repository.openNight()
        }
    }

    fun wokeUp() {
        viewModelScope.launch {
            repository.wakeUp()
            _open.value = repository.openNight()
        }
    }

    fun correct(log: SleepLogEntity, sleepAt: Long, wakeAt: Long?, note: String) {
        viewModelScope.launch { repository.correct(log.id, sleepAt, wakeAt, note) }
    }

    fun delete(log: SleepLogEntity) {
        viewModelScope.launch { repository.delete(log) }
    }
}

@Composable
fun SleepScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: SleepViewModel = viewModel()
) {
    val rows by viewModel.nights.collectAsStateWithLifecycle()
    val open by viewModel.open.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()

    val nights = remember(rows) { viewModel.let { rows.map { row -> SleepNight(row.date, row.sleepAt, row.wakeAt) } } }
    val average = remember(nights) { SleepStats.averageMinutes(nights) }
    val chart = remember(nights, range, viewModel.today) { SleepStats.lastDays(nights, viewModel.today, range) }

    var editing by remember { mutableStateOf<SleepLogEntity?>(null) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.sleep_title),
                subtitle = stringResource(R.string.sleep_average, SleepStats.formatDuration(average)),
                onBack = onBack,
                onSearch = onOpenSearch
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
                bottom = padding.calculateBottomPadding() + 24.dp
            )
        ) {
            item {
                SectionHeader(stringResource(R.string.sleep_tonight))
                if (open == null) {
                    Text(
                        text = stringResource(R.string.sleep_not_sleeping),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(10.dp))
                    Button(onClick = viewModel::goingToSleep, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sleep_going))
                    }
                } else {
                    val startedAt = open!!.sleepAt
                    Text(
                        text = stringResource(
                            R.string.sleep_since,
                            Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = SleepStats.formatDuration(SleepStats.runningMinutes(startedAt, now)),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.size(10.dp))
                    Button(onClick = viewModel::wokeUp, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sleep_woke))
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.sleep_chart))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = range == 7,
                        onClick = { viewModel.setRange(7) },
                        label = { Text(stringResource(R.string.sleep_days_7)) }
                    )
                    FilterChip(
                        selected = range == 30,
                        onClick = { viewModel.setRange(30) },
                        label = { Text(stringResource(R.string.sleep_days_30)) }
                    )
                }
                Spacer(Modifier.size(8.dp))
                SleepChart(values = chart)
            }

            item { SectionHeader(stringResource(R.string.sleep_recent)) }
            if (rows.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.sleep_empty_title),
                        body = stringResource(R.string.sleep_empty_body)
                    )
                }
            }
            items(items = rows, key = { it.id }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = timesLabel(row),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (row.wakeAt == null) stringResource(R.string.sleep_open)
                        else SleepStats.formatDuration(SleepNight(row.date, row.sleepAt, row.wakeAt).minutes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = { editing = row }) { Text(stringResource(R.string.sleep_fix)) }
                    IconButton(onClick = { viewModel.delete(row) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.sleep_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }

    editing?.let { log ->
        CorrectSleepDialog(
            log = log,
            onDismiss = { editing = null },
            onSave = { sleepAt, wakeAt, note ->
                viewModel.correct(log, sleepAt, wakeAt, note)
                editing = null
            }
        )
    }
}

private fun timesLabel(row: SleepLogEntity): String {
    val zone = ZoneId.systemDefault()
    val format = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    val sleep = Instant.ofEpochMilli(row.sleepAt).atZone(zone).format(format)
    val wake = row.wakeAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(format) } ?: "—"
    return "$sleep → $wake"
}

@Composable
private fun SleepChart(values: List<Pair<LocalDate, Int>>) {
    val accent = BlifePalette.Accent
    val muted = BlifePalette.Outline
    val maxValue = maxOf(values.maxOfOrNull { it.second } ?: 0, 60)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        if (values.isEmpty()) return@Canvas
        val gap = size.width / (values.size * 6f)
        val barWidth = (size.width - gap * (values.size + 1)) / values.size
        values.forEachIndexed { index, (_, minutes) ->
            val height = size.height * (minutes.toFloat() / maxValue)
            val x = gap + index * (barWidth + gap)
            drawRect(
                color = muted,
                topLeft = Offset(x, 0f),
                size = Size(barWidth, size.height)
            )
            drawRect(
                color = accent,
                topLeft = Offset(x, size.height - height),
                size = Size(barWidth, height)
            )
        }
    }
}

@Composable
private fun CorrectSleepDialog(
    log: SleepLogEntity,
    onDismiss: () -> Unit,
    onSave: (Long, Long?, String) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    var sleepText by remember {
        mutableStateOf(Instant.ofEpochMilli(log.sleepAt).atZone(zone).format(formatter))
    }
    var wakeText by remember {
        mutableStateOf(log.wakeAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(formatter) } ?: "")
    }
    var note by remember { mutableStateOf(log.note) }
    var invalid by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_fix_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = sleepText,
                    onValueChange = { sleepText = it },
                    label = { Text(stringResource(R.string.sleep_field_sleep)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = wakeText,
                    onValueChange = { wakeText = it },
                    label = { Text(stringResource(R.string.sleep_field_wake)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.sleep_field_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (invalid) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.sleep_bad_time),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val sleepAt = parseLocal(sleepText, zone)
                val wakeAt = parseLocal(wakeText, zone)
                if (sleepAt == null) {
                    invalid = true
                } else {
                    onSave(sleepAt, wakeAt, note)
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

private fun parseLocal(text: String, zone: ZoneId): Long? {
    if (text.isBlank()) return null
    return try {
        java.time.LocalDateTime.parse(text.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
            .atZone(zone).toInstant().toEpochMilli()
    } catch (failure: Exception) {
        null
    }
}
