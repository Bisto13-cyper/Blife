package com.blife_os.bisto.ui.clock

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.clock.ClockScheduler
import com.blife_os.bisto.core.engines.clock.AlarmMath
import com.blife_os.bisto.core.engines.clock.AlarmTargetKind
import com.blife_os.bisto.core.engines.clock.ClockSettings
import com.blife_os.bisto.core.engines.clock.RepeatMask
import com.blife_os.bisto.core.engines.clock.StopwatchState
import com.blife_os.bisto.core.engines.clock.TimerMath
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.entity.ClockTimerEntity
import com.blife_os.bisto.data.repository.AlarmTargetOption
import com.blife_os.bisto.data.repository.ClockRepository
import com.blife_os.bisto.data.repository.NextAlarm
import com.blife_os.bisto.data.repository.toSpec
import com.blife_os.bisto.ui.components.BlifeTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Clock section (G11): alarms with purpose, timers, stopwatch, and a
 * link to the existing Pomodoro focus timer (never a duplicate).
 * Settings live here at SECTION level; each alarm carries its own
 * overrides at ITEM level.
 */
@Composable
fun ClockScreen(onBack: () -> Unit, onOpenFocus: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as BlifeApplication
    val repo = app.clockRepository
    val settings by app.preferences.clockSettings.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        BlifeTopBar(
            title = stringResource(R.string.clock_title),
            subtitle = stringResource(R.string.clock_subtitle),
            onBack = onBack
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                R.string.clock_tab_alarms, R.string.clock_tab_timers,
                R.string.clock_tab_stopwatch, R.string.clock_tab_focus,
                R.string.clock_settings
            )
            tabs.forEachIndexed { index, labelRes ->
                FilterChip(
                    selected = tab == index,
                    onClick = { tab = index },
                    label = { Text(stringResource(labelRes)) }
                )
            }
        }
        when (tab) {
            0 -> AlarmsTab(repo, settings)
            1 -> TimersTab(repo)
            2 -> StopwatchTab()
            3 -> FocusTab(onOpenFocus)
            else -> ClockSettingsTab(
                settings = settings,
                onChange = { app.preferences.setClockSettings(it) }
            )
        }
    }
}

internal fun formatClockTime(time: LocalTime, use24Hour: Boolean): String =
    time.format(
        DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")
    )

internal fun formatNextAlarm(
    next: NextAlarm,
    use24Hour: Boolean,
    now: LocalDateTime = LocalDateTime.now()
): String {
    val day = when (next.at.toLocalDate()) {
        now.toLocalDate() -> ""
        now.toLocalDate().plusDays(1) -> " · +1"
        else -> " · " + next.at.format(DateTimeFormatter.ofPattern("EEE"))
    }
    return formatClockTime(next.at.toLocalTime(), use24Hour) + day
}

/**
 * Next Alarm Everywhere: one line Main (Dashboard/Orbit/Room/list
 * twin) and the Clock screen share, fed by the repository flow.
 * Renders nothing when the user turned it off or no alarm is set
 * and [showWhenNone] is false.
 */
