package com.blife_os.bisto.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.EditorToolbarModel
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NotesSettings
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageField
import com.blife_os.bisto.core.PageLook
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.core.PageSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The gear's full-screen settings page for the shared Notes/Ideas editor (Step 6).
 *
 * It is drawn over the still-composed editor, so closing it returns to the exact page,
 * caret, selection and scroll the writer left — nothing is rebuilt or reloaded. The caller
 * flushes autosave before opening it. Back (button or system) only closes this page.
 *
 * Three scopes, kept apart and labelled on every category:
 *  - Notes-wide settings: behaviour of the editor itself (swipe, margin, toolbar, ...).
 *  - Default page settings: the look new pages start from. Changing them never rewrites a
 *    page that chose its own value; a value a page left inherited follows the default,
 *    which is what "inherited" means and is shown per row under Page Settings.
 *  - Page Settings: this page's stored overrides only, each shown inherited/overridden
 *    and resettable, plus reset-page-to-defaults.
 * The document's own ink/size (the middle layer of the three-level resolution) and its
 * cover/icon are labelled as document scope where they appear. Every control here is
 * wired to a real stored value the editor reads; unsupported spec items are not shown.
 */
@Composable
fun NotesSettingsScreen(
    overrides: PageOverrides,
    defaults: PageDefaults.Document,
    onOverride: (PageField, String?) -> Unit,
    onResetPage: () -> Unit,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    onResetDefaults: () -> Unit,
    swipeEnabled: Boolean,
    onSwipeEnabled: (Boolean) -> Unit,
    animationsEnabled: Boolean,
    onAnimationsEnabled: (Boolean) -> Unit,
    historyEnabled: Boolean,
    onHistoryEnabled: (Boolean) -> Unit,
    pageMarginDp: Int,
    onPageMarginDp: (Int) -> Unit,
    lineSpacing: Float,
    onLineSpacing: (Float) -> Unit,
    toolbarCompact: Boolean,
    onToolbarCompact: (Boolean) -> Unit,
    bar: List<EditorAction>,
    onToggleBarAction: (EditorAction) -> Unit,
    palette: List<String>,
    onTogglePalette: (String) -> Unit,
    ground: Long,
    documentInk: String,
    documentFontSp: Float,
    onDocumentInkFont: (String, Float) -> Unit,
    coverUri: String?,
    icon: String,
    onPickCover: (() -> Unit)?,
    onClearCover: (() -> Unit)?,
    onIconChange: ((String) -> Unit)?,
    showMarkdown: Boolean,
    onExportPageMarkdown: () -> Unit,
    onExportPagePdf: () -> Unit,
    onExportDocumentMarkdown: () -> Unit,
    onExportDocumentPdf: () -> Unit,
    onImportMarkdownFile: () -> Unit,
    onImportMarkdownFolder: () -> Unit,
    documentPageCount: Int,
    documentTextBytes: Long,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val overridden = PageDefaults.overridden(overrides)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .union(WindowInsets.navigationBars)
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.a11y_close)
                )
            }
            Text(
                text = stringResource(R.string.notes_settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = stringResource(R.string.notes_settings_shared_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp)
            )

            // ---------- General (Notes-wide) ----------
            Category(R.string.notes_cat_general, R.string.notes_scope_wide)
            SwitchRow(
                title = stringResource(R.string.notes_animations),
                body = stringResource(R.string.notes_animations_body),
                checked = animationsEnabled,
                onCheckedChange = onAnimationsEnabled
            )
            SwitchRow(
                title = stringResource(R.string.history_enabled),
                body = stringResource(R.string.history_enabled_sub),
                checked = historyEnabled,
                onCheckedChange = onHistoryEnabled
            )

            // ---------- Page Appearance (Page Settings: this page only) ----------
            Category(R.string.notes_cat_page_appearance, R.string.notes_scope_page)
            Text(
                text = stringResource(R.string.page_settings_inherit_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingRow(
                title = stringResource(R.string.page_paper),
                inherited = PageField.PAPER !in overridden,
                onReset = { onOverride(PageField.PAPER, null) }
            ) {
                PaperChips(selected = overrides.paper) { onOverride(PageField.PAPER, it) }
            }
            SettingRow(
                title = stringResource(R.string.page_background),
                inherited = PageField.BACKGROUND !in overridden,
                onReset = { onOverride(PageField.BACKGROUND, null) }
            ) {
                BackgroundSwatches(selected = overrides.background) {
                    onOverride(PageField.BACKGROUND, it)
                }
            }
            SettingRow(
                title = stringResource(R.string.page_text_colour),
                inherited = PageField.INK !in overridden,
                onReset = { onOverride(PageField.INK, null) }
            ) {
                InkChips(selected = overrides.ink) { onOverride(PageField.INK, it) }
            }
            if (overrides.any) {
                TextButton(onClick = onResetPage) {
                    Text(stringResource(R.string.notes_reset_page))
                }
                Text(
                    text = stringResource(R.string.notes_reset_page_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // The document layer + cover/icon: document scope, labelled as such.
            Spacer(Modifier.size(10.dp))
            Text(
                text = stringResource(R.string.notes_scope_document),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.notes_doc_style_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LabelledRow(stringResource(R.string.page_text_colour)) {
                InkChips(selected = documentInk.ifBlank { null }) { key ->
                    onDocumentInkFont(key, documentFontSp)
                }
            }
            LabelledRow(stringResource(R.string.page_font_size)) {
                SizeChips(selected = documentFontSp.takeIf { it > 0f }) { size ->
                    onDocumentInkFont(documentInk, size)
                }
            }
            if (documentInk.isNotBlank() || documentFontSp > 0f) {
                TextButton(onClick = { onDocumentInkFont("", 0f) }) {
                    Text(stringResource(R.string.notes_doc_style_clear))
                }
            }
            if (onPickCover != null || onIconChange != null) {
                Spacer(Modifier.size(8.dp))
                CoverIconContent(
                    coverUri = coverUri,
                    icon = icon,
                    onPickCover = onPickCover,
                    onClearCover = onClearCover,
                    onIconChange = onIconChange
                )
            }

            // ---------- Typography ----------
            Category(R.string.notes_cat_typography, R.string.notes_scope_page)
            SettingRow(
                title = stringResource(R.string.page_font_size),
                inherited = PageField.SIZE !in overridden,
                onReset = { onOverride(PageField.SIZE, null) }
            ) {
                SizeChips(selected = overrides.fontSp) {
                    onOverride(PageField.SIZE, it.toString())
                }
            }
            SettingRow(
                title = stringResource(R.string.page_lettering),
                inherited = PageField.FONT !in overridden,
                onReset = { onOverride(PageField.FONT, null) }
            ) {
                FontChips(selected = overrides.font) { onOverride(PageField.FONT, it) }
            }
            Text(
                text = stringResource(R.string.notes_scope_wide),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )
            LabelledRow(stringResource(R.string.notes_line_spacing)) {
                NotesSettings.lineSpacingChoices.forEach { spacing ->
                    FilterChip(
                        selected = lineSpacing == spacing,
                        onClick = { onLineSpacing(spacing) },
                        label = { Text(spacing.toString()) }
                    )
                }
            }

            // ---------- Layout / Interaction (Notes-wide) ----------
            Category(R.string.notes_cat_layout, R.string.notes_scope_wide)
            SwipeSettingsContent(
                defaults = defaults,
                onDefaults = onDefaults,
                swipeEnabled = swipeEnabled,
                onSwipeEnabled = onSwipeEnabled
            )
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
            LabelledRow(stringResource(R.string.notes_page_margin)) {
                NotesSettings.marginChoicesDp.forEach { dp ->
                    FilterChip(
                        selected = pageMarginDp == dp,
                        onClick = { onPageMarginDp(dp) },
                        label = { Text(dp.toString()) }
                    )
                }
            }

            // ---------- Toolbar (Notes-wide) ----------
            Category(R.string.notes_cat_toolbar, R.string.notes_scope_wide)
            LabelledRow(stringResource(R.string.notes_toolbar_density)) {
                FilterChip(
                    selected = toolbarCompact,
                    onClick = { onToolbarCompact(true) },
                    label = { Text(stringResource(R.string.notes_toolbar_compact)) }
                )
                FilterChip(
                    selected = !toolbarCompact,
                    onClick = { onToolbarCompact(false) },
                    label = { Text(stringResource(R.string.notes_toolbar_expanded)) }
                )
            }
            Text(
                text = stringResource(R.string.tab_bar_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = stringResource(R.string.tab_bar_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            EditorAction.values()
                .filter { it !in EditorToolbarModel.notInBottomToolbar }
                .forEach { action ->
                    val on = action in bar
                    val locked = action in EditorToolbarModel.alwaysOn
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !locked) { onToggleBarAction(action) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = EditorToolbarModel.shortcutText(action),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(46.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(settingsActionLabel(action)),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (locked) {
                                Text(
                                    text = stringResource(R.string.tab_bar_locked),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Checkbox(
                            checked = on,
                            onCheckedChange = { if (!locked) onToggleBarAction(action) }
                        )
                    }
                }
            Spacer(Modifier.size(10.dp))
            Text(
                text = stringResource(R.string.notes_palette_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.notes_palette_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoteInk.entries.forEach { ink ->
                    val chosen = ink.key in palette
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(Contrast.adjust(ink.argb, ground)))
                            .clickable { onTogglePalette(ink.key) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (chosen) {
                            Text(
                                text = "✓",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }

            // ---------- Default Page Settings ----------
            Category(R.string.notes_cat_default_page, R.string.notes_scope_default)
            Text(
                text = stringResource(R.string.page_settings_defaults_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DefaultLookRows(defaults = defaults, onDefaults = onDefaults)
            if (defaults.look != PageLook()) {
                TextButton(onClick = onResetDefaults) {
                    Text(stringResource(R.string.notes_reset_defaults))
                }
            }

            // ---------- Import / Export ----------
            Category(R.string.notes_cat_import_export, R.string.notes_scope_document)
            if (showMarkdown) {
                ActionRow(R.string.notes_export_page_md, onExportPageMarkdown)
                ActionRow(R.string.notes_export_doc_md, onExportDocumentMarkdown)
                ActionRow(R.string.import_md_file, onImportMarkdownFile)
                ActionRow(R.string.import_md_folder, onImportMarkdownFolder)
            }
            ActionRow(R.string.notes_export_page_pdf, onExportPagePdf)
            ActionRow(R.string.notes_export_doc_pdf, onExportDocumentPdf)
            Text(
                text = stringResource(R.string.notes_import_export_limits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            // ---------- Storage / Media ----------
            Category(R.string.notes_cat_storage, R.string.notes_scope_wide)
            StorageSection(
                documentPageCount = documentPageCount,
                documentTextBytes = documentTextBytes,
                onMessage = onMessage
            )
        }
    }
}

/** Category heading with its scope label, so the three scopes are never ambiguous. */
@Composable
private fun Category(titleRes: Int, scopeRes: Int) {
    Spacer(Modifier.size(22.dp))
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    Text(
        text = stringResource(scopeRes),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(Modifier.size(6.dp))
}

@Composable
private fun SwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(labelRes: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(labelRes),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** The default page look rows (without the separator, which lives under Layout). */
@Composable
private fun DefaultLookRows(
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit
) {
    val look = defaults.look
    fun update(block: (PageLook) -> PageLook) = onDefaults { it.copy(look = block(it.look)) }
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
}

/**
 * Real usage numbers, measured off the main thread: this document's pages/text, every
 * image/attachment copy in app storage, and the temporary cache. Clearing removes cache
 * contents only — never notes, media or history — and always asks first.
 */
@Composable
private fun StorageSection(
    documentPageCount: Int,
    documentTextBytes: Long,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var media by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var confirmingClear by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(refresh) {
        val measured = withContext(Dispatchers.IO) {
            var count = 0
            var bytes = 0L
            listOf("images", "attachments").forEach { folder ->
                File(context.filesDir, folder).walkTopDown().forEach { file ->
                    if (file.isFile) {
                        count++
                        bytes += file.length()
                    }
                }
            }
            var cache = 0L
            context.cacheDir.walkTopDown().forEach { file ->
                if (file.isFile) cache += file.length()
            }
            (count to bytes) to cache
        }
        media = measured.first
        cacheBytes = measured.second
    }

    Text(
        text = stringResource(
            R.string.notes_storage_doc,
            documentPageCount,
            NotesSettings.formatBytes(documentTextBytes)
        ),
        style = MaterialTheme.typography.bodyMedium
    )
    val mediaNow = media
    val cacheNow = cacheBytes
    if (mediaNow == null || cacheNow == null) {
        Text(
            text = stringResource(R.string.notes_storage_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Text(
            text = stringResource(
                R.string.notes_storage_media,
                mediaNow.first,
                NotesSettings.formatBytes(mediaNow.second)
            ),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = stringResource(
                R.string.notes_storage_cache,
                NotesSettings.formatBytes(cacheNow)
            ),
            style = MaterialTheme.typography.bodyMedium
        )
        if (cacheNow > 0L) {
            TextButton(onClick = { confirmingClear = true }) {
                Text(stringResource(R.string.notes_clear_cache))
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text(stringResource(R.string.notes_clear_cache)) },
            text = { Text(stringResource(R.string.notes_clear_cache_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClear = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            // Cache contents only; the cache directory itself stays.
                            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                        }
                        refresh++
                        onMessage(context.getString(R.string.notes_cache_cleared))
                    }
                }) { Text(stringResource(R.string.notes_clear_cache)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

private fun settingsActionLabel(action: EditorAction): Int = when (action) {
    EditorAction.COLOUR -> R.string.action_colour
    EditorAction.HEADING -> R.string.action_heading
    EditorAction.BULLET -> R.string.action_bullet
    EditorAction.NUMBER -> R.string.action_number
    EditorAction.CHECK -> R.string.action_check
    EditorAction.QUOTE -> R.string.action_quote
    EditorAction.ALIGN -> R.string.action_align
    EditorAction.CODE -> R.string.action_code
    EditorAction.HIGHLIGHT -> R.string.action_highlight
    EditorAction.BOLD -> R.string.action_bold
    EditorAction.ITALIC -> R.string.action_italic
    EditorAction.UNDERLINE -> R.string.action_underline
    EditorAction.STRIKE -> R.string.action_strike
    EditorAction.LINK -> R.string.action_link
    EditorAction.DIVIDER -> R.string.action_divider
    EditorAction.TABLE -> R.string.action_table
    EditorAction.TOGGLE -> R.string.action_toggle
    EditorAction.BLOCK -> R.string.action_block
    EditorAction.IMAGE -> R.string.action_image
    EditorAction.PREV -> R.string.action_prev
    EditorAction.NEXT -> R.string.action_next
    EditorAction.ADD -> R.string.action_add
    EditorAction.UNDO -> R.string.action_undo
    EditorAction.REDO -> R.string.action_redo
    EditorAction.STYLE -> R.string.action_style
}
