package com.blife_os.bisto.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.Palettes
import com.blife_os.bisto.core.Tables
import com.blife_os.bisto.ui.components.BlifeColorPickerDialog
import com.blife_os.bisto.ui.components.ColorDot
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsColorRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow

/**
 * Settings → Smart Colors (Phase 3) and the Tables group: palette manager,
 * suggestion/contrast switches, default palette, palette import/export
 * (SAF, same pattern as look export), default table style and saved table
 * styles. Everything persists through [com.blife_os.bisto.data.prefs.Preferences];
 * palettes/saved styles are content (whole-store backup, never reset by the
 * scoped settings reset), switches/defaults are settings.
 */
@Composable
fun SmartColorsSection() {
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as BlifeApplication).preferences
    }
    val smart by prefs.smartColors.collectAsState()
    val palettes by prefs.colorPalettes.collectAsState()
    val defaultStyle by prefs.tableDefaultStyle.collectAsState()
    val savedStyles by prefs.savedTableStyles.collectAsState()

    var message by remember { mutableStateOf<Int?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Palettes.Palette?>(null) }
    var renaming by remember { mutableStateOf<Palettes.Palette?>(null) }
    var deletingStyle by remember { mutableStateOf<Tables.SavedTableStyle?>(null) }
    // create/generate/add/edit flows all go through the shared picker
    var pickingFor by remember { mutableStateOf<String?>(null) } // create|generate|add:<id>|edit:<id>:<index>
    var namingColors by remember { mutableStateOf<List<String>?>(null) }
    var harmonyBase by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = pendingExport
        if (uri != null && text != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(text.toByteArray())
                }
            }.onSuccess { message = R.string.smart_palette_exported }
        }
        pendingExport = null
    }
    val openFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().decodeToString()
                }
            }.getOrNull()
            val imported = text?.let {
                Palettes.importAny(it, System.currentTimeMillis())
            }
            if (imported.isNullOrEmpty()) {
                message = R.string.smart_palette_import_failed
            } else {
                prefs.setColorPalettes(
                    Palettes.merge(palettes, imported, System.currentTimeMillis())
                )
                message = R.string.smart_palette_imported
            }
        }
    }

    SettingsSection(title = stringResource(R.string.smart_colors_title)) {
        SettingsSwitchRow(
            title = stringResource(R.string.smart_suggestions_title),
            body = stringResource(R.string.smart_suggestions_body),
            checked = smart.suggestionsEnabled,
            onCheckedChange = {
                prefs.setSmartColors(smart.copy(suggestionsEnabled = it))
            }
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.smart_contrast_title),
            body = stringResource(R.string.smart_contrast_body),
            checked = smart.contrastWarningsEnabled,
            onCheckedChange = {
                prefs.setSmartColors(smart.copy(contrastWarningsEnabled = it))
            }
        )
        SettingsDivider()
        Text(
            stringResource(R.string.smart_default_palette_title),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = smart.defaultPaletteId == null,
                onClick = { prefs.setSmartColors(smart.copy(defaultPaletteId = null)) },
                label = { Text(stringResource(R.string.smart_default_palette_none)) }
            )
            palettes.take(4).forEach { palette ->
                FilterChip(
                    selected = smart.defaultPaletteId == palette.id,
                    onClick = {
                        prefs.setSmartColors(smart.copy(defaultPaletteId = palette.id))
                    },
                    label = { Text(palette.name) }
                )
            }
        }
        if (palettes.size > 4) {
            palettes.drop(4).chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { palette ->
                        FilterChip(
                            selected = smart.defaultPaletteId == palette.id,
                            onClick = {
                                prefs.setSmartColors(
                                    smart.copy(defaultPaletteId = palette.id)
                                )
                            },
                            label = { Text(palette.name) }
                        )
                    }
                }
            }
        }
    }

    SettingsSection(title = stringResource(R.string.smart_palettes_title)) {
        if (palettes.isEmpty()) {
            SettingsNote(stringResource(R.string.color_palettes_empty))
        }
        palettes.forEach { palette ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(palette.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(
                                R.string.smart_palette_colors_count, palette.colors.size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = {
                        expandedId = if (expandedId == palette.id) null else palette.id
                    }) {
                        Text(
                            stringResource(
                                if (expandedId == palette.id) {
                                    R.string.common_done
                                } else {
                                    R.string.smart_palette_edit
                                }
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    palette.colors.take(10).forEach { hex ->
                        ColorDot(hex = hex, selected = false, size = 28, onClick = {
                            expandedId = palette.id
                        })
                    }
                }
                if (expandedId == palette.id) {
                    palette.colors.forEachIndexed { index, hex ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ColorDot(hex = hex, selected = false, size = 32, onClick = {
                                pickingFor = "edit:${palette.id}:$index"
                            })
                            Spacer(Modifier.size(10.dp))
                            Text(hex, modifier = Modifier.weight(1f))
                            TextButton(
                                enabled = index > 0,
                                onClick = {
                                    prefs.setColorPalettes(
                                        Palettes.moveColor(
                                            palettes, palette.id, index, index - 1
                                        )
                                    )
                                }
                            ) { Text("↑") }
                            TextButton(
                                enabled = index < palette.colors.lastIndex,
                                onClick = {
                                    prefs.setColorPalettes(
                                        Palettes.moveColor(
                                            palettes, palette.id, index, index + 1
                                        )
                                    )
                                }
                            ) { Text("↓") }
                            IconButton(onClick = {
                                prefs.setColorPalettes(
                                    Palettes.removeColorAt(palettes, palette.id, index)
                                )
                            }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.color_remove)
                                )
                            }
                        }
                    }
                    Row {
                        TextButton(onClick = { pickingFor = "add:${palette.id}" }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Text(stringResource(R.string.smart_palette_add_current))
                        }
                        TextButton(onClick = { renaming = palette }) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Text(stringResource(R.string.smart_palette_rename))
                        }
                    }
                    Row {
                        TextButton(onClick = {
                            val send = android.content.Intent(
                                android.content.Intent.ACTION_SEND
                            ).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_SUBJECT, palette.name
                                )
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    Palettes.exportText(palette)
                                )
                            }
                            context.startActivity(
                                android.content.Intent.createChooser(send, null)
                            )
                        }) { Text(stringResource(R.string.smart_palette_share)) }
                        TextButton(onClick = { deleting = palette }) {
                            Text(
                                stringResource(R.string.common_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            SettingsDivider()
        }
        SettingsActionRow(
            title = stringResource(R.string.smart_palette_create),
            body = stringResource(R.string.smart_palette_create_body),
            enabled = palettes.size < Palettes.MAX_PALETTES,
            onClick = { pickingFor = "create" }
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.smart_palette_generate),
            enabled = palettes.size < Palettes.MAX_PALETTES,
            onClick = { pickingFor = "generate" }
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.smart_palette_import),
            body = stringResource(R.string.smart_palette_import_body),
            onClick = { openFile.launch(arrayOf("*/*")) }
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.smart_palette_export),
            body = stringResource(R.string.smart_palette_export_body),
            enabled = palettes.isNotEmpty(),
            onClick = {
                pendingExport = Palettes.encode(palettes)
                saveFile.launch("blife-palettes.json")
            }
        )
        if (palettes.size >= Palettes.MAX_PALETTES) {
            SettingsNote(stringResource(R.string.smart_palette_full))
        }
        message?.let { SettingsNote(stringResource(it)) }
    }

    // ---------- Tables group ----------
    SettingsSection(title = stringResource(R.string.tables_settings_title)) {
        Text(
            stringResource(R.string.tables_default_style_title),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        SettingsNote(stringResource(R.string.tables_default_style_body))
        TablePresetChips(
            current = defaultStyle,
            onPreset = { prefs.setTableDefaultStyle(it) }
        )
        TableStyleColorRows(
            colors = defaultStyle,
            onChange = { prefs.setTableDefaultStyle(it) }
        )
        if (defaultStyle.any) {
            SettingsActionRow(
                title = stringResource(R.string.table_style_reset),
                onClick = { prefs.setTableDefaultStyle(Tables.TableColors()) }
            )
        }
        TableContrastNote(colors = defaultStyle)
    }

    SettingsSection(title = stringResource(R.string.tables_saved_styles_title)) {
        if (savedStyles.isEmpty()) {
            SettingsNote(stringResource(R.string.tables_saved_styles_empty))
        }
        savedStyles.forEach { style ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(style.name, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOfNotNull(
                            style.colors.header, style.colors.cellGround,
                            style.colors.border, style.colors.alternateRow
                        ).forEach { hex ->
                            ColorDot(hex = hex, selected = false, size = 20, onClick = {})
                        }
                    }
                }
                TextButton(onClick = { prefs.setTableDefaultStyle(style.colors) }) {
                    Text(stringResource(R.string.table_style_apply_default))
                }
                IconButton(onClick = { deletingStyle = style }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.common_delete)
                    )
                }
            }
            SettingsDivider()
        }
    }

    // ---------- dialogs ----------
    pickingFor?.let { purpose ->
        val editParts = purpose.split(":")
        val initial = when {
            purpose.startsWith("edit:") -> palettes
                .firstOrNull { it.id == editParts.getOrNull(1) }
                ?.colors?.getOrNull(editParts.getOrNull(2)?.toIntOrNull() ?: -1)
            else -> null
        }
        BlifeColorPickerDialog(
            title = stringResource(
                when {
                    purpose == "generate" -> R.string.smart_palette_generate
                    purpose.startsWith("add:") -> R.string.smart_palette_add_current
                    else -> R.string.smart_palette_create
                }
            ),
            initial = initial,
            onDismiss = { pickingFor = null },
            onDone = { chosen ->
                pickingFor = null
                if (chosen != null) {
                    when {
                        purpose == "create" -> namingColors = listOf(chosen)
                        purpose == "generate" -> harmonyBase = chosen
                        purpose.startsWith("add:") -> prefs.setColorPalettes(
                            Palettes.addColor(palettes, editParts[1], chosen)
                        )
                        purpose.startsWith("edit:") -> prefs.setColorPalettes(
                            Palettes.editColorAt(
                                palettes, editParts[1],
                                editParts[2].toIntOrNull() ?: -1, chosen
                            )
                        )
                    }
                }
            }
        )
    }

    harmonyBase?.let { base ->
        AlertDialog(
            onDismissRequest = { harmonyBase = null },
            title = { Text(stringResource(R.string.smart_palette_generate)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlifeColor.Harmony.entries.forEach { kind ->
                        val colors = BlifeColor.harmony(base, kind)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(harmonyLabel(kind)),
                                modifier = Modifier.weight(1f)
                            )
                            colors.forEach { hex ->
                                ColorDot(hex = hex, selected = false, size = 24, onClick = {
                                    harmonyBase = null
                                    namingColors = colors
                                })
                                Spacer(Modifier.size(4.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { harmonyBase = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    namingColors?.let { colors ->
        var name by remember(colors) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { namingColors = null },
            title = { Text(stringResource(R.string.smart_palette_create)) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        colors.forEach { hex ->
                            ColorDot(hex = hex, selected = false, size = 28, onClick = {})
                        }
                    }
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.color_palette_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setColorPalettes(
                        Palettes.create(palettes, name, colors, System.currentTimeMillis())
                    )
                    namingColors = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { namingColors = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    renaming?.let { palette ->
        var name by remember(palette.id) { mutableStateOf(palette.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.smart_palette_rename)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.color_palette_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setColorPalettes(Palettes.rename(palettes, palette.id, name))
                    renaming = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    deleting?.let { palette ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.smart_palette_delete_title)) },
            text = {
                Text(stringResource(R.string.smart_palette_delete_body, palette.name))
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setColorPalettes(Palettes.delete(palettes, palette.id))
                    if (smart.defaultPaletteId == palette.id) {
                        prefs.setSmartColors(smart.copy(defaultPaletteId = null))
                    }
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

    deletingStyle?.let { style ->
        AlertDialog(
            onDismissRequest = { deletingStyle = null },
            title = { Text(stringResource(R.string.tables_style_delete_title)) },
            text = { Text(style.name) },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setSavedTableStyles(savedStyles.filterNot { it === style })
                    deletingStyle = null
                }) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStyle = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

fun harmonyLabel(kind: BlifeColor.Harmony): Int = when (kind) {
    BlifeColor.Harmony.COMPLEMENTARY -> R.string.color_harmony_complementary
    BlifeColor.Harmony.ANALOGOUS -> R.string.color_harmony_analogous
    BlifeColor.Harmony.TRIADIC -> R.string.color_harmony_triadic
    BlifeColor.Harmony.TETRADIC -> R.string.color_harmony_tetradic
    BlifeColor.Harmony.MONOCHROMATIC -> R.string.color_harmony_monochromatic
    BlifeColor.Harmony.SHADES_TINTS -> R.string.color_harmony_shades_tints
}

fun tablePresetLabel(preset: Tables.TableStylePreset): Int = when (preset) {
    Tables.TableStylePreset.CLASSIC -> R.string.table_preset_classic
    Tables.TableStylePreset.MINIMAL -> R.string.table_preset_minimal
    Tables.TableStylePreset.SOFT -> R.string.table_preset_soft
    Tables.TableStylePreset.DARK -> R.string.table_preset_dark
    Tables.TableStylePreset.COLORFUL -> R.string.table_preset_colorful
    Tables.TableStylePreset.PROFESSIONAL -> R.string.table_preset_professional
}

/** Preset chips; applying one replaces the style, which stays editable after. */
@Composable
fun TablePresetChips(
    current: Tables.TableColors,
    onPreset: (Tables.TableColors) -> Unit
) {
    Tables.TableStylePreset.entries.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { preset ->
                FilterChip(
                    selected = current.sanitised() == preset.colors,
                    onClick = { onPreset(preset.colors) },
                    label = { Text(stringResource(tablePresetLabel(preset))) }
                )
            }
        }
    }
}

/** The eight table colour targets as picker rows, with pair-aware contrast. */
@Composable
fun TableStyleColorRows(
    colors: Tables.TableColors,
    onChange: (Tables.TableColors) -> Unit
) {
    @Composable
    fun row(
        label: Int,
        value: String?,
        ground: String?,
        context: Contrast.Context,
        apply: (String?) -> Tables.TableColors
    ) {
        SettingsColorRow(
            title = stringResource(label),
            value = value,
            valueLabel = value ?: stringResource(R.string.color_clear_value),
            allowClear = true,
            clearLabel = stringResource(R.string.color_clear_value),
            contrastGround = ground,
            contrastContext = context,
            sampleColors = listOfNotNull(
                colors.background, colors.header, colors.border, colors.text,
                colors.headerText, colors.cellBackground, colors.alternateRow,
                colors.selectedCell
            ),
            onValueChange = { onChange(apply(it)) }
        )
    }
    row(
        R.string.table_color_background, colors.background, null,
        Contrast.Context.TEXT_ON_BACKGROUND
    ) { colors.copy(background = it) }
    row(
        R.string.table_color_header, colors.header, null,
        Contrast.Context.HEADER_TEXT_ON_HEADER
    ) { colors.copy(header = it) }
    row(
        R.string.table_color_header_text, colors.headerText, colors.header,
        Contrast.Context.HEADER_TEXT_ON_HEADER
    ) { colors.copy(headerText = it) }
    row(
        R.string.table_color_cell_background, colors.cellBackground, null,
        Contrast.Context.TABLE_TEXT_ON_CELL
    ) { colors.copy(cellBackground = it) }
    row(
        R.string.table_color_cell_text, colors.text, colors.cellGround,
        Contrast.Context.TABLE_TEXT_ON_CELL
    ) { colors.copy(text = it) }
    row(
        R.string.table_color_border, colors.border, colors.background,
        Contrast.Context.BORDER_ON_BACKGROUND
    ) { colors.copy(border = it) }
    row(
        R.string.table_color_alternate_row, colors.alternateRow, null,
        Contrast.Context.TABLE_TEXT_ON_CELL
    ) { colors.copy(alternateRow = it) }
    row(
        R.string.table_color_selected_cell, colors.selectedCell, colors.cellGround,
        Contrast.Context.SELECTION_ON_BACKGROUND
    ) { colors.copy(selectedCell = it) }
}

/** Header/cell contrast warning for a table style; informs, never blocks. */
@Composable
fun TableContrastNote(colors: Tables.TableColors) {
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as BlifeApplication).preferences
    }
    val smart by prefs.smartColors.collectAsState()
    if (!smart.contrastWarningsEnabled) return
    val ink = BlifeColor.hex(
        (MaterialTheme.colorScheme.onSurface.value shr 32).toLong()
    )
    val ground = BlifeColor.hex(
        (MaterialTheme.colorScheme.surface.value shr 32).toLong()
    )
    val issues = Tables.tableContrastIssues(colors, ink, ground)
    if (issues.isNotEmpty()) {
        Text(
            text = stringResource(
                R.string.table_contrast_warning,
                issues.joinToString(", ") { "%.1f:1".format(it.ratio) }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}
