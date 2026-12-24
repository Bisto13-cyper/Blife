package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.GroupRef
import com.blife_os.bisto.core.SheetGroups
import com.blife_os.bisto.core.SheetTheme

/**
 * The Sheets settings, in one place, opening one section at a time.
 *
 * Models, Themes, Import/Export and Groups used to be scattered: a sheet on the shelf, a button in
 * the corner, a dialog. They live here now, each with the room it needs, so finding a setting is a
 * matter of looking in the one place settings are.
 */
@Composable
fun SheetSettingsScreen(
    models: List<com.blife_os.bisto.core.SheetModel>,
    groups: List<GroupRef>,
    savedThemes: List<SheetTheme>,
    defaultTheme: SheetTheme,
    onTheme: (SheetTheme) -> Unit,
    onSaveTheme: (SheetTheme) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onExportModel: (com.blife_os.bisto.core.SheetModel) -> Unit,
    onDeleteModel: (com.blife_os.bisto.core.SheetModel) -> Unit,
    onEditModel: (com.blife_os.bisto.core.SheetModel) -> Unit = {},
    onNewModel: () -> Unit = {},
    onImport: () -> Unit,
    onRenameGroup: (GroupRef) -> Unit,
    onDeleteGroup: (GroupRef) -> Unit,
    onCreateGroup: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf<Section?>(Section.MODELS) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("\u2039") }
            Text(
                text = stringResource(R.string.sheet_settings_hub),
                style = MaterialTheme.typography.titleLarge
            )
        }

        SectionHeader(stringResource(R.string.sheet_models), open == Section.MODELS) {
            open = if (open == Section.MODELS) null else Section.MODELS
        }
        if (open == Section.MODELS) {
            models.forEach { model ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).clickable(enabled = !model.builtIn) { onEditModel(model) }) {
                        Text(text = model.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (model.builtIn) stringResource(R.string.sheet_model_builtin)
                            else stringResource(R.string.sheet_model_mine),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onExportModel(model) }) {
                        Text(stringResource(R.string.sheet_export))
                    }
                    if (!model.builtIn) {
                        TextButton(onClick = { onDeleteModel(model) }) {
                            Text(
                                stringResource(R.string.common_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            Row {
                TextButton(onClick = onImport) { Text(stringResource(R.string.sheet_import)) }
                TextButton(onClick = onNewModel) { Text(stringResource(R.string.model_new)) }
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))

        SectionHeader(stringResource(R.string.sheet_theme_title), open == Section.THEMES) {
            open = if (open == Section.THEMES) null else Section.THEMES
        }
        if (open == Section.THEMES) {
            Text(
                text = stringResource(R.string.sheet_theme_default_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(6.dp))
            SheetThemeEditor(
                theme = defaultTheme,
                saved = savedThemes,
                onTheme = onTheme,
                onSaveAs = { name -> onSaveTheme(defaultTheme.copy(name = name)) },
                onApplySaved = onTheme,
                onDeleteSaved = onDeleteTheme
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))

        SectionHeader(stringResource(R.string.sheet_import_export), open == Section.EXCHANGE) {
            open = if (open == Section.EXCHANGE) null else Section.EXCHANGE
        }
        if (open == Section.EXCHANGE) {
            Text(
                text = stringResource(R.string.sheet_exchange_body),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onImport) { Text(stringResource(R.string.sheet_import)) }
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))

        SectionHeader(stringResource(R.string.sheet_groups_title), open == Section.GROUPS) {
            open = if (open == Section.GROUPS) null else Section.GROUPS
        }
        if (open == Section.GROUPS) {
            var name by remember { mutableStateOf("") }
            groups.forEach { group ->
                val trail = SheetGroups.path(groups, group.id).joinToString(" / ") { it.name }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = trail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onRenameGroup(group) }) {
                        Text(stringResource(R.string.sheet_group_rename))
                    }
                    TextButton(onClick = { onDeleteGroup(group) }) {
                        Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.sheet_group_name)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onCreateGroup(name); name = "" },
                    enabled = name.isNotBlank()
                ) { Text(stringResource(R.string.sheet_group_new)) }
            }
        }
    }
}

private enum class Section { MODELS, THEMES, EXCHANGE, GROUPS }

@Composable
private fun SectionHeader(title: String, open: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (open) "\u2304" else "\u203A",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.size(8.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium)
    }
}
