package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.AccentChoice
import com.blife_os.bisto.core.ThemeMode
import com.blife_os.bisto.core.ThemeResolution
import com.blife_os.bisto.core.ThemeSchedule
import com.blife_os.bisto.core.ThemeSlot
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.theme.BlifePalette

private fun formatMinute(minute: Int): String {
    val m = ThemeSchedule.normalizeStart(minute)
    return "%02d:%02d".format(m / 60, m % 60)
}

private fun modeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.DARK -> R.string.theme_mode_dark
    ThemeMode.LIGHT -> R.string.theme_mode_light
    ThemeMode.AMOLED -> R.string.theme_mode_amoled
}

private fun accentLabel(accent: AccentChoice): Int = when (accent) {
    AccentChoice.SILVER -> R.string.theme_accent_silver
    AccentChoice.BLUE -> R.string.theme_accent_blue
    AccentChoice.GREEN -> R.string.theme_accent_green
    AccentChoice.AMBER -> R.string.theme_accent_amber
    AccentChoice.RED -> R.string.theme_accent_red
    AccentChoice.NAVY -> R.string.theme_accent_navy
    AccentChoice.CRIMSON -> R.string.theme_accent_crimson
    AccentChoice.EMERALD -> R.string.theme_accent_emerald
    AccentChoice.ROSE -> R.string.theme_accent_rose
}

/**
 * The theme schedule: a list of slots, each with its own mode and accent, plus the switches for
 * the two ideas I added on top of what he asked for (follow the sun, and dimming the night slot).
 */
@Composable
fun ThemeSettingsSection(
    settings: Preferences.ThemeSettings,
    previewing: ThemeResolution?,
    onUpdate: ((Preferences.ThemeSettings) -> Preferences.ThemeSettings) -> Unit,
    onPreview: (ThemeResolution) -> Unit,
    onClearPreview: () -> Unit
) {
    var editing by remember { mutableStateOf<ThemeSlot?>(null) }
    val slots = ThemeSchedule.sorted(settings.slots)
    val issues = ThemeSchedule.issues(settings.slots)

    Text(
        text = stringResource(R.string.settings_themes_section).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp)
    )

    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.theme_schedule_switch), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.theme_schedule_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = settings.scheduleEnabled,
            onCheckedChange = { on -> onUpdate { it.copy(scheduleEnabled = on) } },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }

    if (settings.scheduleEnabled) {
        slots.forEach { slot ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { editing = slot }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMinute(slot.startMinute),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(end = 12.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(BlifePalette.accent(slot.accent))
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "${stringResource(modeLabel(slot.mode))} · ${stringResource(accentLabel(slot.accent))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        onPreview(
                            ThemeResolution(
                                mode = slot.mode,
                                accent = slot.accent,
                                slotId = slot.id,
                                slotLabel = slot.label,
                                slotStartMinute = ThemeSchedule.normalizeStart(slot.startMinute)
                            )
                        )
                    }
                ) { Text(stringResource(R.string.theme_preview)) }
            }
        }

        if (issues.contains("duplicate")) {
            Text(
                text = stringResource(R.string.theme_duplicate_warning),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        OutlinedButton(
            onClick = {
                val nextId = (settings.slots.maxOfOrNull { it.id } ?: 0) + 1
                val lastStart = slots.lastOrNull()?.startMinute ?: (6 * 60)
                val candidate = ThemeSchedule.normalizeStart(lastStart + 120)
                val start = if (settings.slots.any { ThemeSchedule.normalizeStart(it.startMinute) == candidate }) {
                    ThemeSchedule.normalizeStart(candidate + 30)
                } else candidate
                onUpdate { it.copy(slots = it.slots + ThemeSlot(id = nextId, startMinute = start)) }
            },
            modifier = Modifier.padding(vertical = 4.dp)
        ) { Text(stringResource(R.string.theme_add_slot)) }

        // My idea, not his: boundaries that follow sunrise and sunset instead of the clock.
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.theme_follow_sun), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.theme_follow_sun_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.followSun,
                onCheckedChange = { on -> onUpdate { it.copy(followSun = on) } },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    } else {
        Text(
            text = stringResource(R.string.theme_pinned_title),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            ThemeMode.entries.forEach { mode ->
                ChoiceChip(
                    text = stringResource(modeLabel(mode)),
                    selected = settings.pinnedMode == mode,
                    onClick = { onUpdate { it.copy(pinnedMode = mode) } }
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp)
        ) {
            AccentChoice.entries.forEach { accent ->
                Box(
                    modifier = Modifier
                        .size(if (settings.pinnedAccent == accent) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(BlifePalette.accent(accent))
                        .clickable { onUpdate { it.copy(pinnedAccent = accent) } }
                )
            }
        }
    }

    // My idea: a night slot can dim rather than recolour.
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.theme_dim_night), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.theme_dim_night_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = settings.nightDim,
            onCheckedChange = { on -> onUpdate { it.copy(nightDim = on) } },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }

    if (previewing != null) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(
                    R.string.theme_previewing,
                    formatMinute(previewing.slotStartMinute ?: 0)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClearPreview) { Text(stringResource(R.string.theme_back_to_schedule)) }
        }
    }

    editing?.let { slot ->
        SlotDialog(
            slot = slot,
            canDelete = settings.slots.size > 1,
            onDismiss = { editing = null },
            onChange = { updated ->
                onUpdate { current -> current.copy(slots = current.slots.map { if (it.id == updated.id) updated else it }) }
                editing = updated
            },
            onDelete = {
                onUpdate { current -> current.copy(slots = current.slots.filterNot { it.id == slot.id }) }
                editing = null
            }
        )
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SlotDialog(
    slot: ThemeSlot,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onChange: (ThemeSlot) -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(formatMinute(slot.startMinute)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.theme_slot_start),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    listOf(-60, -15, 15, 60).forEach { delta ->
                        TextButton(onClick = {
                            onChange(slot.copy(startMinute = ThemeSchedule.normalizeStart(slot.startMinute + delta)))
                        }) { Text(if (delta > 0) "+${delta}m" else "${delta}m") }
                    }
                }
                Text(
                    text = stringResource(R.string.theme_slot_mode),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        ChoiceChip(
                            text = stringResource(modeLabel(mode)),
                            selected = slot.mode == mode,
                            onClick = { onChange(slot.copy(mode = mode)) }
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.theme_slot_accent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    AccentChoice.entries.forEach { accent ->
                        Box(
                            modifier = Modifier
                                .size(if (slot.accent == accent) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(BlifePalette.accent(accent))
                                .clickable { onChange(slot.copy(accent = accent)) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            if (canDelete) {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.theme_delete_slot), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    )
}
