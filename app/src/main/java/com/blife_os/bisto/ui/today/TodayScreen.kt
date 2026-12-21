package com.blife_os.bisto.ui.today

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.Modifier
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
    viewModel: TodayViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
            BlifeTopBar(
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
                        onLongClick = if (oneThingOn) ({ viewModel.pinOneThing(task) }) else null
                    )
                }
                item { HorizontalDivider(color = MaterialTheme.colorScheme.outline) }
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
                        onLongClick = if (oneThingOn) ({ viewModel.pinOneThing(task) }) else null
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
