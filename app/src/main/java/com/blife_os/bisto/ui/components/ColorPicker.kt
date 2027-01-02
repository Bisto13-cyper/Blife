package com.blife_os.bisto.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.Palettes

/**
 * The one shared Blife Color Picker (spec §5). Every place a colour is
 * chosen — Notes text/page/margin/external/toolbar, Todo, tables, themes,
 * app appearance, sheet themes, tags, groups — opens this same panel, so
 * representation, validation, Recently Used and Saved Colors behave
 * identically everywhere.
 *
 * Tabs: Swatches / Spectrum / Recently used / Saved. The selection is one
 * value shared by every tab and by the HEX/R/G/B fields; invalid field
 * input shows a validation state and never discards the last valid
 * colour. Cancel (or back) closes without applying and records nothing;
 * Done applies and only then is the colour added to Recently Used.
 *
 * The eyedropper samples colours already in use: the calling screen
 * passes its document's colours as [sampleColors] (ink, table colours,
 * page/margin/toolbar, themes), and the panel adds recently used,
 * saved colours and every palette. Sampling arbitrary screen pixels
 * would need the MediaProjection screen-capture permission, which
 * Blife does not request; the panel says so plainly instead of
 * faking it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlifeColorPickerDialog(
    title: String,
    initial: String?,
    allowClear: Boolean = false,
    clearLabel: String? = null,
    contrastGround: String? = null,
    contrastContext: Contrast.Context = Contrast.Context.TEXT_ON_BACKGROUND,
    sampleColors: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onDone: (String?) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as BlifeApplication).preferences
    }
    val recent by prefs.colorRecent.collectAsState()
    val saved by prefs.colorSaved.collectAsState()
    val palettes by prefs.colorPalettes.collectAsState()
    val smartColors by prefs.smartColors.collectAsState()

    val primaryHex = BlifeColor.hex(
        (MaterialTheme.colorScheme.primary.value shr 32).toLong()
    )
    var cleared by remember { mutableStateOf(allowClear && BlifeColor.normalize(initial) == null) }
    var selected by remember {
        mutableStateOf(BlifeColor.normalize(initial) ?: primaryHex)
    }
    var tab by remember { mutableStateOf(0) }
    var eyedropper by remember { mutableStateOf(false) }
    var namingSave by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<BlifeColor.SavedColor?>(null) }
    var saveProblem by remember { mutableStateOf<String?>(null) }
    var dismissedContrastFor by remember { mutableStateOf<String?>(null) }
    var paletteNaming by remember { mutableStateOf<List<String>?>(null) }

    // HEX / R / G / B field text, kept in step with the selection. A change
    // typed into a field must not be rewritten under the writer's fingers,
    // so field-originated changes suppress one sync round.
    var hexText by remember { mutableStateOf(selected) }
    var redText by remember { mutableStateOf(channelOf(selected, 0)) }
    var greenText by remember { mutableStateOf(channelOf(selected, 1)) }
    var blueText by remember { mutableStateOf(channelOf(selected, 2)) }
    var suppressSync by remember { mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (suppressSync) {
            suppressSync = false
        } else {
            hexText = selected
            redText = channelOf(selected, 0)
            greenText = channelOf(selected, 1)
            blueText = channelOf(selected, 2)
        }
    }
    val hexInvalid = hexText.isNotBlank() && BlifeColor.normalize(hexText) == null
    val channelInvalid = listOf(redText, greenText, blueText)
        .any { it.isNotBlank() && BlifeColor.channel(it) == null }
    val fieldsInvalid = hexInvalid || channelInvalid

    fun choose(hex: String) {
        BlifeColor.normalize(hex)?.let {
            cleared = false
            selected = it
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { eyedropper = !eyedropper }) {
                        Icon(
                            EyedropperIcon,
                            contentDescription = stringResource(R.string.color_eyedropper),
                            tint = if (eyedropper) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.common_cancel)
                        )
                    }
                }

                if (eyedropper) {
                    Text(
                        text = stringResource(R.string.color_eyedropper_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val samples = (
                        sampleColors + recent +
                            saved.map { it.hex } +
                            palettes.flatMap { it.colors }
                        )
                        .mapNotNull { BlifeColor.normalize(it) }
                        .distinct()
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = if (samples.isEmpty()) {
                            stringResource(R.string.color_eyedropper_empty)
                        } else {
                            stringResource(
                                R.string.color_eyedropper_count, samples.size
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (samples.isNotEmpty()) {
                        Spacer(Modifier.size(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 168.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            samples.forEach { sample ->
                                ColorDot(
                                    hex = sample,
                                    selected = !cleared && selected == sample,
                                    size = 36,
                                    onClick = { choose(sample) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                }

                // Prominent preview: current beside new, so Cancel vs Done
                // is never a guess.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PreviewSwatch(
                            hex = BlifeColor.normalize(initial),
                            clearedLabel = clearLabel
                        )
                        Text(
                            stringResource(R.string.color_current),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PreviewSwatch(
                            hex = if (cleared) null else selected,
                            clearedLabel = clearLabel
                        )
                        Text(
                            stringResource(R.string.color_new),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cleared) {
                                clearLabel ?: stringResource(R.string.color_clear_value)
                            } else {
                                selected
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        // Contrast analyzer (Phase 3): level + closest passing
                        // suggestion, apply-or-keep. Never blocks Done and
                        // never replaces the choice on its own.
                        val analysis = if (
                            !cleared && smartColors.contrastWarningsEnabled
                        ) {
                            Contrast.analyze(selected, contrastGround, contrastContext)
                        } else {
                            null
                        }
                        if (analysis != null) {
                            val ratioText = "%.1f".format(analysis.ratio)
                            val contextLabel = stringResource(
                                when (analysis.context) {
                                    Contrast.Context.TEXT_ON_BACKGROUND ->
                                        R.string.color_contrast_context_text
                                    Contrast.Context.TABLE_TEXT_ON_CELL ->
                                        R.string.color_contrast_context_table
                                    Contrast.Context.HEADER_TEXT_ON_HEADER ->
                                        R.string.color_contrast_context_header
                                    Contrast.Context.BORDER_ON_BACKGROUND ->
                                        R.string.color_contrast_context_border
                                    Contrast.Context.ICON_ON_BACKGROUND ->
                                        R.string.color_contrast_context_icon
                                    Contrast.Context.SELECTION_ON_BACKGROUND ->
                                        R.string.color_contrast_context_selection
                                }
                            )
                            Text(
                                text = when (analysis.level) {
                                    Contrast.Level.GOOD -> stringResource(
                                        R.string.color_contrast_good, ratioText, contextLabel
                                    )
                                    Contrast.Level.WARNING -> stringResource(
                                        R.string.color_contrast_warning, ratioText,
                                        contextLabel, "%.1f".format(analysis.context.required)
                                    )
                                    Contrast.Level.CRITICAL -> stringResource(
                                        R.string.color_contrast_critical, ratioText,
                                        contextLabel, "%.1f".format(analysis.context.required)
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when (analysis.level) {
                                    Contrast.Level.GOOD ->
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    Contrast.Level.WARNING ->
                                        MaterialTheme.colorScheme.tertiary
                                    Contrast.Level.CRITICAL ->
                                        MaterialTheme.colorScheme.error
                                }
                            )
                            val suggestion = analysis.suggestion
                            if (suggestion != null &&
                                dismissedContrastFor != selected + "|" + contrastGround
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ColorDot(
                                        hex = suggestion, selected = false, size = 24,
                                        onClick = { choose(suggestion) }
                                    )
                                    TextButton(onClick = { choose(suggestion) }) {
                                        Text(
                                            stringResource(
                                                R.string.color_contrast_apply_suggestion,
                                                suggestion
                                            )
                                        )
                                    }
                                    TextButton(onClick = {
                                        dismissedContrastFor =
                                            selected + "|" + contrastGround
                                    }) {
                                        Text(stringResource(R.string.color_contrast_keep))
                                    }
                                }
                            }
                        }
                    }
                }

                if (allowClear) {
                    Spacer(Modifier.size(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilterChip(
                            selected = cleared,
                            onClick = { cleared = true },
                            label = {
                                Text(clearLabel ?: stringResource(R.string.color_clear_value))
                            }
                        )
                    }
                }

                val tabs = buildList {
                    add(R.string.color_tab_swatches)
                    add(R.string.color_tab_spectrum)
                    add(R.string.color_tab_recent)
                    add(R.string.color_tab_saved)
                    if (smartColors.suggestionsEnabled) {
                        add(R.string.color_tab_palettes)
                        add(R.string.color_tab_harmony)
                    }
                }
                val safeTab = tab.coerceAtMost(tabs.lastIndex)
                ScrollableTabRow(selectedTabIndex = safeTab, edgePadding = 0.dp) {
                    tabs.forEachIndexed { index, label ->
                        Tab(
                            selected = safeTab == index,
                            onClick = { tab = index },
                            text = { Text(stringResource(label)) }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 340.dp)
                        .padding(top = 10.dp)
                ) {
                    when (safeTab) {
                        0 -> SwatchesTab(selected = if (cleared) null else selected, onChoose = ::choose)
                        1 -> SpectrumTab(selected = selected, onChoose = ::choose)
                        2 -> RecentTab(
                            recent = recent,
                            selected = if (cleared) null else selected,
                            onChoose = ::choose
                        )
                        4 -> PalettesTab(
                            palettes = palettes,
                            defaultPaletteId = smartColors.defaultPaletteId,
                            selected = if (cleared) null else selected,
                            onChoose = ::choose,
                            onCreateFromCurrent = { paletteNaming = listOf(selected) },
                            onAddCurrent = { palette ->
                                prefs.setColorPalettes(
                                    Palettes.addColor(palettes, palette.id, selected)
                                )
                            }
                        )
                        5 -> HarmonyTab(
                            base = selected,
                            onChoose = ::choose,
                            onSavePalette = { colors -> paletteNaming = colors }
                        )
                        else -> SavedTab(
                            saved = saved,
                            selected = if (cleared) null else selected,
                            onChoose = ::choose,
                            onRename = { renaming = it },
                            onRemove = { entry ->
                                prefs.setColorSaved(BlifeColor.withoutSaved(saved, entry.hex))
                            }
                        )
                    }
                }

                Spacer(Modifier.size(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { text ->
                            hexText = text
                            BlifeColor.normalize(text)?.let { hex ->
                                suppressSync = true
                                cleared = false
                                selected = hex
                                redText = channelOf(hex, 0)
                                greenText = channelOf(hex, 1)
                                blueText = channelOf(hex, 2)
                            }
                        },
                        label = { Text(stringResource(R.string.color_hex)) },
                        singleLine = true,
                        isError = hexInvalid,
                        supportingText = if (hexInvalid) {
                            { Text(stringResource(R.string.color_invalid_hex)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters
                        ),
                        modifier = Modifier.weight(1.4f)
                    )
                    listOf(
                        Triple("R", redText, 0),
                        Triple("G", greenText, 1),
                        Triple("B", blueText, 2)
                    ).forEach { (label, text, index) ->
                        OutlinedTextField(
                            value = text,
                            onValueChange = { next ->
                                when (index) {
                                    0 -> redText = next
                                    1 -> greenText = next
                                    else -> blueText = next
                                }
                                val channels = listOf(redText, greenText, blueText)
                                    .mapIndexed { i, value ->
                                        if (i == index) next else value
                                    }
                                    .map { BlifeColor.channel(it) }
                                if (channels.all { it != null }) {
                                    suppressSync = true
                                    cleared = false
                                    selected = BlifeColor.hexOf(
                                        channels[0]!!, channels[1]!!, channels[2]!!
                                    )
                                    hexText = selected
                                }
                            },
                            label = { Text(label) },
                            singleLine = true,
                            isError = text.isNotBlank() && BlifeColor.channel(text) == null,
                            supportingText = if (
                                text.isNotBlank() && BlifeColor.channel(text) == null
                            ) {
                                { Text(stringResource(R.string.color_invalid_channel)) }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number
                            ),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }

                if (saveProblem != null) {
                    Text(
                        text = saveProblem!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = { namingSave = true },
                        enabled = !cleared
                    ) { Text(stringResource(R.string.color_save_this)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    TextButton(
                        enabled = !fieldsInvalid,
                        onClick = {
                            if (cleared) {
                                onDone(null)
                            } else {
                                // Recently Used is updated only now, on an
                                // actual apply — never on preview or cancel.
                                prefs.recordColorApplied(selected)
                                onDone(selected)
                            }
                        }
                    ) {
                        Text(
                            stringResource(R.string.common_done),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (namingSave) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { namingSave = false },
            title = { Text(stringResource(R.string.color_save_this)) },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(hex = selected, selected = true, size = 36, onClick = {})
                        Spacer(Modifier.size(10.dp))
                        Text(selected, style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.color_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (BlifeColor.savedFull(saved, selected)) {
                        saveProblem = null
                        namingSave = false
                        saveProblem = context.getString(R.string.color_saved_full)
                    } else {
                        prefs.setColorSaved(BlifeColor.withSaved(saved, name, selected))
                        namingSave = false
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { namingSave = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    paletteNaming?.let { colors ->
        var name by remember(colors) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { paletteNaming = null },
            title = { Text(stringResource(R.string.color_harmony_save_palette)) },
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
                    if (palettes.size >= Palettes.MAX_PALETTES) {
                        Text(
                            stringResource(R.string.smart_palette_full),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = palettes.size < Palettes.MAX_PALETTES,
                    onClick = {
                        prefs.setColorPalettes(
                            Palettes.create(
                                palettes, name, colors, System.currentTimeMillis()
                            )
                        )
                        paletteNaming = null
                    }
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { paletteNaming = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    renaming?.let { entry ->
        var name by remember(entry.hex) { mutableStateOf(entry.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.color_rename)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.color_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setColorSaved(BlifeColor.renamedSaved(saved, entry.hex, name))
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
}

private fun channelOf(hex: String, index: Int): String =
    BlifeColor.rgb(hex)?.let { rgb ->
        when (index) {
            0 -> rgb.first
            1 -> rgb.second
            else -> rgb.third
        }.toString()
    } ?: ""

/** A colour as a Compose [Color], or null for no colour. */
fun blifeColorOrNull(hex: String?): Color? =
    BlifeColor.argb(hex)?.let { Color(it) }

