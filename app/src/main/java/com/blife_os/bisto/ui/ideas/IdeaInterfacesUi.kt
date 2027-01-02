package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.IdeaInterfaces
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.core.TodoDefaults
import com.blife_os.bisto.core.TodoDefaultsCodec
import com.blife_os.bisto.core.TodoMarker
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.data.entity.IdeaEntity

/**
 * The compact faces of an idea (Round 15, item 14). A one-line idea is a
 * short text entry, not a document: no page, no title field, no document
 * controls. A to-do idea is a task list: add at the bottom, tick a task
 * where it sits. Both keep the idea's details (status, priority,
 * reminder, related, convert, promote) inside the idea, behind the same
 * Details button the full face has — item 12's rule.
 */

@Composable
private fun IdeaFaceHeader(
    label: String,
    onBack: () -> Unit,
    onDetails: () -> Unit,
    extraActions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .height(52.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.a11y_close))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        extraActions()
        TextButton(onClick = onDetails) {
            Text(stringResource(R.string.idea_details))
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** The details sheet, shared by all three faces; editing lives inside the idea. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaDetailsHost(
    idea: IdeaEntity,
    viewModel: IdeasTabViewModel,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onOpenRelated: ((EntityRef) -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        IdeaDetailsSheet(
            idea = idea,
            relatedSource = viewModel.relatedSource,
            onStatus = { viewModel.setStatus(idea.id, it) },
            onMoveToDone = { viewModel.moveToDone(idea.id) },
            onRestore = { viewModel.restoreFromDone(idea.id) },
            onPriority = { viewModel.setPriority(idea.id, it) },
            onReminder = { viewModel.setReminder(idea.id, it) },
            onPromote = {
                onDismiss()
                viewModel.promote(idea.id)
            },
            onConvert = { mode ->
                onDismiss()
                viewModel.convertToNote(idea.id, mode) { noteId ->
                    if (noteId != null && mode == IdeaWorkflows.ConvertMode.MOVE) onBack()
                }
            },
            onDismiss = onDismiss,
            onOpenRelated = onOpenRelated?.let { open ->
                { ref -> onDismiss(); open(ref) }
            }
        )
    }
}

@Composable
fun OneLineIdeaScreen(
    idea: IdeaEntity,
    viewModel: IdeasTabViewModel,
    onBack: () -> Unit,
    onOpenRelated: ((EntityRef) -> Unit)? = null
) {
    var details by remember { mutableStateOf(false) }
    var text by remember(idea.id) {
        mutableStateOf(IdeaInterfaces.oneLineText(idea.title, idea.notes))
    }
    var savedText by remember(idea.id) { mutableStateOf(text) }
    var another by remember { mutableStateOf("") }
    val added = remember { mutableStateListOf<String>() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(idea.id) { runCatching { focus.requestFocus() } }

    fun save() {
        if (text.isBlank() || text == savedText) return
        viewModel.saveOneLine(text)
        savedText = text
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        IdeaFaceHeader(
            label = stringResource(R.string.idea_kind_one_line),
            onBack = { save(); onBack() },
            onDetails = { details = true }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // The entry itself: one small field, type immediately, no title.
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.idea_capture_hint)) },
                minLines = 1,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = listOfNotNull(
                        ideaStatusLabel(idea.status),
                        ideaPriorityLabel(idea.priority)
                            .takeIf { idea.priority != Priority.NORMAL },
                        idea.reminderAt?.let { "⏰ " + formatIdeaMoment(it) }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (text == savedText && text.isNotBlank()) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.idea_capture_saved),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Button(onClick = { save() }, enabled = text.isNotBlank()) {
                        Text(stringResource(R.string.common_save))
                    }
                }
            }

            Spacer(Modifier.size(28.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.size(16.dp))
            // Quick multiple entries: each Add saves a new one-line idea in
            // the same group and clears the field for the next breath.
            Text(
                text = stringResource(R.string.idea_one_line_add_another),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = another,
                    onValueChange = { another = it },
                    label = { Text(stringResource(R.string.idea_capture_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (another.isNotBlank()) {
                            val entry = another.trim()
                            another = ""
                            viewModel.captureOneLine(entry, idea.groupId) { id ->
                                if (id != 0L) added.add(entry)
                            }
                        }
                    }),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = {
                        val entry = another.trim()
                        another = ""
                        viewModel.captureOneLine(entry, idea.groupId) { id ->
                            if (id != 0L) added.add(entry)
                        }
                    },
                    enabled = another.isNotBlank()
                ) { Text(stringResource(R.string.idea_capture_add)) }
            }
            added.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (details) {
        IdeaDetailsHost(idea, viewModel, { details = false }, onBack, onOpenRelated)
    }
}

