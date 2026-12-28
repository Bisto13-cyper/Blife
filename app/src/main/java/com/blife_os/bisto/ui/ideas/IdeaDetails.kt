package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.core.RelatedItemsSource
import com.blife_os.bisto.core.RelationKind
import com.blife_os.bisto.core.RelationRef
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.ui.components.RelatedItemsSection
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsCardGroup
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Status label shared by shelf, board, details and the legacy goals screen. */
@Composable
fun ideaStatusLabel(status: IdeaStatus): String = stringResource(
    when (status) {
        IdeaStatus.IDEA -> R.string.idea_status_idea
        IdeaStatus.PLANNED -> R.string.idea_status_planned
        IdeaStatus.STARTED -> R.string.idea_status_started
        IdeaStatus.DONE -> R.string.idea_status_done
        IdeaStatus.PARKED -> R.string.idea_status_parked
    }
)

@Composable
fun ideaPriorityLabel(priority: Priority): String = stringResource(
    when (priority) {
        Priority.LOW -> R.string.priority_low
        Priority.NORMAL -> R.string.priority_normal
        Priority.HIGH -> R.string.priority_high
        Priority.URGENT -> R.string.priority_urgent
    }
)

fun formatIdeaMoment(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.getDefault()))

/**
 * Everything about an idea that is not its page: status, priority, kind, reminder,
 * dates, related items, and turning it into a note. All fields optional; changing one
 * writes only that column.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaDetailsSheet(
    idea: IdeaEntity,
    relatedSource: RelatedItemsSource,
    onStatus: (IdeaStatus) -> Unit,
    onMoveToDone: () -> Unit = { onStatus(IdeaStatus.DONE) },
    onRestore: () -> Unit = { onStatus(IdeaStatus.IDEA) },
    onPriority: (Priority) -> Unit,
    onReminder: (Long?) -> Unit,
    onPromote: () -> Unit,
    onConvert: (IdeaWorkflows.ConvertMode) -> Unit,
    onDismiss: () -> Unit,
    onOpenRelated: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null
) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }
    var converting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(
                when (idea.kind) {
                    IdeaKind.ONE_LINE -> R.string.idea_kind_one_line
                    IdeaKind.TODO -> R.string.idea_kind_todo
                    IdeaKind.FULL -> R.string.idea_kind_full
                }
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (idea.kind != IdeaKind.FULL) {
            TextButton(onClick = onPromote) {
                Text(stringResource(R.string.idea_promote))
            }
        }

        SettingsSection(title = stringResource(R.string.idea_details)) {
        SettingsLabelledContent(title = stringResource(R.string.idea_status_label)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            // Done is the archive, not a status chip: it has its own
            // action below, with restore when already archived.
            IdeaStatus.entries
                .filter { it != IdeaStatus.DONE }
                .forEach { status ->
                FilterChip(
                    selected = idea.status == status,
                    onClick = { onStatus(status) },
                    label = { Text(ideaStatusLabel(status)) },
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }

        }
        SettingsDivider()
        if (idea.status == IdeaStatus.DONE) {
            SettingsActionRow(
                title = stringResource(R.string.ideas_done_restore),
                body = idea.completedAt?.let {
                    stringResource(
                        R.string.ideas_done_completed_on,
                        formatIdeaMoment(it)
                    )
                },
                onClick = onRestore
            )
        } else {
            SettingsActionRow(
                title = stringResource(R.string.ideas_done_move),
                body = stringResource(R.string.settings_ideas_done_body),
                onClick = onMoveToDone
            )
        }
        SettingsDivider()
        SettingsLabelledContent(title = stringResource(R.string.idea_priority_label)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Priority.entries.forEach { priority ->
                FilterChip(
                    selected = idea.priority == priority,
                    onClick = { onPriority(priority) },
                    label = { Text(ideaPriorityLabel(priority)) },
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }

        }
        SettingsDivider()
        SettingsLabelledContent(title = stringResource(R.string.idea_reminder_label)) {
        Text(
            text = idea.reminderAt?.let { formatIdeaMoment(it) }
                ?: stringResource(R.string.idea_reminder_none),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            FilterChip(
                selected = false,
                onClick = {
                    val at = LocalDate.now().plusDays(1).atTime(LocalTime.of(9, 0))
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onReminder(at)
                },
                label = { Text(stringResource(R.string.idea_reminder_tomorrow)) },
                modifier = Modifier.padding(end = 6.dp)
            )
            FilterChip(
                selected = false,
                onClick = {
                    val at = LocalDate.now().plusDays(7).atTime(LocalTime.of(9, 0))
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onReminder(at)
                },
                label = { Text(stringResource(R.string.idea_reminder_week)) },
                modifier = Modifier.padding(end = 6.dp)
            )
            FilterChip(
                selected = false,
                onClick = { pickingDate = true },
                label = { Text(stringResource(R.string.idea_reminder_pick)) },
                modifier = Modifier.padding(end = 6.dp)
            )
            if (idea.reminderAt != null) {
                FilterChip(
                    selected = false,
                    onClick = { onReminder(null) },
                    label = { Text(stringResource(R.string.idea_reminder_clear)) }
                )
            }
        }

        }
        }

        Spacer(Modifier.size(14.dp))
        RelatedItemsSection(
            ref = RelationRef(RelationKind.IDEA, idea.stableId),
            source = relatedSource,
            onOpen = onOpenRelated
        )

        SettingsNote(
            stringResource(R.string.idea_created, formatIdeaMoment(idea.createdAt)) +
                "\n" + stringResource(R.string.idea_modified, formatIdeaMoment(idea.updatedAt))
        )

        Spacer(Modifier.size(14.dp))
        SettingsCardGroup {
            SettingsActionRow(
                title = stringResource(R.string.idea_convert_note),
                onClick = { converting = true }
            )
        }
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.common_cancel))
        }
        Spacer(Modifier.size(16.dp))
    }

    if (pickingDate) {
        val initial = idea.reminderAt ?: System.currentTimeMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickedDate = pickerState.selectedDateMillis?.let { millis ->
                        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickingDate = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    pickedDate?.let { date ->
        val existing = idea.reminderAt?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
        } ?: LocalTime.of(9, 0)
        val timeState = rememberTimePickerState(
            initialHour = existing.hour,
            initialMinute = existing.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickedDate = null },
            title = { Text(stringResource(R.string.reminder_time_title)) },
            text = { TimeInput(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val at = date.atTime(timeState.hour, timeState.minute)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onReminder(at)
                    pickedDate = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { pickedDate = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (converting) {
        AlertDialog(
            onDismissRequest = { converting = false },
            title = { Text(stringResource(R.string.idea_convert_note)) },
            text = {
                Column {
                    Text(stringResource(R.string.idea_convert_copy_body))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.idea_convert_move_body))
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        converting = false
                        onConvert(IdeaWorkflows.ConvertMode.COPY)
                    }) { Text(stringResource(R.string.idea_convert_copy)) }
                    TextButton(onClick = {
                        converting = false
                        onConvert(IdeaWorkflows.ConvertMode.MOVE)
                    }) { Text(stringResource(R.string.idea_convert_move)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { converting = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
