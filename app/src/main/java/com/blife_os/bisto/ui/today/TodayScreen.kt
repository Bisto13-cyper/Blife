package com.blife_os.bisto.ui.today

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader
import com.blife_os.bisto.ui.components.TaskRow
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    onAddTask: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenReview: () -> Unit,
    viewModel: TodayViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(message) {
        val resId = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(resId))
        viewModel.consumeMessage()
    }

    val dateLabel = remember(state.today) {
        state.today.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
    }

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
        containerColor = MaterialTheme.colorScheme.background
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
            if (state.overdue.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.section_overdue)) }
                items(items = state.overdue, key = { "overdue-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) }
                    )
                }
                item { HorizontalDivider(color = MaterialTheme.colorScheme.outline) }
            }

            item { SectionHeader(stringResource(R.string.section_tasks)) }
            if (state.tasks.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.today_empty_title),
                        body = stringResource(R.string.today_empty_body)
                    )
                }
            } else {
                items(items = state.tasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        meta = taskMeta(task),
                        onToggle = { viewModel.toggle(task) },
                        onClick = { onOpenTask(task.id) }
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
