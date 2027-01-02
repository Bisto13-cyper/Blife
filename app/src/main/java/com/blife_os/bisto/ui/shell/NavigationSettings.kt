package com.blife_os.bisto.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.navigation.MainMode
import com.blife_os.bisto.core.engines.navigation.NavMode
import com.blife_os.bisto.core.engines.navigation.NavigationConfig
import com.blife_os.bisto.core.engines.sections.SectionCapability
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsSection

/**
 * Navigation & Main settings (app-wide level): presets for simple
 * editing, and full flexibility underneath — every slot, More entry
 * order/visibility, side navigation, start section, Main mode and
 * custom names. Changes apply immediately and persist; hiding never
 * deletes a section.
 */
@Composable
fun NavigationSettingsSection() {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val stored by preferences.navConfig.collectAsStateWithLifecycle()
    val knownIds = remember { BlifeSectionRegistry.all().map { it.id }.toSet() }
    val config = remember(stored) {
        val base = if (stored.slots.all { it == null } && stored.moreEntries.isEmpty()) {
            defaultNavigationConfig()
        } else stored
        base.validated(knownIds, moreEligibleIds = moreEligibleIds())
    }
    fun update(next: NavigationConfig) =
        preferences.setNavConfig(next.validated(knownIds, moreEligibleIds = moreEligibleIds()))

    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    var pickingStart by remember { mutableStateOf(false) }

    SettingsSection(title = stringResource(R.string.nav_preset)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            navigationPresets().take(3).forEach { preset ->
                FilterChip(
                    selected = config.slots == preset.config.slots &&
                        config.mode == preset.config.mode,
                    onClick = { update(preset.config.copy(
                        lastMainMode = config.lastMainMode,
                        customLabels = config.customLabels
                    )) },
                    label = { Text(preset.titleEn) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            navigationPresets().drop(3).forEach { preset ->
                FilterChip(
                    selected = config.slots == preset.config.slots &&
                        config.mode == preset.config.mode,
                    onClick = { update(preset.config.copy(
                        lastMainMode = config.lastMainMode,
                        customLabels = config.customLabels
                    )) },
                    label = { Text(preset.titleEn) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
    Spacer(Modifier.size(12.dp))

    SettingsSection(title = stringResource(R.string.nav_mode)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            FilterChip(
                selected = config.mode == NavMode.MAIN_PLUS_4,
                onClick = { update(config.copy(mode = NavMode.MAIN_PLUS_4)) },
                label = { Text(stringResource(R.string.nav_mode_4)) },
                modifier = Modifier.padding(end = 8.dp)
            )
            FilterChip(
                selected = config.mode == NavMode.MAIN_PLUS_3_MORE,
                onClick = { update(config.copy(mode = NavMode.MAIN_PLUS_3_MORE)) },
                label = { Text(stringResource(R.string.nav_mode_more)) }
            )
        }
        config.slots.forEachIndexed { index, sectionId ->
            SettingsDivider()
            val def = sectionId?.let { BlifeSectionRegistry.byId(it) }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable { pickingSlot = index }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.nav_slot, index + 1),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        def?.let {
                            config.labelFor(it.id, stringResource(sectionLabelRes(it)))
                        } ?: stringResource(R.string.nav_slot_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (def != null) {
                    Icon(sectionIcon(def), contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                }
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            if (def != null) {
                var label by remember(def.id, config.customLabels[def.id]) {
                    mutableStateOf(config.customLabels[def.id].orEmpty())
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { value ->
                        label = value
                        update(config.copy(
                            customLabels = config.customLabels +
                                (def.id to value)
                        ))
                    },
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text(stringResource(R.string.nav_custom_label)) },
                    singleLine = true
                )
            }
        }
    }
    Spacer(Modifier.size(12.dp))

    SettingsSection(title = stringResource(R.string.nav_more_entries)) {
        config.moreEntries.forEachIndexed { index, id ->
            val def = BlifeSectionRegistry.byId(id) ?: return@forEachIndexed
            if (index > 0) SettingsDivider()
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(sectionIcon(def), contentDescription = null)
                Spacer(Modifier.size(12.dp))
                Text(
                    stringResource(sectionLabelRes(def)),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge
                )
                TextButton(onClick = { update(config.moveMore(index, index - 1)) }) {
                    Text(stringResource(R.string.nav_move_up))
                }
                TextButton(onClick = { update(config.moveMore(index, index + 1)) }) {
                    Text(stringResource(R.string.nav_move_down))
                }
                TextButton(onClick = {
                    update(config.withMoreHidden(id, id !in config.moreHidden))
                }) {
                    Text(
                        stringResource(
                            if (id in config.moreHidden) R.string.nav_show
                            else R.string.nav_hide
                        )
                    )
                }
            }
        }
    }
    Spacer(Modifier.size(12.dp))

    SettingsSection(title = stringResource(R.string.nav_side)) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.nav_side),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    stringResource(R.string.nav_side_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = config.sideEnabled,
                onCheckedChange = { update(config.copy(sideEnabled = it)) }
            )
        }
        SettingsDivider()
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable { pickingStart = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.nav_start),
                    style = MaterialTheme.typography.bodyLarge
                )
                val startDef = BlifeSectionRegistry.byId(config.startSectionId)
                Text(
                    startDef?.let { stringResource(sectionLabelRes(it)) } ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        SettingsDivider()
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                stringResource(R.string.nav_main_mode),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                stringResource(R.string.nav_main_mode_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            Row {
                MainMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.lastMainMode == mode,
                        onClick = { update(config.copy(lastMainMode = mode)) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        MainMode.DASHBOARD -> R.string.mode_dashboard
                                        MainMode.ORBIT -> R.string.mode_orbit
                                        MainMode.ROOM -> R.string.mode_room
                                    }
                                )
                            )
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
        }
        SettingsDivider()
        TextButton(
            onClick = { update(defaultNavigationConfig()) },
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(stringResource(R.string.nav_restore))
        }
    }

    pickingSlot?.let { index ->
        SectionPickerDialog(
            title = stringResource(R.string.nav_slot, index + 1),
            allowEmpty = true,
            candidates = BlifeSectionRegistry
                .withCapability(SectionCapability.BOTTOM_SLOT),
            onDismiss = { pickingSlot = null },
            onPick = { id ->
                update(config.withSlot(index, id))
                pickingSlot = null
            }
        )
    }
    if (pickingStart) {
        SectionPickerDialog(
            title = stringResource(R.string.nav_start),
            allowEmpty = false,
            candidates = BlifeSectionRegistry.all()
                .filter { it.isMain || it.can(SectionCapability.BOTTOM_SLOT) },
            onDismiss = { pickingStart = false },
            onPick = { id ->
                if (id != null) update(config.copy(startSectionId = id))
                pickingStart = false
            }
        )
    }
}

@Composable
private fun SectionPickerDialog(
    title: String,
    allowEmpty: Boolean,
    candidates: List<com.blife_os.bisto.core.engines.sections.SectionDef>,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                if (allowEmpty) {
                    item {
                        Text(
                            stringResource(R.string.nav_slot_empty),
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onPick(null) }
                                .padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                items(candidates, key = { it.id }) { def ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onPick(def.id) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(sectionIcon(def), contentDescription = null)
                        Spacer(Modifier.size(14.dp))
                        Text(
                            stringResource(sectionLabelRes(def)),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.nav_close))
            }
        }
    )
}
