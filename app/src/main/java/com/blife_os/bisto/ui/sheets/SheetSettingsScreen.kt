package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.GroupRef
import com.blife_os.bisto.core.SheetGroups
import com.blife_os.bisto.core.SheetModel
import com.blife_os.bisto.core.SheetTheme
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection

/**
 * The Sheets settings, shaped like the app's own settings: a tab per part, and each tab is its own
 * screen's worth of content instead of one long page with everything folded into it.
 */
@Composable
fun SheetSettingsScreen(
    models: List<SheetModel>,
    groups: List<GroupRef>,
    savedThemes: List<SheetTheme>,
    defaultTheme: SheetTheme,
    onTheme: (SheetTheme) -> Unit,
    onSaveTheme: (SheetTheme) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onExportModel: (SheetModel) -> Unit,
    onDuplicateModel: (SheetModel) -> Unit = {},
    onDeleteModel: (SheetModel) -> Unit,
    onEditModel: (SheetModel) -> Unit = {},
    onNewModel: () -> Unit = {},
    onImport: () -> Unit,
    onRenameGroup: (GroupRef) -> Unit,
    onDeleteGroup: (GroupRef) -> Unit,
    onCreateGroup: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        R.string.sheet_models,
        R.string.sheet_theme_title,
        R.string.sheet_import_export,
        R.string.sheet_groups_title
    )

    Column(modifier = modifier.fillMaxSize()) {
        BlifeTopBar(
            title = stringResource(R.string.sheet_settings_hub),
            onBack = onBack
        )
        ScrollableTabRow(
            selectedTabIndex = tab,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(text = stringResource(title), style = MaterialTheme.typography.labelLarge) }
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 32.dp)
        ) {
            when (tab) {
                0 -> ModelsTab(models, onEditModel, onNewModel, onExportModel, onDuplicateModel, onDeleteModel, onImport)
                1 -> ThemesTab(defaultTheme, savedThemes, onTheme, onSaveTheme, onDeleteTheme)
                2 -> ExchangeTab(onImport)
                else -> GroupsTab(groups, onRenameGroup, onDeleteGroup, onCreateGroup)
            }
        }
    }
}

@Composable
private fun ModelsTab(
    models: List<SheetModel>,
    onEditModel: (SheetModel) -> Unit,
    onNewModel: () -> Unit,
    onExportModel: (SheetModel) -> Unit,
    onDuplicateModel: (SheetModel) -> Unit,
    onDeleteModel: (SheetModel) -> Unit,
    onImport: () -> Unit
) {
    var confirmingDelete by remember { mutableStateOf<SheetModel?>(null) }
    SettingsSection(title = stringResource(R.string.sheet_models)) {
    // The way in to the model screen, at the top of its own tab, so it cannot be missed.
    Button(
        onClick = onNewModel,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Text(text = stringResource(R.string.model_new), style = MaterialTheme.typography.labelLarge)
    }
    models.forEach { model ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(enabled = !model.builtIn) { onEditModel(model) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = model.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = when {
                        model.columns.isEmpty() -> stringResource(R.string.sheet_model_orphan)
                        model.builtIn -> stringResource(R.string.sheet_model_builtin)
                        else -> stringResource(R.string.sheet_model_mine) + " · " +
                            stringResource(R.string.sheet_model_columns_count, model.columns.size)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (model.columns.isEmpty()) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (model.description.isNotBlank()) {
                    Text(
                        text = model.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(onClick = { onDuplicateModel(model) }) {
                Text(stringResource(R.string.model_duplicate))
            }
            TextButton(onClick = { onExportModel(model) }) {
                Text(stringResource(R.string.sheet_export))
            }
            if (!model.builtIn) {
                TextButton(onClick = { confirmingDelete = model }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    SettingsDivider()
    SettingsActionRow(
        title = stringResource(R.string.sheet_import),
        onClick = onImport
    )
    }
    confirmingDelete?.let { model ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmingDelete = null },
            title = { Text(stringResource(R.string.model_delete_confirm_title)) },
            text = { Text(stringResource(R.string.sheet_model_delete_body, model.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteModel(model)
                    confirmingDelete = null
                }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ThemesTab(
    defaultTheme: SheetTheme,
    savedThemes: List<SheetTheme>,
    onTheme: (SheetTheme) -> Unit,
    onSaveTheme: (SheetTheme) -> Unit,
    onDeleteTheme: (String) -> Unit
) {
    SettingsSection(title = stringResource(R.string.sheet_theme_title)) {
    SettingsNote(stringResource(R.string.sheet_theme_default_note))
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
}

@Composable
private fun ExchangeTab(onImport: () -> Unit) {
    SettingsSection(title = stringResource(R.string.sheet_import_export)) {
        SettingsNote(stringResource(R.string.sheet_exchange_body))
        SettingsActionRow(
            title = stringResource(R.string.sheet_import),
            onClick = onImport
        )
        SettingsNote(stringResource(R.string.sheet_export_hint))
    }
}

@Composable
private fun GroupsTab(
    groups: List<GroupRef>,
    onRenameGroup: (GroupRef) -> Unit,
    onDeleteGroup: (GroupRef) -> Unit,
    onCreateGroup: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    SettingsSection(title = stringResource(R.string.sheet_groups_title)) {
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
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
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
