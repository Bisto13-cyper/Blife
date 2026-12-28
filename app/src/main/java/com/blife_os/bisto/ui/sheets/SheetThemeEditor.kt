package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SheetTheme

/**
 * The four colours a table is painted with, in one place, so the global default and a single
 * sheet's own colours are the same editor and cannot drift apart.
 *
 * Every colour can be left to the app: "like the app" clears the value rather than freezing the
 * colour the app happens to use today, so a table that follows the app keeps following it.
 */
@Composable
fun SheetThemeEditor(
    theme: SheetTheme,
    saved: List<SheetTheme> = emptyList(),
    onTheme: (SheetTheme) -> Unit,
    onSaveAs: (String) -> Unit = {},
    onApplySaved: (SheetTheme) -> Unit = {},
    onDeleteSaved: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var saving by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(theme.name) }

    Column(modifier = modifier.fillMaxWidth()) {
        ColourRow(
            label = stringResource(R.string.sheet_theme_ground),
            value = theme.ground,
            onChange = { onTheme(theme.copy(ground = it)) }
        )
        ColourRow(
            label = stringResource(R.string.sheet_theme_ink),
            value = theme.ink,
            onChange = { onTheme(theme.copy(ink = it)) }
        )
        ColourRow(
            label = stringResource(R.string.sheet_theme_header),
            value = theme.header,
            onChange = { onTheme(theme.copy(header = it)) }
        )
        ColourRow(
            label = stringResource(R.string.sheet_theme_computed),
            value = theme.computed,
            onChange = { onTheme(theme.copy(computed = it)) }
        )

        if (saved.isNotEmpty()) {
            Text(
                text = stringResource(R.string.sheet_theme_saved),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
            )
            saved.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).clickable { onApplySaved(entry) }
                    )
                    TextButton(onClick = { onApplySaved(entry) }) {
                        Text(stringResource(R.string.sheet_theme_apply))
                    }
                    TextButton(onClick = { onDeleteSaved(entry.name) }) {
                        Text(
                            stringResource(R.string.common_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (saving) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.sheet_theme_name)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    onSaveAs(name)
                    saving = false
                }) { Text(stringResource(R.string.common_save)) }
            }
        } else {
            TextButton(onClick = { saving = true; name = theme.name }) {
                Text(stringResource(R.string.sheet_theme_save_as))
            }
        }
    }
}

/**
 * One sheet-theme colour, chosen with the shared Blife Color Picker
 * (spec §5). Blank stays "like the app", offered as the picker's clear
 * choice rather than a separate control.
 */
@Composable
private fun ColourRow(label: String, value: String, onChange: (String) -> Unit) {
    val likeApp = stringResource(R.string.sheet_theme_like_app)
    com.blife_os.bisto.ui.components.SettingsColorRow(
        title = label,
        value = value.takeIf { it.isNotBlank() },
        valueLabel = value.ifBlank { likeApp },
        allowClear = true,
        clearLabel = likeApp,
        onValueChange = { chosen -> onChange(chosen.orEmpty()) }
    )
}

@Composable
private fun Boxed(value: String) {
    val colour = com.blife_os.bisto.core.SheetTints.parseHex(value)
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(
                if (colour != null) Color(colour) else MaterialTheme.colorScheme.surfaceVariant
            )
    )
}
