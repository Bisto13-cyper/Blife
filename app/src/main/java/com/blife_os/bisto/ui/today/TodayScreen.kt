package com.blife_os.bisto.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.DayBoard
import java.time.LocalDate
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader
import com.blife_os.bisto.ui.components.TaskRow
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    onAddTask: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenSettings: () -> Unit,
    /** In the shell the one top bar is the shell's (item 8). */
    embedded: Boolean = false,
    viewModel: TodayViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val week by viewModel.week.collectAsStateWithLifecycle()
    val tomorrow by viewModel.tomorrow.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val messageText by viewModel.messageText.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var captureText by remember { mutableStateOf("") }

    LaunchedEffect(message) {
        val resId = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(resId))
        viewModel.consumeMessage()
    }

    LaunchedEffect(messageText) {
        val text = messageText ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        viewModel.consumeMessageText()
    }

    val dateLabel = remember(state.today) {
        state.today.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
    }

    val oneThingOn = state.features[Feature.ONE_THING] == true
    val focus = state.focus

    Scaffold(
        topBar = {
            if (!embedded) BlifeTopBar(
                title = stringResource(R.string.today_title),
                subtitle = dateLabel,
                onSearch = onOpenSearch,
                onBlocks = onOpenBlocks,
                extraActions = {
                    IconButton(onClick = onOpenReview) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.review_title))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_action))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddTask,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_task)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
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
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            if (state.features[Feature.QUICK_CAPTURE] == true) {
                item {
                    QuickCaptureCard(
                        value = captureText,
                        onValueChange = { captureText = it },
                        onAdd = {
                            viewModel.quickAdd(captureText)
                            captureText = ""
                        }
                    )
                }
            }

            if (oneThingOn && focus != null) {
                item {
                    OneThingCard(
                        task = focus,
                        pinned = state.focusPinned,
                        onToggle = { viewModel.toggle(focus) },
                        onOpen = { onOpenTask(focus.id) },
                        onUnpin = { viewModel.unpinOneThing() }
                    )
                }
            }

            item { WeekCurve(week) }

            val hiddenId = if (oneThingOn) focus?.id else null
            val overdue = state.overdue.filter { it.id != hiddenId }
            val tasks = state.tasks.filter { it.id != hiddenId }

            if (overdue.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.section_overdue)) }
                items(items = overdue, key = { "overdue-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) },
                        onLongClick = if (oneThingOn) ({ viewModel.pinOneThing(task) }) else null,
                        trailing = { MoveToTomorrowButton { viewModel.moveToTomorrow(task) } }
                    )
                }
                item { HorizontalDivider(color = MaterialTheme.colorScheme.outline) }
            }

            // What he starred, then the day's appointments in the order they happen.
            val featured = DayBoard.featured(tasks + overdue)
            if (featured.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.section_featured)) }
                items(items = featured, key = { "featured-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) },
                        trailing = { MoveToTomorrowButton { viewModel.moveToTomorrow(task) } }
                    )
                }
            }
            val appointments = DayBoard.appointments(tasks + overdue, LocalDate.now())
            if (appointments.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.section_appointments)) }
                items(items = appointments, key = { "appt-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        meta = listOfNotNull(DayBoard.timeOf(task)) + taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) },
                        trailing = { MoveToTomorrowButton { viewModel.moveToTomorrow(task) } }
                    )
                }
            }

            item { SectionHeader(stringResource(R.string.section_tasks)) }
            if (tasks.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.today_empty_title),
                        body = stringResource(R.string.today_empty_body)
                    )
                }
            } else {
                items(items = tasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) },
                        onLongClick = if (oneThingOn) ({ viewModel.pinOneThing(task) }) else null,
                        trailing = { MoveToTomorrowButton { viewModel.moveToTomorrow(task) } }
                    )
                }
            }

            if (state.habits.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.section_habits)) }
                items(items = state.habits, key = { "habit-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) }
                    )
                }
            }

            if (tomorrow.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.section_tomorrow)) }
                items(items = tomorrow, key = { "tomorrow-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = {},
                        onClick = { onOpenTask(task.id) }
                    )
                }
            }

            item {
                Spacer(Modifier.size(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    OutlinedButton(onClick = viewModel::closeDay) {
                        Text(stringResource(R.string.close_day))
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.close_day_help),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                if (state.features[Feature.DAY_COPY] == true) {
                    OutlinedButton(
                        onClick = {
                            val text = viewModel.dayText()
                            if (text.isBlank()) {
                                viewModel.reportEmptyCopy()
                            } else {
                                clipboard.setText(AnnotatedString(text))
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.copy_day_done)
                                    )
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.copy_day))
                    }
                }
            }
        }
    }

    state.asking?.let { task ->
        WhyNotTodayDialog(
            task = task,
            onAnswer = { action, splitTitle -> viewModel.answerWhyNotToday(task, action, splitTitle) },
            onDismiss = { viewModel.dismissWhyNotToday(task) }
        )
    }
}

@Composable
private fun QuickCaptureCard(
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = stringResource(R.string.quick_capture_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            maxLines = 3,
            trailingIcon = {
                IconButton(onClick = onAdd) {
                    Icon(Icons.Filled.Send, contentDescription = stringResource(R.string.quick_capture_add))
                }
            }
        )
    }
}

@Composable
private fun OneThingCard(
    task: TaskEntity,
    pinned: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onUnpin: () -> Unit
) {
    val done = task.status == TaskStatus.DONE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = stringResource(R.string.one_thing_section).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = done,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MaterialTheme.colorScheme.outline,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                )
            )
            TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (pinned) {
                TextButton(onClick = onUnpin) {
                    Text(stringResource(R.string.one_thing_unpin), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun taskMeta(task: TaskEntity): List<String> {
    val meta = mutableListOf<String>()
    if (task.rolloverCount > 0) {
        meta += stringResource(R.string.rolled_over, task.rolloverCount)
    }
    if (task.pinned) meta += stringResource(R.string.pinned_label)
    if (task.kind == TaskKind.HABIT) meta += stringResource(R.string.kind_habit)
    if (task.ruleId != null) meta += stringResource(R.string.recurring_label)
    return meta
}

/** The small arrow that sends a task to tomorrow without opening it. */
@Composable
private fun MoveToTomorrowButton(onMove: () -> Unit) {
    IconButton(onClick = onMove) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = stringResource(R.string.task_move_tomorrow),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * The last seven days as one line: how many tasks were finished each day. A flat week reads as a
 * flat line, so a good day is visible at a glance without opening anything.
 */
@Composable
private fun WeekCurve(week: List<Pair<LocalDate, Int>>) {
    if (week.isEmpty()) return
    val line = MaterialTheme.colorScheme.primary
    val fill = line.copy(alpha = 0.16f)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.today_week_curve),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.today_week_total, week.sumOf { it.second }),
                style = MaterialTheme.typography.labelMedium,
                color = line
            )
        }
        Spacer(Modifier.size(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
            val max = (week.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
            val step = size.width / (week.size - 1).coerceAtLeast(1)
            val points = week.mapIndexed { index, (_, value) ->
                Offset(index * step, size.height - (value.toFloat() / max) * (size.height - 6f) - 3f)
            }
            val path = Path()
            points.forEachIndexed { index, point ->
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            val area = Path().apply {
                addPath(path)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(area, fill)
            drawPath(path, line, style = Stroke(width = 4f))
            points.forEach { point -> drawCircle(line, radius = 4f, center = point) }
        }
    }
}