@Composable
fun NextAlarmLine(showWhenNone: Boolean = false) {
    val context = LocalContext.current
    val app = context.applicationContext as BlifeApplication
    val settings by app.preferences.clockSettings.collectAsStateWithLifecycle()
    val next by app.clockRepository.observeNextAlarm()
        .collectAsStateWithLifecycle(initialValue = null)
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }
    if (!settings.showNextAlarm && !showWhenNone) return
    val current = next
    when {
        current == null -> if (showWhenNone) {
            Text(
                stringResource(R.string.clock_next_alarm_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        current.snoozed -> Text(
            stringResource(
                R.string.clock_next_alarm_snoozed,
                formatClockTime(current.at.toLocalTime(), settings.use24Hour)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        else -> {
            val minutes = AlarmMath.minutesUntil(now, current.at)
            val label = current.label.takeIf { it.isNotBlank() }
            Text(
                stringResource(
                    R.string.clock_next_alarm,
                    formatNextAlarm(current, settings.use24Hour, now)
                ) + (label?.let { " · $it" } ?: "") + " · " + if (minutes < 60) {
                    stringResource(R.string.clock_in_minutes, minutes.toInt())
                } else {
                    stringResource(
                        R.string.clock_in_hours_minutes,
                        (minutes / 60).toInt(), (minutes % 60).toInt()
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionBanners() {
    val context = LocalContext.current
    // Re-check when returning from system settings.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            tick++
        }
    }
    @Suppress("UNUSED_EXPRESSION") tick
    val exactOk = ClockScheduler.canScheduleExact(context)
    val notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    val fullScreenOk = if (Build.VERSION.SDK_INT >= 34) {
        context.getSystemService(NotificationManager::class.java)
            ?.canUseFullScreenIntent() == true
    } else {
        true
    }
    Column(
        Modifier.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!exactOk) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.clock_exact_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        stringResource(R.string.clock_exact_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = {
                        context.startActivity(
                            ClockScheduler.exactAlarmSettingsIntent(context)
                        )
                    }) {
                        Text(stringResource(R.string.clock_exact_open_settings))
                    }
                }
            }
        }
        if (!notifOk || !fullScreenOk) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.clock_notif_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        stringResource(
                            if (!notifOk) R.string.clock_notif_body
                            else R.string.clock_fullscreen_body
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(
                                    Settings.EXTRA_APP_PACKAGE,
                                    context.packageName
                                )
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) {
                        Text(stringResource(R.string.clock_notif_open_settings))
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmsTab(repo: ClockRepository, settings: ClockSettings) {
    val alarms by repo.observeAlarms()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<ClockAlarmEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PermissionBanners()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) { NextAlarmLine(showWhenNone = true) }
            Button(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.clock_add_alarm))
            }
        }
        if (alarms.isEmpty()) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    stringResource(R.string.clock_no_alarms),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.clock_no_alarms_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    settings = settings,
                    onToggle = { enabled ->
                        scope.launch { repo.setAlarmEnabled(alarm.id, enabled) }
                    },
                    onEdit = { editing = alarm }
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (creating) {
        val seedEntity = remember {
            val seed = settings.newAlarm(ClockRepository.newId(), 7, 0)
            ClockAlarmEntity(
                id = seed.id, hour = seed.hour, minute = seed.minute,
                targetKind = seed.targetKind.name,
                snoozeMinutes = seed.snoozeMinutes,
                snoozeMax = seed.snoozeMax,
                gentleWake = seed.gentleWake, vibrate = seed.vibrate
            )
        }
        AlarmEditorDialog(
            initial = seedEntity,
            repo = repo,
            isNew = true,
            onDismiss = { creating = false },
            onSave = { alarm ->
                creating = false
                scope.launch { repo.saveAlarm(alarm) }
            },
            onDelete = null
        )
    }
    editing?.let { alarm ->
        AlarmEditorDialog(
            initial = alarm,
            repo = repo,
            isNew = false,
            onDismiss = { editing = null },
            onSave = { updated ->
                editing = null
                scope.launch { repo.saveAlarm(updated) }
            },
            onDelete = {
                editing = null
                scope.launch { repo.deleteAlarm(alarm.id) }
            }
        )
    }
}

@Composable
private fun AlarmCard(
    alarm: ClockAlarmEntity,
    settings: ClockSettings,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatClockTime(
                        LocalTime.of(alarm.hour, alarm.minute),
                        settings.use24Hour
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (alarm.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                val summary = listOf(
                    alarm.label,
                    repeatSummary(alarm),
                    alarm.targetTitle
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (summary.isNotBlank()) {
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (alarm.purpose.isNotBlank()) {
                    Text(
                        alarm.purpose,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (alarm.snoozedUntil > System.currentTimeMillis()) {
                    Text(
                        stringResource(
                            R.string.clock_next_alarm_snoozed,
                            formatClockTime(
                                java.time.Instant.ofEpochMilli(alarm.snoozedUntil)
                                    .atZone(java.time.ZoneId.systemDefault())
                                    .toLocalTime(),
                                settings.use24Hour
                            )
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.clock_edit_alarm)
                )
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun repeatSummary(alarm: ClockAlarmEntity): String {
    val days = RepeatMask.decode(alarm.repeatMask)
    return when {
        days.isEmpty() -> stringResource(R.string.clock_repeat_once)
        days == RepeatMask.EVERY_DAY -> stringResource(R.string.clock_repeat_daily)
        days == RepeatMask.WEEKDAYS -> stringResource(R.string.clock_repeat_weekdays)
        days == RepeatMask.WEEKEND -> stringResource(R.string.clock_repeat_weekend)
        else -> {
            // dayLabel is @Composable, so resolve the labels here in the
            // composable body — a joinToString lambda is not composable.
            val labels = mutableListOf<String>()
            for (day in days.sorted()) labels += dayLabel(day)
            labels.joinToString(" ")
        }
    }
}

@Composable
private fun dayLabel(day: DayOfWeek): String = stringResource(
    when (day) {
        DayOfWeek.MONDAY -> R.string.clock_day_mon
        DayOfWeek.TUESDAY -> R.string.clock_day_tue
        DayOfWeek.WEDNESDAY -> R.string.clock_day_wed
        DayOfWeek.THURSDAY -> R.string.clock_day_thu
        DayOfWeek.FRIDAY -> R.string.clock_day_fri
        DayOfWeek.SATURDAY -> R.string.clock_day_sat
        DayOfWeek.SUNDAY -> R.string.clock_day_sun
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmEditorDialog(
    initial: ClockAlarmEntity,
    repo: ClockRepository,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ClockAlarmEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var label by remember { mutableStateOf(initial.label) }
    var purpose by remember { mutableStateOf(initial.purpose) }
    var repeatDays by remember {
        mutableStateOf(RepeatMask.decode(initial.repeatMask))
    }
    var targetKind by remember {
        mutableStateOf(
            runCatching { AlarmTargetKind.valueOf(initial.targetKind) }
                .getOrDefault(AlarmTargetKind.NONE)
        )
    }
    var targetId by remember { mutableLongStateOf(initial.targetId) }
    var targetTitle by remember { mutableStateOf(initial.targetTitle) }
    var snoozeMinutes by remember { mutableIntStateOf(initial.snoozeMinutes) }
    var snoozeMax by remember { mutableIntStateOf(initial.snoozeMax) }
    var gentle by remember { mutableStateOf(initial.gentleWake) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    var pickingTarget by remember { mutableStateOf(false) }
    val timeState = rememberTimePickerState(
        initialHour = initial.hour, initialMinute = initial.minute,
        is24Hour = true
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(
                Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(
                        if (isNew) R.string.clock_add_alarm
                        else R.string.clock_edit_alarm
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                TimePicker(state = timeState)
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text(stringResource(R.string.clock_label)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = purpose, onValueChange = { purpose = it },
                    label = { Text(stringResource(R.string.clock_purpose)) },
                    placeholder = {
                        Text(stringResource(R.string.clock_purpose_hint))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.clock_repeat),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = repeatDays.isEmpty(),
                        onClick = { repeatDays = emptySet() },
                        label = { Text(stringResource(R.string.clock_repeat_once)) }
                    )
                    FilterChip(
                        selected = repeatDays == RepeatMask.EVERY_DAY,
                        onClick = { repeatDays = RepeatMask.EVERY_DAY },
                        label = { Text(stringResource(R.string.clock_repeat_daily)) }
                    )
                    FilterChip(
                        selected = repeatDays == RepeatMask.WEEKDAYS,
                        onClick = { repeatDays = RepeatMask.WEEKDAYS },
                        label = {
                            Text(stringResource(R.string.clock_repeat_weekdays))
                        }
                    )
                    FilterChip(
                        selected = repeatDays == RepeatMask.WEEKEND,
                        onClick = { repeatDays = RepeatMask.WEEKEND },
                        label = {
                            Text(stringResource(R.string.clock_repeat_weekend))
                        }
                    )
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day in repeatDays,
                            onClick = {
                                repeatDays = if (day in repeatDays) {
                                    repeatDays - day
                                } else {
                                    repeatDays + day
                                }
                            },
                            label = { Text(dayLabel(day)) }
                        )
                    }
                }
                Text(
                    stringResource(R.string.clock_target),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val kinds = listOf(
                        AlarmTargetKind.NONE to R.string.clock_target_none,
                        AlarmTargetKind.TASK to R.string.clock_target_task,
                        AlarmTargetKind.HABIT to R.string.clock_target_habit,
                        AlarmTargetKind.ROADMAP to R.string.clock_target_roadmap
                    )
                    kinds.forEach { (kind, labelRes) ->
                        FilterChip(
                            selected = targetKind == kind,
                            onClick = {
                                targetKind = kind
                                if (kind == AlarmTargetKind.NONE) {
                                    targetId = 0L
                                    targetTitle = ""
                                } else {
                                    pickingTarget = true
                                }
                            },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                if (targetKind != AlarmTargetKind.NONE) {
                    OutlinedButton(onClick = { pickingTarget = true }) {
                        Text(
                            targetTitle.ifBlank {
                                stringResource(R.string.clock_target_pick)
                            },
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StepperRow(
                    label = stringResource(R.string.clock_snooze_length),
                    value = snoozeMinutes,
                    onChange = { snoozeMinutes = it.coerceIn(1, 60) }
                )
                StepperRow(
                    label = stringResource(R.string.clock_snooze_max),
                    value = snoozeMax,
                    onChange = { snoozeMax = it.coerceIn(0, 10) }
                )
                SwitchRow(
                    label = stringResource(R.string.clock_gentle_wake),
                    body = stringResource(R.string.clock_gentle_wake_body),
                    checked = gentle, onChange = { gentle = it }
                )
                SwitchRow(
                    label = stringResource(R.string.clock_vibrate),
                    body = null, checked = vibrate, onChange = { vibrate = it }
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(
                                    R.string.clock_delete_alarm
                                ),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(onClick = {
                        onSave(
                            initial.copy(
                                hour = timeState.hour,
                                minute = timeState.minute,
                                label = label.trim(),
                                purpose = purpose.trim(),
                                repeatMask = RepeatMask.encode(repeatDays),
                                enabled = true,
                                targetKind = targetKind.name,
                                targetId = targetId,
                                targetTitle = targetTitle,
                                snoozeMinutes = snoozeMinutes,
                                snoozeMax = snoozeMax,
                                gentleWake = gentle,
                                vibrate = vibrate,
                                snoozesUsed = 0,
                                snoozedUntil = 0L
                            )
                        )
                    }) {
                        Text(stringResource(R.string.clock_save))
                    }
                }
            }
        }
    }

    if (pickingTarget && targetKind != AlarmTargetKind.NONE) {
        TargetPickerDialog(
            repo = repo,
            kind = targetKind,
            onDismiss = { pickingTarget = false },
            onPick = { option ->
                targetId = option.id
                targetTitle = option.title
                pickingTarget = false
            }
        )
    }
}

@Composable
private fun TargetPickerDialog(
    repo: ClockRepository,
    kind: AlarmTargetKind,
    onDismiss: () -> Unit,
    onPick: (AlarmTargetOption) -> Unit
) {
    // remember + LaunchedEffect, not produceState: the compose
    // ProduceStateDoesNotAssignValue lint check (error severity)
    // does not trace the `value =` assignment in this form and
    // failed the 0.69.3 lint job. Semantics are the same.
    var options by remember(kind) {
        mutableStateOf<List<AlarmTargetOption>?>(null)
    }
    LaunchedEffect(kind) {
        options = repo.targetOptions(kind)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.clock_target_pick)) },
        text = {
            val loaded = options
            when {
                loaded == null -> Text("…")
                loaded.isEmpty() ->
                    Text(stringResource(R.string.clock_target_empty))
                else -> LazyColumn(
                    Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(loaded, key = { it.id }) { option ->
                        Text(
                            option.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onPick(option) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun StepperRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { onChange(value - 1) }) { Text("−") }
        Text(
            value.toString(),
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedButton(onClick = { onChange(value + 1) }) { Text("+") }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    body: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (body != null) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun TimersTab(repo: ClockRepository) {
    val timers by repo.observeTimers()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var customMinutes by remember { mutableStateOf("") }
    var customLabel by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val anyRunning = timers.any { it.state == "RUNNING" }
    LaunchedEffect(anyRunning) {
        while (anyRunning) {
            delay(250)
            nowMs = System.currentTimeMillis()
        }
    }

    Column(Modifier.fillMaxSize()) {
        PermissionBanners()
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TimerMath.PRESET_MINUTES.forEach { minutes ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            scope.launch {
                                val timer = repo.saveTimer(
                                    ClockTimerEntity(
                                        id = ClockRepository.newId(),
                                        label = "",
                                        durationMs = minutes * 60_000L,
                                        remainingMs = minutes * 60_000L,
                                        position = timers.size
                                    )
                                )
                                repo.startTimer(timer.id)
                            }
                        },
                        label = { Text("$minutes") }
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = {
                        customMinutes = it.filter { ch -> ch.isDigit() }.take(4)
                    },
                    label = { Text(stringResource(R.string.clock_timer_custom)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text(stringResource(R.string.clock_timer_label)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = (customMinutes.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        val minutes = customMinutes.toIntOrNull() ?: return@Button
                        scope.launch {
                            val timer = repo.saveTimer(
                                ClockTimerEntity(
                                    id = ClockRepository.newId(),
                                    label = customLabel.trim(),
                                    durationMs = minutes * 60_000L,
                                    remainingMs = minutes * 60_000L,
                                    position = timers.size
                                )
                            )
                            repo.startTimer(timer.id)
                        }
                        customMinutes = ""
                        customLabel = ""
                    }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.clock_add_timer))
                }
            }
        }
        if (timers.isEmpty()) {
            Text(
                stringResource(R.string.clock_no_timers),
                Modifier.padding(24.dp),
                style = MaterialTheme.typography.titleMedium
            )
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(timers, key = { it.id }) { timer ->
                TimerCard(
                    timer = timer,
                    nowMs = nowMs,
                    onStart = { scope.launch { repo.startTimer(timer.id) } },
                    onPause = { scope.launch { repo.pauseTimer(timer.id) } },
                    onResume = { scope.launch { repo.resumeTimer(timer.id) } },
                    onCancel = { scope.launch { repo.cancelTimer(timer.id) } },
                    onDelete = { scope.launch { repo.deleteTimer(timer.id) } }
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun TimerCard(
    timer: ClockTimerEntity,
    nowMs: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val spec = timer.toSpec()
    val remaining = TimerMath.remaining(spec, nowMs)
    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        TimerMath.formatDuration(remaining),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    val sub = listOf(
                        timer.label,
                        TimerMath.formatDuration(timer.durationMs)
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(
                            R.string.clock_timer_delete
                        )
                    )
                }
            }
            LinearProgressIndicator(
                progress = { TimerMath.progress(spec, nowMs) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (timer.state) {
                    "RUNNING" -> OutlinedButton(onClick = onPause) {
                        Text(stringResource(R.string.clock_timer_pause))
                    }
                    "PAUSED" -> Button(onClick = onResume) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.clock_timer_resume))
                    }
                    else -> Button(onClick = onStart) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.clock_timer_start))
                    }
                }
                if (timer.state == "RUNNING" || timer.state == "PAUSED") {
                    OutlinedButton(onClick = onCancel) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.clock_timer_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchTab() {
    var state by remember { mutableStateOf(StopwatchState()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.running) {
        while (state.running) {
            delay(50)
            nowMs = System.currentTimeMillis()
        }
    }
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            TimerMath.formatStopwatch(state.elapsed(nowMs)),
            style = MaterialTheme.typography.displayLarge
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.running) {
                Button(onClick = {
                    state = state.pause(System.currentTimeMillis())
                }) {
                    Text(stringResource(R.string.clock_stopwatch_pause))
                }
                OutlinedButton(onClick = {
                    state = state.lap(System.currentTimeMillis())
                }) {
                    Text(stringResource(R.string.clock_stopwatch_lap))
                }
            } else {
                Button(onClick = {
                    state = state.start(System.currentTimeMillis())
                    nowMs = System.currentTimeMillis()
                }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.clock_stopwatch_start))
                }
                if (state.accumulatedMs > 0 || state.lapsMs.isNotEmpty()) {
                    OutlinedButton(onClick = { state = state.reset() }) {
                        Text(stringResource(R.string.clock_stopwatch_reset))
                    }
                }
            }
        }
        val splits = state.splits()
        LazyColumn(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(splits.indices.reversed().toList()) { index ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.clock_lap_number, index + 1),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        TimerMath.formatStopwatch(splits[index]),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.size(16.dp))
                    Text(
                        TimerMath.formatStopwatch(state.lapsMs[index]),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusTab(onOpenFocus: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.clock_tab_focus),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            stringResource(R.string.clock_focus_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onOpenFocus) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.clock_open_focus))
        }
    }
}

@Composable
private fun ClockSettingsTab(
    settings: ClockSettings,
    onChange: (ClockSettings) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Settings, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(R.string.clock_settings),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Text(
            stringResource(R.string.clock_settings_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StepperRow(
            label = stringResource(R.string.clock_snooze_length),
            value = settings.snoozeMinutes,
            onChange = { onChange(settings.copy(snoozeMinutes = it)) }
        )
        StepperRow(
            label = stringResource(R.string.clock_snooze_max),
            value = settings.snoozeMax,
            onChange = { onChange(settings.copy(snoozeMax = it)) }
        )
        SwitchRow(
            label = stringResource(R.string.clock_gentle_wake),
            body = stringResource(R.string.clock_gentle_wake_body),
            checked = settings.gentleWake,
            onChange = { onChange(settings.copy(gentleWake = it)) }
        )
        StepperRow(
            label = stringResource(R.string.clock_setting_gentle_ramp),
            value = settings.gentleRampSeconds,
            onChange = {
                onChange(
                    settings.copy(
                        gentleRampSeconds = it.coerceIn(0, 600)
                    )
                )
            }
        )
        SwitchRow(
            label = stringResource(R.string.clock_vibrate),
            body = null, checked = settings.vibrate,
            onChange = { onChange(settings.copy(vibrate = it)) }
        )
        Text(
            stringResource(R.string.clock_setting_default_target),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val options = listOf(
                "" to R.string.clock_target_none,
                "task" to R.string.clock_target_task,
                "habit" to R.string.clock_target_habit,
                "roadmap" to R.string.clock_target_roadmap
            )
            options.forEach { (value, labelRes) ->
                FilterChip(
                    selected = settings.defaultTargetKind == value,
                    onClick = {
                        onChange(settings.copy(defaultTargetKind = value))
                    },
                    label = { Text(stringResource(labelRes)) }
                )
            }
        }
        SwitchRow(
            label = stringResource(R.string.clock_setting_24h),
            body = null, checked = settings.use24Hour,
            onChange = { onChange(settings.copy(use24Hour = it)) }
        )
        SwitchRow(
            label = stringResource(R.string.clock_setting_show_next),
            body = null, checked = settings.showNextAlarm,
            onChange = { onChange(settings.copy(showNextAlarm = it)) }
        )
    }
}
