package com.blife_os.bisto.ui.task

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.SectionHeader
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    taskId: Long,
    onDone: () -> Unit,
    viewModel: TaskEditorViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(taskId) { viewModel.load(taskId) }
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(if (state.isEditing) R.string.edit_task else R.string.add_task),
                onBack = onDone,
                extraActions = {
                    if (state.isEditing) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete_task),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.task_title_label)) },
                singleLine = true
            )
            Spacer(Modifier.size(10.dp))
            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::setNotes,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.task_notes_label)) },
                minLines = 3
            )

            SectionHeader(stringResource(R.string.task_date_label))
            OutlinedButton(onClick = { showDatePicker = true }) {
                Text(state.date.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())))
            }

            SectionHeader(stringResource(R.string.task_priority_label))
            ChipRow {
                Priority.entries.forEach { priority ->
                    FilterChip(
                        selected = state.priority == priority,
                        onClick = { viewModel.setPriority(priority) },
                        label = { Text(priorityLabel(priority)) }
                    )
                }
            }

            SectionHeader(stringResource(R.string.task_kind_label))
            ChipRow {
                listOf(TaskKind.TASK, TaskKind.HABIT).forEach { kind ->
                    FilterChip(
                        selected = state.kind == kind,
                        onClick = { viewModel.setKind(kind) },
                        label = { Text(kindLabel(kind)) }
                    )
                }
            }

            if (state.isEditing) {
                SectionHeader(stringResource(R.string.task_status_label))
                ChipRow {
                    listOf(TaskStatus.TODO, TaskStatus.DONE, TaskStatus.SKIPPED).forEach { status ->
                        FilterChip(
                            selected = state.status == status,
                            onClick = { viewModel.setStatus(status) },
                            label = { Text(statusLabel(status)) }
                        )
                    }
                }
            }

            SectionHeader(stringResource(R.string.task_recurrence_label))
            ChipRow {
                RecurrenceType.entries.forEach { type ->
                    FilterChip(
                        selected = state.recurrenceType == type,
                        onClick = { viewModel.setRecurrenceType(type) },
                        label = { Text(recurrenceLabel(type)) }
                    )
                }
            }

            if (state.recurrenceType == RecurrenceType.WEEKLY) {
                Spacer(Modifier.size(8.dp))
                ChipRow {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = state.weekdays.contains(day),
                            onClick = { viewModel.toggleWeekday(day) },
                            label = { Text(weekdayLabel(day)) }
                        )
                    }
                }
            }

            if (state.recurrenceType == RecurrenceType.CYCLE) {
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = state.cycleSteps,
                    onValueChange = viewModel::setCycleSteps,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.cycle_steps_label)) },
                    placeholder = { Text(stringResource(R.string.cycle_steps_hint)) }
                )
                Text(
                    text = stringResource(R.string.cycle_steps_help),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            SectionHeader(stringResource(R.string.task_reminder_label))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = state.reminderEnabled, onCheckedChange = { viewModel.toggleReminder() })
                Spacer(Modifier.size(12.dp))
                if (state.reminderEnabled) {
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Text(String.format(Locale.US, "%02d:%02d", state.reminderHour, state.reminderMinute))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.reminder_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionHeader(stringResource(R.string.task_checklist_label))
            state.checklist.forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = item.done, onCheckedChange = { viewModel.toggleChecklistItem(index) })
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.removeChecklistItem(index) }) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.newChecklistText,
                    onValueChange = viewModel::setNewChecklistText,
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.checklist_add_hint)) },
                    singleLine = true
                )
                IconButton(onClick = viewModel::addChecklistItem) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.checklist_add))
                }
            }

            state.errorRes?.let { resId ->
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(resId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.size(20.dp))
            Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save))
            }
            Spacer(Modifier.size(10.dp))
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel))
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        viewModel.setDate(
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        )
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = state.reminderHour,
            initialMinute = state.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.reminder_time_title)) },
            text = { TimeInput(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setReminderTime(timeState.hour, timeState.minute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_task_title)) },
            text = { Text(stringResource(R.string.delete_task_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.delete_task)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
}

@Composable
private fun priorityLabel(priority: Priority): String = when (priority) {
    Priority.LOW -> stringResource(R.string.priority_low)
    Priority.NORMAL -> stringResource(R.string.priority_normal)
    Priority.HIGH -> stringResource(R.string.priority_high)
    Priority.URGENT -> stringResource(R.string.priority_urgent)
}

@Composable
private fun kindLabel(kind: TaskKind): String = when (kind) {
    TaskKind.TASK -> stringResource(R.string.kind_task)
    TaskKind.HABIT -> stringResource(R.string.kind_habit)
    TaskKind.CYCLE -> stringResource(R.string.kind_cycle)
}

@Composable
private fun statusLabel(status: TaskStatus): String = when (status) {
    TaskStatus.TODO -> stringResource(R.string.status_todo)
    TaskStatus.DONE -> stringResource(R.string.status_done)
    TaskStatus.SKIPPED -> stringResource(R.string.status_skipped)
    TaskStatus.CANCELED -> stringResource(R.string.status_canceled)
}

@Composable
private fun recurrenceLabel(type: RecurrenceType): String = when (type) {
    RecurrenceType.NONE -> stringResource(R.string.recurrence_none)
    RecurrenceType.DAILY -> stringResource(R.string.recurrence_daily)
    RecurrenceType.WEEKLY -> stringResource(R.string.recurrence_weekly)
    RecurrenceType.CYCLE -> stringResource(R.string.recurrence_cycle)
    RecurrenceType.ROTATING_TEMPLATE -> stringResource(R.string.recurrence_rotating)
}

@Composable
private fun weekdayLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> stringResource(R.string.weekday_mon)
    DayOfWeek.TUESDAY -> stringResource(R.string.weekday_tue)
    DayOfWeek.WEDNESDAY -> stringResource(R.string.weekday_wed)
    DayOfWeek.THURSDAY -> stringResource(R.string.weekday_thu)
    DayOfWeek.FRIDAY -> stringResource(R.string.weekday_fri)
    DayOfWeek.SATURDAY -> stringResource(R.string.weekday_sat)
    DayOfWeek.SUNDAY -> stringResource(R.string.weekday_sun)
}
