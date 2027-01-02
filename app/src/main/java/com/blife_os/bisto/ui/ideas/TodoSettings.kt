package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.TodoCompletedStyle
import com.blife_os.bisto.core.TodoDefaults
import com.blife_os.bisto.core.TodoMarker
import com.blife_os.bisto.core.TodoReminderPreset
import com.blife_os.bisto.core.TodoSort
import com.blife_os.bisto.ui.components.SettingsColorRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import kotlin.math.roundToInt

/**
 * To-do's own settings (ownership spec §1.1): opened from the To-do
 * interface itself, never nested in a Note/Idea page. Scope: To-do only.
 * New lists snapshot these defaults; existing lists are never rewritten.
 */
@Composable
fun TodoSettingsContent(
    defaults: TodoDefaults,
    onDefaults: (TodoDefaults) -> Unit
) {
    fun update(block: (TodoDefaults) -> TodoDefaults) =
        onDefaults(block(defaults))

    SettingsSection(
        stringResource(R.string.settings_cat_todo),
        stringResource(R.string.settings_todo_defaults_note)
    ) {
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_marker)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoMarker.CHECKBOX to R.string.settings_marker_checkbox,
                    TodoMarker.SQUARE to R.string.settings_marker_square,
                    TodoMarker.CIRCLE to R.string.settings_marker_circle,
                    TodoMarker.DIAMOND to R.string.settings_marker_diamond
                ).forEach { (marker, label) ->
                    FilterChip(
                        selected = defaults.marker == marker,
                        onClick = { update { it.copy(marker = marker) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsColorRow(
            title = stringResource(R.string.settings_todo_text_color),
            value = defaults.textColor,
            valueLabel = defaults.textColor
                ?: stringResource(R.string.settings_value_auto),
            allowClear = true,
            clearLabel = stringResource(R.string.settings_value_auto),
            onValueChange = { chosen -> update { it.copy(textColor = chosen) } }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_completed)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoCompletedStyle.STRIKETHROUGH_DIM to
                        R.string.settings_completed_strike_dim,
                    TodoCompletedStyle.STRIKETHROUGH to
                        R.string.settings_completed_strike,
                    TodoCompletedStyle.DIM to R.string.settings_completed_dim,
                    TodoCompletedStyle.PLAIN to R.string.settings_completed_plain
                ).forEach { (style, label) ->
                    FilterChip(
                        selected = defaults.completedStyle == style,
                        onClick = { update { it.copy(completedStyle = style) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        var spacingDraft by remember(defaults.taskSpacingDp) {
            mutableFloatStateOf(defaults.taskSpacingDp.toFloat())
        }
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_spacing) +
                " · " + spacingDraft.roundToInt()
        ) {
            Slider(
                value = spacingDraft,
                onValueChange = { spacingDraft = it },
                onValueChangeFinished = {
                    update { it.copy(taskSpacingDp = spacingDraft.roundToInt()) }
                },
                valueRange = TodoDefaults.MIN_SPACING_DP.toFloat()..
                    TodoDefaults.MAX_SPACING_DP.toFloat(),
                steps = TodoDefaults.MAX_SPACING_DP -
                    TodoDefaults.MIN_SPACING_DP - 1
            )
        }
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_sort)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoSort.MANUAL to R.string.settings_sort_manual,
                    TodoSort.COMPLETED_LAST to R.string.settings_sort_completed_last,
                    TodoSort.COMPLETED_FIRST to
                        R.string.settings_sort_completed_first
                ).forEach { (sort, label) ->
                    FilterChip(
                        selected = defaults.sort == sort,
                        onClick = { update { it.copy(sort = sort) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    }

    SettingsSection(
        stringResource(R.string.settings_todo_reminders),
        stringResource(R.string.settings_todo_defaults_note)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_todo_reminders),
            checked = defaults.remindersEnabled,
            onCheckedChange = { on -> update { it.copy(remindersEnabled = on) } }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_reminder_preset)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoReminderPreset.NONE to R.string.settings_preset_none,
                    TodoReminderPreset.TODAY_EVENING to
                        R.string.settings_preset_evening,
                    TodoReminderPreset.TOMORROW_MORNING to
                        R.string.settings_preset_tomorrow,
                    TodoReminderPreset.NEXT_WEEK to R.string.settings_preset_week
                ).forEach { (preset, label) ->
                    FilterChip(
                        selected = defaults.reminderPreset == preset,
                        onClick = { update { it.copy(reminderPreset = preset) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsNote(stringResource(R.string.settings_todo_notification_note))
    }
}

