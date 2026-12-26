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

/** One colour: a value, a way to clear it back to the app, and a few ready-made swatches. */
@Composable
private fun ColourRow(label: String, value: String, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Boxed(value)
            Spacer(Modifier.size(8.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            FilterChip(
                selected = value.isBlank(),
                onClick = { onChange(""); text = "" },
                label = { Text(stringResource(R.string.sheet_theme_like_app)) }
            )
        }
        // The swatches get their own row and the hex field gets a full row of its own, so the
        // field can never be squeezed into a strip one character wide.
        Row(
            modifier = Modifier.padding(start = 32.dp, top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("#FFFFFF", "#111111", "#DCDFE4", "#E0BF77", "#0E0E12", "#F3E7D3").forEach { swatch ->
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(com.blife_os.bisto.core.SheetTints.parseHex(swatch) ?: 0L))
                        .clickable { onChange(swatch); text = swatch }
                )
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { typed ->
                text = typed
                if (typed.isBlank()) onChange("")
                else if (com.blife_os.bisto.core.SheetTints.parseHex(typed) != null) onChange(typed)
            },
            placeholder = { Text("#RRGGBB") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(start = 32.dp, top = 4.dp)
        )
    }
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