@Composable
private fun PreviewSwatch(hex: String?, clearedLabel: String?) {
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(blifeColorOrNull(hex) ?: MaterialTheme.colorScheme.surfaceVariant)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (hex == null) {
            Text(
                text = "∅",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** A tappable colour dot with a clear selected outline. */
@Composable
fun ColorDot(
    hex: String,
    selected: Boolean,
    size: Int = 32,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(blifeColorOrNull(hex) ?: Color.Transparent)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape
            )
            .clickable(role = Role.Button, onClick = onClick)
    )
}

@Composable
private fun SwatchesTab(selected: String?, onChoose: (String) -> Unit) {
    val rows = remember { BlifeColor.swatchRows() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(blifeColorOrNull(hex) ?: Color.Transparent)
                            .border(
                                width = if (selected == hex) 3.dp else 1.dp,
                                color = if (selected == hex) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable(role = Role.Button) { onChoose(hex) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpectrumTab(selected: String, onChoose: (String) -> Unit) {
    val hsv = BlifeColor.hsvOf(selected) ?: BlifeColor.Hsv(210f, 0.6f, 0.9f)
    var hue by remember { mutableStateOf(hsv.hue) }
    // The spectrum keeps its own hue while the writer drags through grays,
    // where hue is undefined; an outside change (swatch/field) re-seeds it.
    LaunchedEffect(selected) {
        val next = BlifeColor.hsvOf(selected)
        if (next != null && next.saturation > 0.02f && next.value > 0.02f) {
            hue = next.hue
        }
    }
    val hueColor = blifeColorOrNull(
        BlifeColor.hexOf(BlifeColor.Hsv(hue, 1f, 1f))
    ) ?: Color.Blue
    // Both controls below use ONE pointerInput with a constant key. Keying
    // it on hue/selected (as before, with separate tap and drag detectors)
    // restarted the detector on every colour change the drag itself
    // produced, cancelling the in-flight gesture after its first event:
    // the finger stayed down but no detector was listening for it any
    // more, so the spectrum only ever answered taps. The gesture block
    // now outlives recompositions and reads the live values through
    // rememberUpdatedState instead of capturing stale ones.
    val currentHue by rememberUpdatedState(hue)
    val currentHsv by rememberUpdatedState(hsv)
    val currentOnChoose by rememberUpdatedState(onChoose)
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    // Position-based: the whole surface is the touch
                    // target and the handle centres on the finger, so
                    // press, hold and drag all apply the same mapping
                    // with no grab offset and no jump.
                    trackPositionDrag { position ->
                        val s = (position.x / size.width).coerceIn(0f, 1f)
                        val v = 1f - (position.y / size.height).coerceIn(0f, 1f)
                        currentOnChoose(
                            BlifeColor.hexOf(BlifeColor.Hsv(currentHue, s, v))
                        )
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, hueColor))
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black)
                    )
                )
                val indicator = Offset(
                    x = hsv.saturation * size.width,
                    y = (1f - hsv.value) * size.height
                )
                drawCircle(
                    color = Color.White,
                    radius = 14.dp.toPx(),
                    center = indicator,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 14.dp.toPx(),
                    center = indicator,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // 48dp tall: the full strip is the touch target, easy to
                // grab and hold while dragging along it.
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    trackPositionDrag { position ->
                        val nextHue =
                            (position.x / size.width).coerceIn(0f, 1f) * 360f
                        hue = nextHue
                        currentOnChoose(
                            BlifeColor.hexOf(
                                BlifeColor.Hsv(
                                    nextHue,
                                    currentHsv.saturation,
                                    currentHsv.value
                                )
                            )
                        )
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stops = (0..12).map { step ->
                    blifeColorOrNull(
                        BlifeColor.hexOf(BlifeColor.Hsv(step * 30f, 1f, 1f))
                    ) ?: Color.Red
                }
                drawRect(brush = Brush.horizontalGradient(stops))
                val x = (hue / 360f).coerceIn(0f, 1f) * size.width
                drawCircle(
                    color = Color.White,
                    radius = 14.dp.toPx(),
                    center = Offset(x, size.height / 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 14.dp.toPx(),
                    center = Offset(x, size.height / 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

/**
 * Press-hold-drag tracking for the spectrum and hue strip: [apply] runs
 * the moment the finger lands (no touch-slop dead zone, no waiting for
 * release like a tap), then again on every move until that same finger
 * lifts or is cancelled, consuming each change so nothing else in the
 * dialog reacts to the drag. Only the first finger is tracked; a second
 * finger neither moves the value nor takes over when the first lifts,
 * so the handle never jumps. Positions may leave the bounds while
 * dragging; callers clamp them.
 */
private suspend fun PointerInputScope.trackPositionDrag(apply: (Offset) -> Unit) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent().changes
                .firstOrNull { it.pressed && !it.previousPressed }
                ?: continue
            down.consume()
            apply(down.position)
            while (true) {
                val change = awaitPointerEvent().changes
                    .firstOrNull { it.id == down.id }
                    ?: break
                // Apply the final position too, so a quick tap or a
                // release between move events lands exactly where the
                // finger is; on cancel this re-applies the last value.
                apply(change.position)
                change.consume()
                if (!change.pressed) break
            }
        }
    }
}

@Composable
private fun RecentTab(recent: List<String>, selected: String?, onChoose: (String) -> Unit) {
    if (recent.isEmpty()) {
        Text(
            text = stringResource(R.string.color_no_recent),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        recent.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { hex ->
                    ColorDot(
                        hex = hex,
                        selected = selected == hex,
                        size = 44,
                        onClick = { onChoose(hex) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedTab(
    saved: List<BlifeColor.SavedColor>,
    selected: String?,
    onChoose: (String) -> Unit,
    onRename: (BlifeColor.SavedColor) -> Unit,
    onRemove: (BlifeColor.SavedColor) -> Unit
) {
    if (saved.isEmpty()) {
        Text(
            text = stringResource(R.string.color_no_saved),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        saved.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onChoose(entry.hex) }
                    .padding(vertical = 6.dp)
            ) {
                ColorDot(
                    hex = entry.hex,
                    selected = selected == entry.hex,
                    size = 36,
                    onClick = { onChoose(entry.hex) }
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        entry.hex,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onRename(entry) }) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.color_rename)
                    )
                }
                IconButton(onClick = { onRemove(entry) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.color_remove)
                    )
                }
            }
        }
    }
}

/** Saved palettes in the picker: tap a colour to use it here. */
@Composable
private fun PalettesTab(
    palettes: List<Palettes.Palette>,
    defaultPaletteId: String?,
    selected: String?,
    onChoose: (String) -> Unit,
    onCreateFromCurrent: () -> Unit,
    onAddCurrent: (Palettes.Palette) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(onClick = onCreateFromCurrent) {
            Text(stringResource(R.string.smart_palette_create))
        }
        if (palettes.isEmpty()) {
            Text(
                text = stringResource(R.string.color_palettes_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // Default palette first, the rest in saved order.
        val ordered = palettes.sortedByDescending { it.id == defaultPaletteId }
        ordered.forEach { palette ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    palette.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (palette.id == defaultPaletteId) {
                    Text(
                        stringResource(R.string.color_palette_default_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = { onAddCurrent(palette) }) {
                    Text(stringResource(R.string.smart_palette_add_current))
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                palette.colors.take(8).forEach { hex ->
                    ColorDot(
                        hex = hex, selected = selected == hex, size = 36,
                        onClick = { onChoose(hex) }
                    )
                }
            }
            if (palette.colors.size > 8) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.colors.drop(8).take(8).forEach { hex ->
                        ColorDot(
                            hex = hex, selected = selected == hex, size = 36,
                            onClick = { onChoose(hex) }
                        )
                    }
                }
            }
        }
    }
}

/** Harmony suggestions generated from the currently selected colour. */
@Composable
private fun HarmonyTab(
    base: String,
    onChoose: (String) -> Unit,
    onSavePalette: (List<String>) -> Unit
) {
    var kind by remember { mutableStateOf(BlifeColor.Harmony.COMPLEMENTARY) }
    val colors = remember(base, kind) { BlifeColor.harmony(base, kind) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            stringResource(R.string.color_harmony_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val kinds = listOf(
            BlifeColor.Harmony.COMPLEMENTARY to R.string.color_harmony_complementary,
            BlifeColor.Harmony.ANALOGOUS to R.string.color_harmony_analogous,
            BlifeColor.Harmony.TRIADIC to R.string.color_harmony_triadic,
            BlifeColor.Harmony.TETRADIC to R.string.color_harmony_tetradic,
            BlifeColor.Harmony.MONOCHROMATIC to R.string.color_harmony_monochromatic,
            BlifeColor.Harmony.SHADES_TINTS to R.string.color_harmony_shades_tints
        )
        kinds.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (candidate, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = kind == candidate,
                        onClick = { kind = candidate },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colors.forEach { hex ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ColorDot(
                        hex = hex, selected = hex == base, size = 44,
                        onClick = { onChoose(hex) }
                    )
                    Text(hex, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        TextButton(onClick = { onSavePalette(colors) }) {
            Text(stringResource(R.string.color_harmony_save_palette))
        }
    }
}

/**
 * A settings row that opens the shared picker: title/body, the current
 * colour as a dot, its label, and a chevron. The whole row is the tap
 * target, with ripple feedback.
 */
@Composable
fun SettingsColorRow(
    title: String,
    body: String? = null,
    value: String?,
    valueLabel: String,
    allowClear: Boolean = false,
    clearLabel: String? = null,
    contrastGround: String? = null,
    contrastContext: Contrast.Context = Contrast.Context.TEXT_ON_BACKGROUND,
    sampleColors: List<String> = emptyList(),
    onValueChange: (String?) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button) { picking = true }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (body != null) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(8.dp))
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    blifeColorOrNull(value)
                        ?: MaterialTheme.colorScheme.surfaceVariant
                )
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (value == null) {
                Text(
                    "∅",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
    if (picking) {
        BlifeColorPickerDialog(
            title = title,
            initial = value,
            allowClear = allowClear,
            clearLabel = clearLabel,
            contrastGround = contrastGround,
            contrastContext = contrastContext,
            sampleColors = sampleColors,
            onDismiss = { picking = false },
            onDone = { chosen ->
                picking = false
                onValueChange(chosen)
            }
        )
    }
}

/**
 * Eyedropper glyph drawn locally: Icons.Filled.Colorize lives in
 * material-icons-extended, which Blife does not depend on (core icons only),
 * so referencing it broke CI compile while the local harness stub masked it.
 */
private val EyedropperIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Eyedropper",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            // Pipette body, diagonal from top-right to bottom-left tip.
            moveTo(20.7f, 3.3f)
            lineTo(17.9f, 6.1f)
            lineTo(19.9f, 8.1f)
            lineTo(22.7f, 5.3f)
            close()
            moveTo(16.5f, 7.5f)
            lineTo(5.6f, 18.4f)
            lineTo(3.0f, 21.0f)
            lineTo(5.6f, 18.4f)
            lineTo(8.2f, 21.0f)
            lineTo(19.1f, 10.1f)
            close()
            // Drop under the tip.
            moveTo(3.0f, 21.0f)
            lineTo(8.2f, 21.0f)
            lineTo(5.6f, 18.4f)
            close()
        }
    }.build()
}
