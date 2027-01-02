package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.NotesTheme
import com.blife_os.bisto.core.NotesThemes
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.blifeColorOrNull

/** A category's display name: Uncategorized is localised, user names as-is. */
@Composable
fun themeCategoryLabel(category: String): String =
    if (category.equals(NotesThemes.UNCATEGORIZED, ignoreCase = true)) {
        stringResource(R.string.settings_theme_uncategorized)
    } else {
        category
    }

/**
 * The Themes action's small centred popup (never an inline list): browse
 * the global saved themes filtered by user category, apply, save the
 * current look, export/import, and manage categories. Categories are
 * organisational only — applying a theme is the caller's scope decision
 * (section defaults in general settings; the three-scope popup in page
 * settings), and deleting a category moves its themes to Uncategorized.
 */
@Composable
fun ThemesPopupDialog(
    themes: List<NotesTheme>,
    categories: List<String>,
    onThemes: (List<NotesTheme>) -> Unit,
    onCategories: (List<String>) -> Unit,
    currentTheme: (name: String, category: String) -> NotesTheme,
    onApply: (NotesTheme) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    previewContent: (@Composable (NotesTheme) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    var previewing by remember { mutableStateOf<NotesTheme?>(null) }
    var renaming by remember { mutableStateOf<NotesTheme?>(null) }
    var deleting by remember { mutableStateOf<NotesTheme?>(null) }
    var moving by remember { mutableStateOf<NotesTheme?>(null) }
    val allCategories = NotesThemes.categories(themes, categories)
    // Renaming/deleting the filtered category (or moving its last theme
    // out) must not strand the list on an empty filter with no chip lit.
    LaunchedEffect(allCategories) {
        if (categoryFilter != null && categoryFilter !in allCategories) {
            categoryFilter = null
        }
    }
    val shown = NotesThemes.inCategory(themes, categoryFilter)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_themes)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SettingsNote(stringResource(R.string.settings_theme_browse_body))
                Spacer(Modifier.size(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = {
                            Text(stringResource(R.string.settings_theme_category_all))
                        }
                    )
                    allCategories.forEach { category ->
                        FilterChip(
                            selected = categoryFilter.equals(
                                category, ignoreCase = true
                            ),
                            onClick = { categoryFilter = category },
                            label = { Text(themeCategoryLabel(category)) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                if (shown.isEmpty()) {
                    SettingsNote(stringResource(R.string.settings_theme_none))
                }
                shown.forEachIndexed { index, theme ->
                    if (index > 0) SettingsDivider()
                    ThemePopupRow(
                        theme = theme,
                        onPreview = if (previewContent != null) {
                            { previewing = theme }
                        } else {
                            null
                        },
                        onApply = { onApply(theme) },
                        onRename = { renaming = theme },
                        onDuplicate = {
                            onThemes(NotesThemes.duplicated(themes, theme.name))
                        },
                        onMove = { moving = theme },
                        onDelete = { deleting = theme }
                    )
                }
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_save_current),
                    onClick = { saving = true }
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_export),
                    onClick = onExport
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_import),
                    onClick = onImport
                )
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_manage_categories),
                    onClick = { managing = true }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.common_done),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )

    if (saving) {
        var name by remember { mutableStateOf("") }
        var category by remember {
            mutableStateOf(categoryFilter ?: NotesThemes.UNCATEGORIZED)
        }
        AlertDialog(
            onDismissRequest = { saving = false },
            title = { Text(stringResource(R.string.settings_theme_save_current)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = {
                            Text(stringResource(R.string.settings_theme_name_hint))
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.settings_theme_save_category),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.size(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allCategories.forEach { option ->
                            FilterChip(
                                selected = category.equals(
                                    option, ignoreCase = true
                                ),
                                onClick = { category = option },
                                label = { Text(themeCategoryLabel(option)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val theme = currentTheme(
                            NotesThemes.freeName(name, themes), category
                        )
                        onThemes(NotesThemes.withSaved(themes, theme))
                        saving = false
                    }
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { saving = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (managing) {
        ManageCategoriesDialog(
            themes = themes,
            categories = categories,
            onThemes = onThemes,
            onCategories = onCategories,
            onDismiss = { managing = false }
        )
    }

    previewing?.let { theme ->
        AlertDialog(
            onDismissRequest = { previewing = null },
            title = { Text(theme.name) },
            text = { previewContent?.invoke(theme) },
            confirmButton = {
                TextButton(onClick = {
                    previewing = null
                    onApply(theme)
                }) { Text(stringResource(R.string.settings_theme_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { previewing = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    renaming?.let { theme ->
        var name by remember(theme.name) { mutableStateOf(theme.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.settings_theme_rename)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.settings_theme_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onThemes(NotesThemes.renamed(themes, theme.name, name))
                        renaming = null
                    }
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    moving?.let { theme ->
        AlertDialog(
            onDismissRequest = { moving = null },
            title = { Text(stringResource(R.string.settings_theme_move_to)) },
            text = {
                Column {
                    allCategories.forEach { category ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.RadioButton) {
                                    onThemes(
                                        NotesThemes.moved(
                                            themes, theme.name, category
                                        )
                                    )
                                    moving = null
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = NotesThemes.cleanCategory(
                                    theme.category
                                ).equals(category, ignoreCase = true),
                                onClick = null
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = themeCategoryLabel(category),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { moving = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    deleting?.let { theme ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.common_delete)) },
            text = {
                Text(stringResource(R.string.settings_theme_delete_body, theme.name))
            },
            confirmButton = {
                TextButton(onClick = {
                    onThemes(NotesThemes.without(themes, theme.name))
                    deleting = null
                }) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ThemePopupRow(
    theme: NotesTheme,
    onPreview: (() -> Unit)?,
    onApply: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOfNotNull(
                theme.externalColor,
                BlifeColor.normalize(theme.look.background),
                theme.look.marginColor,
                theme.topToolbarColor,
                theme.toolbarColor
            ).take(5).forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            blifeColorOrNull(hex)
                                ?: MaterialTheme.colorScheme.surfaceVariant
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            CircleShape
                        )
                )
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = theme.name,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = themeCategoryLabel(
                    NotesThemes.cleanCategory(theme.category)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onPreview != null) {
            TextButton(onClick = onPreview) {
                Text(stringResource(R.string.settings_theme_preview))
            }
        }
        TextButton(onClick = onApply) {
            Text(stringResource(R.string.settings_theme_apply))
        }
        Box {
            TextButton(onClick = { menu = true }) { Text("⋮") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings_theme_rename)) },
                    onClick = { menu = false; onRename() }
                )
                DropdownMenuItem(
                    text = {
                        Text(stringResource(R.string.settings_theme_duplicate))
                    },
                    onClick = { menu = false; onDuplicate() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings_theme_move_to)) },
                    onClick = { menu = false; onMove() }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.common_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
}

/** Create, rename and delete theme categories; themes are never deleted. */
@Composable
private fun ManageCategoriesDialog(
    themes: List<NotesTheme>,
    categories: List<String>,
    onThemes: (List<NotesTheme>) -> Unit,
    onCategories: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val all = NotesThemes.categories(themes, categories)
        .filterNot { it.equals(NotesThemes.UNCATEGORIZED, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.settings_theme_manage_categories))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (all.isEmpty()) {
                    SettingsNote(
                        stringResource(R.string.settings_theme_uncategorized)
                    )
                }
                all.forEachIndexed { index, category ->
                    if (index > 0) SettingsDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { renaming = category }) {
                            Text(stringResource(R.string.settings_theme_rename))
                        }
                        TextButton(onClick = { deleting = category }) {
                            Text(
                                stringResource(R.string.common_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = {
                        Text(stringResource(R.string.settings_theme_category_name))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_new_category),
                    enabled = newName.isNotBlank(),
                    onClick = {
                        onCategories(NotesThemes.withCategory(categories, newName))
                        newName = ""
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_done))
            }
        }
    )

    renaming?.let { category ->
        var name by remember(category) { mutableStateOf(category) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.settings_theme_rename)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        Text(stringResource(R.string.settings_theme_category_name))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val (nextThemes, nextCategories) =
                            NotesThemes.renamedCategory(
                                themes, categories, category, name
                            )
                        onThemes(nextThemes)
                        onCategories(nextCategories)
                        renaming = null
                    }
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    deleting?.let { category ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.common_delete)) },
            text = {
                Text(
                    stringResource(
                        R.string.settings_theme_delete_category_body, category
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val (nextThemes, nextCategories) =
                        NotesThemes.withoutCategory(themes, categories, category)
                    onThemes(nextThemes)
                    onCategories(nextCategories)
                    deleting = null
                }) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
