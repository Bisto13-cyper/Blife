package com.blife_os.bisto.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Look
import com.blife_os.bisto.core.LookNameProblem
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow

/**
 * Appearance: the looks that come with the app, the one in force, the one he builds himself, and
 * the file it travels in. A look is colours, corners, shadow depth and the speed of the small
 * movements, so switching one changes the whole app rather than a single accent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val look by viewModel.look.collectAsStateWithLifecycle()
    val saved by viewModel.savedLooks.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<Int?>(null) }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = pendingExport
        if (uri != null && text != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            message = R.string.appearance_exported
        }
        pendingExport = null
    }
    val openFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            if (text != null && Looks.isLookFile(text)) {
                val imported = Looks.decode(text)
                val free = Looks.freeName(imported.name, Looks.presets + saved)
                viewModel.saveLook(imported.copy(name = free))
                message = R.string.appearance_imported
            } else {
                message = R.string.appearance_import_failed
            }
        }
    }

    SettingsSection(title = stringResource(R.string.appearance_presets)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Looks.presets.forEach { preset ->
            FilterChip(
                selected = preset.name == look.name,
                onClick = { viewModel.setLook(preset) },
                label = { Text(preset.name) }
            )
        }
    }

    }

    SettingsSection(title = stringResource(R.string.appearance_this_look)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = look.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
            text = if (look.dark) stringResource(R.string.appearance_dark) else stringResource(R.string.appearance_light),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Switch(checked = look.dark, onCheckedChange = { viewModel.setLook(look.copy(dark = it)) })
    }
    ColourRow(stringResource(R.string.appearance_ground), look.background) { viewModel.setLook(look.copy(background = it)) }
    ColourRow(stringResource(R.string.appearance_cards), look.surface) { viewModel.setLook(look.copy(surface = it)) }
    ColourRow(stringResource(R.string.appearance_accent), look.accent) { viewModel.setLook(look.copy(accent = it)) }
    ColourRow(stringResource(R.string.appearance_text), look.ink) { viewModel.setLook(look.copy(ink = it)) }
    if (!Looks.readable(look)) {
        Text(
            text = stringResource(R.string.appearance_ink_fixed),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    SliderRow(
        label = stringResource(R.string.appearance_corner),
        value = look.corner.toFloat(),
        range = 0f..32f,
        steps = 31,
        valueText = "${look.corner}"
    ) { viewModel.setLook(look.copy(corner = it.toInt())) }
    SliderRow(
        label = stringResource(R.string.appearance_shadow),
        value = look.shadow.toFloat(),
        range = 0f..5f,
        steps = 4,
        valueText = "${look.shadow}"
    ) { viewModel.setLook(look.copy(shadow = it.toInt())) }
    SliderRow(
        label = stringResource(R.string.appearance_motion),
        value = look.motion.toFloat(),
        range = 0f..5f,
        steps = 4,
        valueText = "${look.motion}"
    ) { viewModel.setLook(look.copy(motion = it.toInt())) }

    }

    SettingsSection(title = stringResource(R.string.appearance_save)) {
    val problem = Looks.nameProblem(name, saved)
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.appearance_name)) },
            isError = name.isNotBlank() && problem != null,
            supportingText = when (problem) {
                LookNameProblem.TAKEN -> { { Text(stringResource(R.string.appearance_name_taken)) } }
                LookNameProblem.EMPTY -> null
                null -> null
            },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = {
                viewModel.saveLook(look.copy(name = name.trim()))
                name = ""
            },
            enabled = problem == null
        ) { Text(stringResource(R.string.appearance_save_action)) }
    }

    }

    if (saved.isNotEmpty()) {
        SettingsSection(title = stringResource(R.string.appearance_mine)) {
        saved.forEach { mine ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Swatches(mine)
                Spacer(Modifier.width(8.dp))
                Text(text = mine.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { viewModel.setLook(mine) }) {
                    Text(stringResource(R.string.appearance_apply))
                }
                TextButton(onClick = { viewModel.deleteLook(mine.name) }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        }
    }

    SettingsSection(title = stringResource(R.string.appearance_file)) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = {
            pendingExport = Looks.encode(look)
            saveFile.launch("blife-look-${look.name}.json")
        }) { Text(stringResource(R.string.appearance_export)) }
        TextButton(onClick = { openFile.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
            Text(stringResource(R.string.appearance_import))
        }
    }
    message?.let { id ->
        Text(
            text = stringResource(id),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
    SettingsNote(stringResource(R.string.appearance_file_note))
    }
}

private val SWATCHES = listOf(
    "#0A0B0D", "#000000", "#12141A", "#1D1811", "#14110C",
    "#F5F6F8", "#FFFFFF", "#F1F6F3", "#EDEFF3",
    "#7AA2FF", "#2E5AA8", "#57C88A", "#006A4E", "#E7B24B",
    "#FF6B6B", "#C9D1DC", "#C792EA", "#4FC3F7"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColourRow(label: String, hex: String, onPick: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Looks.argb(hex)?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(8.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                text = hex.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            SWATCHES.forEach { swatch ->
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(Color(Looks.argb(swatch) ?: 0xFF000000L))
                        .clickable { onPick(swatch) }
                )
            }
        }
    }
}

@Composable
private fun Swatches(look: Look) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(look.background, look.surface, look.accent, look.ink).forEach { hex ->
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Looks.argb(hex)?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: String,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(text = valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}