/** A task's completion marker in the list's chosen shape. */
@Composable
private fun TodoMarkerControl(
    marker: TodoMarker,
    done: Boolean,
    onToggle: () -> Unit
) {
    if (marker == TodoMarker.CHECKBOX) {
        Checkbox(checked = done, onCheckedChange = { onToggle() })
        return
    }
    val shape = when (marker) {
        TodoMarker.SQUARE -> RoundedCornerShape(4.dp)
        TodoMarker.CIRCLE -> androidx.compose.foundation.shape.CircleShape
        TodoMarker.DIAMOND -> RoundedCornerShape(4.dp)
        TodoMarker.CHECKBOX -> RoundedCornerShape(4.dp)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .then(
                    if (marker == TodoMarker.DIAMOND) {
                        Modifier.rotate(45f)
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(
                    if (done) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    }
                )
                .border(
                    2.dp,
                    if (done) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    shape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private data class TodoRow(val pageId: Long, val task: IdeaInterfaces.TodoTask)

@Composable
fun TodoIdeaScreen(
    idea: IdeaEntity,
    viewModel: IdeasTabViewModel,
    onBack: () -> Unit,
    onOpenRelated: ((EntityRef) -> Unit)? = null
) {
    var details by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var confirmingClear by remember { mutableStateOf(false) }
    val pages by viewModel.todoPages.collectAsStateWithLifecycle()
    LaunchedEffect(idea.id) { viewModel.loadTodo(idea.id) }

    // This list's own configuration (spec §3.3): the snapshot it was
    // created with, or the current defaults for a list that predates
    // snapshots. Changing Todo defaults never rewrites this list; the
    // explicit apply action below is the only way they reach it.
    val todoLists by viewModel.todoLists.collectAsStateWithLifecycle()
    val todoDefaults by viewModel.todoDefaults.collectAsStateWithLifecycle()
    val config = todoLists[idea.stableId] ?: todoDefaults
    var confirmingApplyDefaults by remember { mutableStateOf(false) }
    var todoSettingsOpen by remember { mutableStateOf(false) }

    val rows = remember(pages, config.sort) {
        val all = pages.flatMap { (pageId, text) ->
            IdeaInterfaces.tasksIn(text).map { TodoRow(pageId, it) }
        }
        TodoDefaultsCodec.sorted(all, config.sort) { it.task.done }
    }
    val otherContent = remember(pages) { pages.any { IdeaInterfaces.hasOtherContent(it.second) } }
    val doneCount = rows.count { it.task.done }
    val addFocus = remember { FocusRequester() }

    fun add() {
        if (newTask.isBlank()) return
        viewModel.addTodo(newTask)
        newTask = ""
        runCatching { addFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        IdeaFaceHeader(
            label = stringResource(R.string.idea_kind_todo),
            onBack = onBack,
            onDetails = { details = true }
        )
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            // The list's name, edited inside the idea like everything else.
            var title by remember(idea.id) { mutableStateOf(idea.title) }
            Box {
                if (title.isEmpty()) {
                    Text(
                        text = stringResource(R.string.idea_todo_new),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        viewModel.setTitle(it)
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = MaterialTheme.typography.titleLarge.fontSize,
                        fontWeight = FontWeight.SemiBold
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.size(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (rows.isEmpty()) {
                        stringResource(R.string.idea_todo_empty)
                    } else {
                        stringResource(R.string.idea_todo_progress, doneCount, rows.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (doneCount > 0) {
                    TextButton(onClick = { confirmingClear = true }) {
                        Text(stringResource(R.string.idea_todo_clear_completed))
                    }
                }
                TextButton(onClick = { confirmingApplyDefaults = true }) {
                    Text(stringResource(R.string.settings_todo_apply_existing))
                }
                // To-do settings belong to To-do itself (§1.1): opened here,
                // from the To-do interface, not from a page's settings.
                IconButton(onClick = { todoSettingsOpen = true }) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings_cat_todo)
                    )
                }
            }
            if (otherContent) {
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.idea_todo_other_content),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { viewModel.promote(idea.id) }) {
                    Text(stringResource(R.string.idea_promote))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 12.dp, vertical = 4.dp
            )
        ) {
            items(rows, key = { it.pageId.toString() + ":" + it.task.lineIndex }) { row ->
                val key = row.pageId.toString() + ":" + row.task.lineIndex
                // The editor shows the visible words (ink markup stripped), so
                // writing an unchanged draft back would silently drop the
                // task's ink. Only a real edit is written.
                val commitEdit = {
                    if (draft != NoteInkMarkup.visible(row.task.text)) {
                        viewModel.setTodoText(row.pageId, row.task.lineIndex, draft)
                    }
                    editingKey = null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(vertical = config.taskSpacingDp.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // The marker is the completion control: tap, done, no
                    // editor. Its shape is this list's own configuration.
                    TodoMarkerControl(
                        marker = config.marker,
                        done = row.task.done,
                        onToggle = {
                            viewModel.toggleTodo(row.pageId, row.task.lineIndex)
                        }
                    )
                    if (editingKey == key) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            label = { Text(stringResource(R.string.idea_task_edit_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitEdit() }),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { commitEdit() }) {
                            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.common_save))
                        }
                    } else {
                        val shown = NoteInkMarkup.visible(row.task.text)
                        Text(
                            text = shown.ifBlank { stringResource(R.string.idea_task_edit_hint) },
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (
                                row.task.done && config.completedStyle.strikethrough
                            ) {
                                TextDecoration.LineThrough
                            } else {
                                null
                            },
                            color = when {
                                row.task.done && config.completedStyle.dim ->
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                shown.isBlank() ->
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                else -> com.blife_os.bisto.ui.components
                                    .blifeColorOrNull(config.textColor)
                                    ?: MaterialTheme.colorScheme.onBackground
                            },
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    draft = shown
                                    editingKey = key
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp)
                        )
                        IconButton(onClick = {
                            viewModel.removeTodo(row.pageId, row.task.lineIndex)
                        }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.idea_task_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Add tasks without leaving the list; focus stays for the next one.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newTask,
                onValueChange = { newTask = it },
                label = { Text(stringResource(R.string.idea_todo_add_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f).focusRequester(addFocus)
            )
            Button(onClick = { add() }, enabled = newTask.isNotBlank()) {
                Text(stringResource(R.string.idea_capture_add))
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text(stringResource(R.string.idea_todo_clear_completed)) },
            text = { Text(stringResource(R.string.idea_todo_clear_body, doneCount)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClear = false
                    viewModel.clearCompletedTodo()
                }) { Text(stringResource(R.string.idea_todo_clear_completed)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (todoSettingsOpen) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { todoSettingsOpen = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { todoSettingsOpen = false }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.a11y_close)
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_cat_todo),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TodoSettingsContent(
                    defaults = todoDefaults,
                    onDefaults = { viewModel.setTodoDefaults(it) }
                )
            }
        }
    }
    if (confirmingApplyDefaults) {
        AlertDialog(
            onDismissRequest = { confirmingApplyDefaults = false },
            title = { Text(stringResource(R.string.settings_todo_apply_existing)) },
            text = {
                Text(stringResource(R.string.settings_todo_apply_existing_body))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmingApplyDefaults = false
                    viewModel.setTodoListConfig(idea.stableId, todoDefaults)
                }) { Text(stringResource(R.string.settings_theme_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingApplyDefaults = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (details) {
        IdeaDetailsHost(idea, viewModel, { details = false }, onBack, onOpenRelated)
    }
}
