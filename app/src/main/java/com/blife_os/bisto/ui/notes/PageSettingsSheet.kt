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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageLook
import com.blife_os.bisto.core.PageNav
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.SheetTints
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow

/**
 * Shared rows for the page-settings layers, used by the full-screen Notes settings
 * (NotesSettingsScreen) and the tab style sheet: this page's overrides (each resettable
 * to inherited), the document's cover/icon, the default page look, and swipe behaviour.
 * The three scopes stay apart in storage exactly as they are labelled on screen.
 */

/** The document's cover and icon: one per document, shown in listings. */
@Composable
fun CoverIconContent(
    coverUri: String?,
    icon: String,
    onPickCover: (() -> Unit)?,
    onClearCover: (() -> Unit)?,
    onIconChange: ((String) -> Unit)?,
    titleRes: Int = R.string.doc_cover,
    noteRes: Int = R.string.doc_cover_icon_note
) {
    SettingsSection(title = stringResource(titleRes)) {
    SettingsNote(stringResource(noteRes))
    Spacer(Modifier.size(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (coverUri != null) {
            CoverThumbnail(coverUri, Modifier.size(56.dp))
            Spacer(Modifier.size(10.dp))
        }
        if (onPickCover != null) {
            TextButton(onClick = onPickCover) {
                Text(
                    stringResource(
                        if (coverUri == null) R.string.doc_cover_pick else R.string.doc_cover_change
                    )
                )
            }
        }
        if (coverUri != null && onClearCover != null) {
            TextButton(onClick = onClearCover) {
                Text(stringResource(R.string.doc_cover_clear))
            }
        }
    }
    if (onIconChange != null) {
        Spacer(Modifier.size(8.dp))
        var draft by remember(icon) { mutableStateOf(icon) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(8) },
                label = { Text(stringResource(R.string.doc_icon)) },
                placeholder = { Text(stringResource(R.string.doc_icon_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(8.dp))
            TextButton(
                onClick = { onIconChange(draft.trim()) },
                enabled = draft.trim() != icon
            ) { Text(stringResource(R.string.common_save)) }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf("📌", "📝", "💡", "⭐", "🔖", "📚", "🎯", "🌿", "🔥", "🧠").forEach { emoji ->
                TextButton(onClick = { draft = emoji; onIconChange(emoji) }) {
                    Text(emoji, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    }
}

/**
 * The global default page look: what a page that chose nothing for itself opens with.
 * Editing it never rewrites a page that made its own choice.
 */
@Composable
fun DefaultsLookContent(
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit
) {
    val look = defaults.look
    fun update(block: (PageLook) -> PageLook) = onDefaults { it.copy(look = block(it.look)) }

    SettingsSection(title = stringResource(R.string.page_defaults_look)) {
    SettingsNote(stringResource(R.string.page_settings_defaults_note))

    LabelledRow(stringResource(R.string.page_paper)) {
        PaperChips(selected = look.paper) { key -> update { it.copy(paper = key) } }
    }
    LabelledRow(stringResource(R.string.page_background)) {
        BackgroundSwatches(selected = look.background) { hex ->
            update { it.copy(background = hex) }
        }
    }
    LabelledRow(stringResource(R.string.page_text_colour)) {
        InkChips(selected = look.ink) { key -> update { it.copy(ink = key) } }
    }
    LabelledRow(stringResource(R.string.page_font_size)) {
        SizeChips(selected = look.fontSp) { size -> update { it.copy(fontSp = size) } }
    }
    LabelledRow(stringResource(R.string.page_lettering)) {
        FontChips(selected = look.font) { key -> update { it.copy(font = key) } }
    }
    LabelledRow(stringResource(R.string.page_separator)) {
        listOf(
            PageSeparator.VERTICAL to R.string.page_separator_vertical,
            PageSeparator.HORIZONTAL to R.string.page_separator_horizontal,
            PageSeparator.NONE to R.string.page_separator_none
        ).forEach { (separator, label) ->
            FilterChip(
                selected = defaults.separator == separator,
                onClick = { onDefaults { it.copy(separator = separator) } },
                label = { Text(stringResource(label)) }
            )
        }
    }
    }
}

/** Global behaviour: swipe on the page itself, and which way the pages turn. */
@Composable
fun SwipeSettingsContent(
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    swipeEnabled: Boolean,
    onSwipeEnabled: (Boolean) -> Unit
) {
    SettingsSection(title = stringResource(R.string.swipe_title)) {
    SettingsNote(stringResource(R.string.swipe_body))
    SettingsSwitchRow(
        title = stringResource(R.string.swipe_enable),
        checked = swipeEnabled,
        onCheckedChange = onSwipeEnabled
    )
    SettingsDivider()
    LabelledRow(stringResource(R.string.page_nav)) {
        listOf(
            PageNav.HORIZONTAL to R.string.page_nav_horizontal,
            PageNav.VERTICAL to R.string.page_nav_vertical
        ).forEach { (nav, label) ->
            FilterChip(
                selected = defaults.nav == nav,
                onClick = { onDefaults { it.copy(nav = nav) } },
                label = { Text(stringResource(label)) }
            )
        }
    }
    }
}

// ---------- shared chip rows ----------

@Composable
internal fun PaperChips(selected: String?, onPick: (String) -> Unit) {
    PaperStyle.entries.forEach { paper ->
        FilterChip(
            selected = selected == paper.key,
            onClick = { onPick(paper.key) },
            label = { Text(stringResource(paperLabel(paper))) }
        )
    }
}

@Composable
internal fun InkChips(selected: String?, onPick: (String) -> Unit) {
    TextInk.entries.forEach { ink ->
        FilterChip(
            selected = selected == ink.key,
            onClick = { onPick(ink.key) },
            label = { Text(ink.key) }
        )
    }
}

@Composable
internal fun SizeChips(selected: Float?, onPick: (Float) -> Unit) {
    listOf(14f, 16f, 18f, 20f, 24f).forEach { size ->
        FilterChip(
            selected = selected == size,
            onClick = { onPick(size) },
            label = { Text("${size.toInt()}") }
        )
    }
}

@Composable
internal fun FontChips(selected: String?, onPick: (String) -> Unit) {
    listOf(
        "sans" to R.string.page_font_sans,
        "serif" to R.string.page_font_serif,
        "mono" to R.string.page_font_mono
    ).forEach { (key, label) ->
        FilterChip(
            selected = selected == key,
            onClick = { onPick(key) },
            label = { Text(stringResource(label)) }
        )
    }
}

/** Page background swatches; the first is "no colour of its own". */
@Composable
internal fun BackgroundSwatches(selected: String?, onPick: (String?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val palette = listOf(
        null, "#FFF8E1", "#F1F8E9", "#E3F2FD", "#FCE4EC",
        "#EDE7F6", "#EFEBE9", "#263238", "#121212"
    )
    val shown = if (selected != null && selected !in palette) palette + selected else palette
    shown.forEach { hex ->
        val argb = SheetTints.parseHex(hex)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(argb?.let { Color(it) } ?: MaterialTheme.colorScheme.surface)
                    .border(
                        width = if (selected == hex) 3.dp else 1.dp,
                        color = if (selected == hex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onPick(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (hex == null) {
                    Text(
                        text = "∅",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = if (hex == null) stringResource(R.string.page_background_none) else hex,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    // Same shared picker as everywhere else (§3): swatches are shortcuts,
    // never the only way to choose a colour.
    TextButton(onClick = { picking = true }) {
        Text(stringResource(R.string.color_custom))
    }
    if (picking) {
        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
            title = stringResource(R.string.page_background),
            initial = selected,
            allowClear = true,
            clearLabel = stringResource(R.string.page_background_none),
            onDismiss = { picking = false },
            onDone = { chosen ->
                picking = false
                onPick(chosen)
            }
        )
    }
}

@Composable
internal fun LabelledRow(title: String, content: @Composable () -> Unit) {
    SettingsLabelledContent(title = title) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}

@Composable
internal fun SettingRow(
    title: String,
    inherited: Boolean,
    onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(if (inherited) R.string.page_inherited else R.string.page_overridden),
                style = MaterialTheme.typography.labelSmall,
                color = if (inherited) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary
            )
            if (!inherited) {
                TextButton(onClick = onReset) { Text(stringResource(R.string.page_reset)) }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}

private fun paperLabel(paper: PaperStyle): Int = when (paper) {
    PaperStyle.BLANK -> R.string.paper_blank
    PaperStyle.RULED -> R.string.paper_ruled
    PaperStyle.WIDE_RULED -> R.string.paper_wide_ruled
    PaperStyle.GRID -> R.string.paper_grid
    PaperStyle.DOTS -> R.string.paper_dots
}
