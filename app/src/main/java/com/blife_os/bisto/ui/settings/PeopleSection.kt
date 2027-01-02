package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.RelationTags
import com.blife_os.bisto.core.TagProblem
import com.blife_os.bisto.data.entity.RelationTagEntity
import com.blife_os.bisto.ui.components.Dot
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import com.blife_os.bisto.ui.components.tagColour
import com.blife_os.bisto.ui.people.PeopleViewModel

/**
 * The profile switches and the relationship tags.
 *
 * The three switches are separate on purpose: the date, the Hijri line and the birthday each go on
 * and off on their own, and turning one off leaves the other two exactly as they were.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeopleSection(
    viewModel: SettingsViewModel,
    peopleViewModel: PeopleViewModel = viewModel()
) {
    val display by viewModel.profileDisplay.collectAsStateWithLifecycle()
    val tags by peopleViewModel.tags.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var colour by remember { mutableStateOf(RelationTags.COLOURS.first()) }
    var pickingTag by remember { mutableStateOf<RelationTagEntity?>(null) }
    var pickingNew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RelationTagEntity?>(null) }

    SettingsSection(title = stringResource(R.string.settings_profile_lines)) {
        SettingsSwitchRow(
            title = stringResource(R.string.profile_show_date),
            checked = display.showDate
        ) { on -> viewModel.updateProfileDisplay { it.copy(showDate = on) } }
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.profile_show_hijri),
            checked = display.showHijri
        ) { on -> viewModel.updateProfileDisplay { it.copy(showHijri = on) } }
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.profile_show_birthday),
            checked = display.showBirthday
        ) { on -> viewModel.updateProfileDisplay { it.copy(showBirthday = on) } }
    }

    SettingsSection(title = stringResource(R.string.person_tags_title)) {
    tags.forEach { tag ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Dot(color = tagColour(tag.colour), size = 10)
            Spacer(Modifier.width(8.dp))
            Text(text = tag.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                RelationTags.COLOURS.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(tagColour(hex))
                            .clickable { peopleViewModel.updateTag(tag.copy(colour = hex)) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (RelationTags.colourOf(tag.colour) == hex) {
                            Text(text = "\u2713", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }
            TextButton(onClick = { pickingTag = tag }) {
                Text(stringResource(R.string.color_custom))
            }
            TextButton(onClick = { deleting = tag }) {
                Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (tags.isEmpty()) {
        Text(
            text = stringResource(R.string.person_tag_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val problem = RelationTags.problem(name, tags.map { it.name })
    val support: (@Composable () -> Unit)? = if (problem == TagProblem.DUPLICATE) {
        { Text(stringResource(R.string.tag_duplicate)) }
    } else {
        null
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.tags_name)) },
            isError = name.isNotBlank() && problem != null,
            supportingText = support,
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = {
                peopleViewModel.addTag(name, colour)
                name = ""
            },
            enabled = problem == null
        ) { Text(stringResource(R.string.tags_add)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        RelationTags.COLOURS.forEach { hex ->
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(tagColour(hex))
                    .clickable { colour = hex },
                contentAlignment = Alignment.Center
            ) {
                if (hex == colour) {
                    Text(text = "\u2713", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
    TextButton(onClick = { pickingNew = true }) {
        Text(stringResource(R.string.color_custom))
    }
    SettingsNote(stringResource(R.string.person_tags_note))
    }

    pickingTag?.let { tag ->
        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
            title = tag.name,
            initial = RelationTags.colourOf(tag.colour),
            sampleColors = RelationTags.COLOURS,
            onDismiss = { pickingTag = null },
            onDone = { chosen ->
                pickingTag = null
                chosen?.let { peopleViewModel.updateTag(tag.copy(colour = it)) }
            }
        )
    }
    if (pickingNew) {
        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
            title = stringResource(R.string.color_custom),
            initial = colour,
            sampleColors = RelationTags.COLOURS,
            onDismiss = { pickingNew = false },
            onDone = { chosen ->
                pickingNew = false
                chosen?.let { colour = it }
            }
        )
    }

    deleting?.let { tag ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tag.name) },
            text = { Text(stringResource(R.string.person_tag_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    peopleViewModel.deleteTag(tag)
                    deleting = null
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
