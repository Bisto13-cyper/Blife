package com.blife_os.bisto.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.BlockAlign
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.CommandVisibility
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.EditorAssistSettings
import com.blife_os.bisto.core.EditorCommands
import com.blife_os.bisto.core.InteractionSettings
import com.blife_os.bisto.core.EditorToolbarModel
import com.blife_os.bisto.core.Look
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NotesSettings
import com.blife_os.bisto.core.NotesTheme
import com.blife_os.bisto.core.NotesThemes
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageField
import com.blife_os.bisto.core.PageLook
import com.blife_os.bisto.core.PageMovingMode
import com.blife_os.bisto.core.PageNav
import com.blife_os.bisto.core.PageSettingScope
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.PageTemplate
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.core.ToolbarIconSize
import com.blife_os.bisto.core.TransitionSpeed
import com.blife_os.bisto.core.TransitionStyle
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsCardGroup
import com.blife_os.bisto.ui.components.SettingsColorRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNavRow
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsRow
import com.blife_os.bisto.ui.components.SettingsScopeDialog
import com.blife_os.bisto.ui.components.SettingsSearchFilterBarOptions
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.components.blifeColorOrNull
import com.blife_os.bisto.ui.components.paperLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Everything the settings screen needs beyond the original page/default
 * wiring, grouped so the editor passes one object instead of forty more
 * parameters. Every value is a real stored setting; every callback writes
 * through the same setters the editor reads, which is what makes Live
 * Preview (spec §7) simply "the editor behind is already showing it".
 */
class NotesSettingsExtras(
    val pageMovingMode: PageMovingMode,
    val onPageMovingMode: (PageMovingMode) -> Unit,
    val transitionStyle: TransitionStyle,
    val onTransitionStyle: (TransitionStyle) -> Unit,
    val transitionSpeed: TransitionSpeed,
    val onTransitionSpeed: (TransitionSpeed) -> Unit,
    val externalColor: String?,
    val onExternalColor: (String?) -> Unit,
    val externalImage: String?,
    val onExternalImage: (String?) -> Unit,
    val onPickExternalImage: () -> Unit,
    val onPickPageImage: () -> Unit,
    val onPickDefaultImage: () -> Unit,
    val topToolbarColor: String?,
    val onTopToolbarColor: (String?) -> Unit,
    val toolbarColor: String?,
    val onToolbarColor: (String?) -> Unit,
    val toolbarIconSize: ToolbarIconSize,
    val onToolbarIconSize: (ToolbarIconSize) -> Unit,
    val confirmDelete: Boolean,
    val onConfirmDelete: (Boolean) -> Unit,
    val pageTemplate: PageTemplate,
    val onPageTemplate: (PageTemplate) -> Unit,
    val notesThemes: List<NotesTheme>,
    val onNotesThemes: (List<NotesTheme>) -> Unit,
    val themeCategories: List<String>,
    val onThemeCategories: (List<String>) -> Unit,
    /** "All pages in this document" scope: one field to every page. */
    val onApplyToDocument: (PageField, String?) -> Unit,
    /** This session wrote to all pages (snapshot held for Cancel). */
    val documentScopeChanged: Boolean = false,
    /** Cancel: undo this session's All-pages writes. */
    val onCancelDocumentScope: () -> Unit = {},
    /** Done: keep them, drop the snapshot. */
    val onCommitDocumentScope: () -> Unit = {},
    val onPickDocumentImage: () -> Unit,
    val savedLooks: List<Look>,
    val currentLook: Look,
    val onApplyLookToApp: (Look) -> Unit,
    val onSetBar: (List<EditorAction>) -> Unit,
    val onResetBar: () -> Unit,
    val onSetPalette: (List<String>) -> Unit,
    val onCoverIconChange: ((String?, String) -> Unit)?,
    val onExportAllNotes: () -> Unit,
    val onBackupSettings: () -> Unit,
    val onRestoreSettings: () -> Unit,
    val onExportThemes: () -> Unit,
    val onImportThemes: () -> Unit,
    val onResetNotesSettings: () -> Unit,
    /** Slash commands / @-mentions for this section. */
    val editorAssist: EditorAssistSettings,
    val onEditorAssist: (EditorAssistSettings) -> Unit,
    /** Contextual object editing for this section (Phase 4). */
    val interactions: InteractionSettings,
    val onInteractions: (InteractionSettings) -> Unit,
    /** Reading Mood for this section (Phase 5). */
    val readingMood: com.blife_os.bisto.core.ReadingMoodSettings,
    val onReadingMood: (com.blife_os.bisto.core.ReadingMoodSettings) -> Unit,
    /**
     * Smart Colors switches + default table style (Phase 3), carried
     * here only so the session snapshot can restore them on Cancel;
     * the Smart Colors & Tables category writes through Preferences.
     */
    val smartColors: com.blife_os.bisto.core.SmartColorSettings,
    val onSmartColors: (com.blife_os.bisto.core.SmartColorSettings) -> Unit,
    val tableDefaultStyle: com.blife_os.bisto.core.Tables.TableColors,
    val onTableDefaultStyle:
        (com.blife_os.bisto.core.Tables.TableColors) -> Unit,
    /** Real Notes totals: page count to text bytes. */
    val storageCounts: suspend () -> Pair<Int, Long>,
    /** Colours already used in this document, for the eyedropper. */
    val documentColors: List<String> = emptyList(),
)

/** Which level a settings category belongs to, for the Filter criteria. */
private enum class CategoryScope { PAGE, DOCUMENT, SECTION }

/** Filter criteria for page settings: by scope, or changed this session. */
private enum class PageSettingsFilter { ALL, PAGE, DOCUMENT, SECTION, CHANGED }

private enum class SettingsCategory(
    val titleRes: Int,
    val bodyRes: Int,
    val scope: CategoryScope,
    /** Setting titles inside, so Search finds settings, not only groups. */
    val settingTitleRes: List<Int>
) {
    APPEARANCE(
        R.string.settings_cat_appearance, R.string.notes_scope_page,
        CategoryScope.PAGE,
        listOf(
            R.string.settings_text_color, R.string.settings_page_color,
            R.string.settings_page_bg_image, R.string.settings_margin_color,
            R.string.settings_top_toolbar_color,
            R.string.settings_bottom_toolbar_color,
            R.string.settings_font_style, R.string.page_paper,
            R.string.settings_text_size, R.string.settings_text_alignment,
            R.string.notes_line_spacing, R.string.settings_heading_size,
            R.string.settings_accent_color, R.string.settings_themes
        )
    ),
    LOOK(
        R.string.settings_cat_look, R.string.notes_scope_document,
        CategoryScope.DOCUMENT,
        listOf(
            R.string.settings_external_color, R.string.settings_external_image
        )
    ),
    LAYOUT(
        R.string.notes_cat_layout, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.settings_page_moving, R.string.settings_page_direction,
            R.string.notes_page_margin, R.string.page_separator,
            R.string.notes_animations, R.string.settings_transition,
            R.string.settings_transition_speed
        )
    ),
    TOOLBAR(
        R.string.notes_cat_toolbar, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.settings_toolbar_icon_size, R.string.notes_toolbar_density,
            R.string.settings_toolbar_tools, R.string.notes_palette_title
        )
    ),
    GENERAL(
        R.string.notes_cat_general, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.settings_default_template, R.string.settings_confirm_delete,
            R.string.history_enabled, R.string.settings_reset_notes
        )
    ),
    IMPORT_EXPORT(
        R.string.notes_cat_import_export, R.string.notes_scope_document,
        CategoryScope.DOCUMENT,
        listOf(
            R.string.settings_settings_backup, R.string.settings_settings_restore,
            R.string.settings_theme_export, R.string.settings_theme_import
        )
    ),
    STORAGE(
        R.string.notes_cat_storage, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(R.string.notes_cat_storage)
    ),
    COMMANDS(
        R.string.settings_cat_commands, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.settings_commands_group, R.string.settings_mentions_group,
            R.string.settings_commands_enabled, R.string.settings_mentions_enabled
        )
    ),
    INTERACTIONS(
        R.string.settings_cat_interactions, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.settings_interactions_group,
            R.string.settings_interactions_long_press,
            R.string.settings_interactions_duration,
            R.string.settings_interactions_dismiss_scroll,
            R.string.settings_interactions_dismiss_edit
        )
    ),
    READING(
        R.string.settings_cat_reading, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.settings_reading_group,
            R.string.settings_reading_enabled,
            R.string.settings_reading_highlight_enabled,
            R.string.settings_reading_highlight_color
        )
    ),
    // Smart Colors + Tables (Phase 3) live in app Settings; the same
    // section is embedded here so every editor settings group (§11) is
    // reachable from the editor's own gear as well.
    SMART_COLORS(
        R.string.settings_cat_smart_colors, R.string.notes_scope_wide,
        CategoryScope.SECTION,
        listOf(
            R.string.smart_colors_title,
            R.string.smart_suggestions_title,
            R.string.smart_contrast_title,
            R.string.smart_default_palette_title,
            R.string.smart_palettes_title,
            R.string.tables_settings_title,
            R.string.tables_default_style_title,
            R.string.tables_saved_styles_title
        )
    )
}

/**
 * The gear's settings, as a hierarchy (spec §1–§2, vocabulary §1):
 * Overview (categories + search) → Category Detail → Preference Groups
 * (cards) → Rows, with dividers inside a card and spacing between cards.
 * It is drawn over the still-composed editor, so closing returns to the
 * exact page, caret, selection and scroll.
 *
 * Live Preview session (spec §7): every change applies immediately — the
 * editor behind and the Appearance preview show it at once. Done keeps
 * the session's changes; Cancel, or Back with uncommitted changes after
 * confirming, restores the exact values the session opened with —
 * including undoing "All pages in this document" writes (a theme
 * applied to all pages too), whose pre-write page styles are
 * snapshotted on the first such write. Theme
 * save/rename/duplicate/delete, imports/exports and cache clearing are
 * actions with their own confirmations, not session edits, and are not
 * undone by Cancel.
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
    extras: NotesSettingsExtras,
    onClose: () -> Unit
) {
    var category by remember { mutableStateOf<SettingsCategory?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PageSettingsFilter.ALL) }
    var confirmingDiscard by remember { mutableStateOf(false) }

    // The session snapshot: everything Cancel must restore, captured once
    // as the screen opens. The bundle is rebuilt from live values each
    // recomposition; dirty is simply "bundle differs from snapshot".
    val bundle = SessionBundle(
        overrides = overrides,
        defaults = defaults,
        swipeEnabled = swipeEnabled,
        animationsEnabled = animationsEnabled,
        historyEnabled = historyEnabled,
        pageMarginDp = pageMarginDp,
        lineSpacing = lineSpacing,
        toolbarCompact = toolbarCompact,
        bar = bar,
        palette = palette,
        documentInk = documentInk,
        documentFontSp = documentFontSp,
        coverUri = coverUri,
        icon = icon,
        pageMovingMode = extras.pageMovingMode,
        transitionStyle = extras.transitionStyle,
        transitionSpeed = extras.transitionSpeed,
        externalColor = extras.externalColor,
        externalImage = extras.externalImage,
        topToolbarColor = extras.topToolbarColor,
        toolbarColor = extras.toolbarColor,
        toolbarIconSize = extras.toolbarIconSize,
        confirmDelete = extras.confirmDelete,
        pageTemplate = extras.pageTemplate,
        editorAssist = extras.editorAssist,
        interactions = extras.interactions,
        readingMood = extras.readingMood,
        smartColors = extras.smartColors,
        tableDefaultStyle = extras.tableDefaultStyle
    )
    val snapshot = remember { bundle }
    // An All-pages write can change only other pages, leaving the bundle
    // untouched; it still makes the session dirty, so Cancel/Back ask.
    val dirty = bundle != snapshot || extras.documentScopeChanged

    fun restoreSnapshot() {
        val s = snapshot
        if (overrides != s.overrides) {
            onOverride(PageField.PAPER, s.overrides.paper)
            onOverride(PageField.BACKGROUND, s.overrides.background)
            onOverride(PageField.INK, s.overrides.ink)
            onOverride(PageField.SIZE, s.overrides.fontSp?.toString())
            onOverride(PageField.FONT, s.overrides.font)
            onOverride(PageField.MARGIN_COLOR, s.overrides.marginColor)
            onOverride(PageField.BACKGROUND_IMAGE, s.overrides.backgroundImage)
            onOverride(PageField.ALIGNMENT, s.overrides.alignment)
            onOverride(PageField.LINE_SPACING, s.overrides.lineSpacing?.toString())
            onOverride(PageField.HEADING_SIZE, s.overrides.headingScale?.toString())
            onOverride(PageField.ACCENT_COLOR, s.overrides.accentColor)
        }
        if (defaults != s.defaults) onDefaults { s.defaults }
        if (swipeEnabled != s.swipeEnabled) onSwipeEnabled(s.swipeEnabled)
        if (animationsEnabled != s.animationsEnabled) {
            onAnimationsEnabled(s.animationsEnabled)
        }
        if (historyEnabled != s.historyEnabled) onHistoryEnabled(s.historyEnabled)
        if (pageMarginDp != s.pageMarginDp) onPageMarginDp(s.pageMarginDp)
        if (lineSpacing != s.lineSpacing) onLineSpacing(s.lineSpacing)
        if (toolbarCompact != s.toolbarCompact) onToolbarCompact(s.toolbarCompact)
        if (bar != s.bar) extras.onSetBar(s.bar)
        if (palette != s.palette) extras.onSetPalette(s.palette)
        if (documentInk != s.documentInk || documentFontSp != s.documentFontSp) {
            onDocumentInkFont(s.documentInk, s.documentFontSp)
        }
        if ((coverUri != s.coverUri || icon != s.icon) &&
            extras.onCoverIconChange != null
        ) {
            extras.onCoverIconChange.invoke(s.coverUri, s.icon)
        }
        if (extras.pageMovingMode != s.pageMovingMode) {
            extras.onPageMovingMode(s.pageMovingMode)
        }
        if (extras.transitionStyle != s.transitionStyle) {
            extras.onTransitionStyle(s.transitionStyle)
        }
        if (extras.transitionSpeed != s.transitionSpeed) {
            extras.onTransitionSpeed(s.transitionSpeed)
        }
        if (extras.externalColor != s.externalColor) {
            extras.onExternalColor(s.externalColor)
        }
        if (extras.externalImage != s.externalImage) {
            extras.onExternalImage(s.externalImage)
        }
        if (extras.topToolbarColor != s.topToolbarColor) {
            extras.onTopToolbarColor(s.topToolbarColor)
        }
        if (extras.toolbarColor != s.toolbarColor) {
            extras.onToolbarColor(s.toolbarColor)
        }
        if (extras.toolbarIconSize != s.toolbarIconSize) {
            extras.onToolbarIconSize(s.toolbarIconSize)
        }
        if (extras.confirmDelete != s.confirmDelete) {
            extras.onConfirmDelete(s.confirmDelete)
        }
        if (extras.pageTemplate != s.pageTemplate) {
            extras.onPageTemplate(s.pageTemplate)
        }
        if (extras.editorAssist != s.editorAssist) {
            extras.onEditorAssist(s.editorAssist)
        }
        if (extras.interactions != s.interactions) {
            extras.onInteractions(s.interactions)
        }
        if (extras.readingMood != s.readingMood) {
            extras.onReadingMood(s.readingMood)
        }
        if (extras.smartColors != s.smartColors) {
            extras.onSmartColors(s.smartColors)
        }
        if (extras.tableDefaultStyle != s.tableDefaultStyle) {
            extras.onTableDefaultStyle(s.tableDefaultStyle)
        }
    }

    fun requestClose() {
        if (dirty) confirmingDiscard = true else onClose()
    }

    BackHandler {
        if (category != null) category = null else requestClose()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout)
                    .union(WindowInsets.navigationBars)
            )
    ) {
        // Top App Bar: back/close, title, and the session's Cancel/Done.
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (category != null) category = null else requestClose()
            }) {
                Icon(
                    if (category != null) {
                        Icons.AutoMirrored.Filled.ArrowBack
                    } else {
                        Icons.Filled.Close
                    },
                    contentDescription = stringResource(R.string.a11y_close)
                )
            }
            Text(
                text = category?.let { stringResource(it.titleRes) }
                    ?: stringResource(R.string.page_settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                if (dirty) {
                    extras.onCancelDocumentScope()
                    restoreSnapshot()
                }
                onClose()
            }) { Text(stringResource(R.string.common_cancel)) }
            TextButton(onClick = {
                extras.onCommitDocumentScope()
                onClose()
            }) {
                Text(
                    stringResource(R.string.common_done),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // One shape everywhere (round 3): the title, then the tabs that
        // belong to it, then one organised screen inside each tab. The
        // overview stays the first tab, so the search across every
        // category still has its own home.
        val tabIndex = category?.let { SettingsCategory.entries.indexOf(it) + 1 } ?: 0
        ScrollableTabRow(
            selectedTabIndex = tabIndex,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = tabIndex == 0,
                onClick = { category = null },
                text = {
                    Text(
                        stringResource(R.string.main_settings_overview),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            )
            SettingsCategory.entries.forEachIndexed { index, entry ->
                Tab(
                    selected = tabIndex == index + 1,
                    onClick = { category = entry },
                    text = {
                        Text(
                            stringResource(entry.titleRes),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        val open = category
        if (open == null) {
            SettingsOverview(
                query = query,
                onQueryChange = { query = it },
                filter = filter,
                onFilterChange = { filter = it },
                sessionChanged = dirty,
                onOpen = { category = it }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 32.dp)
            ) {
                when (open) {
                    SettingsCategory.APPEARANCE -> AppearanceCategory(
                        overrides = overrides,
                        defaults = defaults,
                        onOverride = onOverride,
                        onResetPage = onResetPage,
                        onDefaults = onDefaults,
                        onResetDefaults = onResetDefaults,
                        lineSpacing = lineSpacing,
                        onLineSpacing = onLineSpacing,
                        ground = ground,
                        documentInk = documentInk,
                        documentFontSp = documentFontSp,
                        onDocumentInkFont = onDocumentInkFont,
                        extras = extras,
                        onMessage = onMessage
                    )
                    SettingsCategory.LOOK -> LookCategory(
                        coverUri = coverUri,
                        icon = icon,
                        onPickCover = onPickCover,
                        onClearCover = onClearCover,
                        onIconChange = onIconChange,
                        extras = extras
                    )
                    SettingsCategory.LAYOUT -> LayoutCategory(
                        defaults = defaults,
                        onDefaults = onDefaults,
                        pageMarginDp = pageMarginDp,
                        onPageMarginDp = onPageMarginDp,
                        animationsEnabled = animationsEnabled,
                        onAnimationsEnabled = onAnimationsEnabled,
                        extras = extras
                    )
                    SettingsCategory.TOOLBAR -> ToolbarCategory(
                        toolbarCompact = toolbarCompact,
                        onToolbarCompact = onToolbarCompact,
                        bar = bar,
                        onToggleBarAction = onToggleBarAction,
                        palette = palette,
                        onTogglePalette = onTogglePalette,
                        ground = ground,
                        extras = extras
                    )
                    SettingsCategory.GENERAL -> GeneralCategory(
                        historyEnabled = historyEnabled,
                        onHistoryEnabled = onHistoryEnabled,
                        extras = extras
                    )
                    SettingsCategory.IMPORT_EXPORT -> ImportExportCategory(
                        showMarkdown = showMarkdown,
                        onExportPageMarkdown = onExportPageMarkdown,
                        onExportPagePdf = onExportPagePdf,
                        onExportDocumentMarkdown = onExportDocumentMarkdown,
                        onExportDocumentPdf = onExportDocumentPdf,
                        onImportMarkdownFile = onImportMarkdownFile,
                        onImportMarkdownFolder = onImportMarkdownFolder,
                        extras = extras
                    )
                    SettingsCategory.COMMANDS -> CommandsCategory(extras = extras)
                    SettingsCategory.INTERACTIONS ->
                        InteractionsCategory(extras = extras)
                    SettingsCategory.READING ->
                        ReadingCategory(extras = extras)
                    SettingsCategory.SMART_COLORS -> {
                        SettingsNote(
                            stringResource(
                                R.string.settings_smart_colors_session_note
                            )
                        )
                        com.blife_os.bisto.ui.settings.SmartColorsSection()
                    }
                    SettingsCategory.STORAGE -> StorageCategory(
                        documentPageCount = documentPageCount,
                        documentTextBytes = documentTextBytes,
                        onMessage = onMessage,
                        extras = extras
                    )
                }
            }
        }
    }

    if (confirmingDiscard) {
        AlertDialog(
            onDismissRequest = { confirmingDiscard = false },
            title = { Text(stringResource(R.string.settings_discard_title)) },
            text = { Text(stringResource(R.string.settings_discard_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDiscard = false
                    extras.onCancelDocumentScope()
                    restoreSnapshot()
                    onClose()
                }) {
                    Text(
                        stringResource(R.string.settings_discard),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmingDiscard = false }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    TextButton(onClick = {
                        confirmingDiscard = false
                        extras.onCommitDocumentScope()
                        onClose()
                    }) { Text(stringResource(R.string.common_done)) }
                }
            }
        )
    }
}

private data class SessionBundle(
    val overrides: PageOverrides,
    val defaults: PageDefaults.Document,
    val swipeEnabled: Boolean,
    val animationsEnabled: Boolean,
    val historyEnabled: Boolean,
    val pageMarginDp: Int,
    val lineSpacing: Float,
    val toolbarCompact: Boolean,
    val bar: List<EditorAction>,
    val palette: List<String>,
    val documentInk: String,
    val documentFontSp: Float,
    val coverUri: String?,
    val icon: String,
    val pageMovingMode: PageMovingMode,
    val transitionStyle: TransitionStyle,
    val transitionSpeed: TransitionSpeed,
    val externalColor: String?,
    val externalImage: String?,
    val topToolbarColor: String?,
    val toolbarColor: String?,
    val toolbarIconSize: ToolbarIconSize,
    val confirmDelete: Boolean,
    val pageTemplate: PageTemplate,
    val editorAssist: EditorAssistSettings,
    val interactions: InteractionSettings,
    val readingMood: com.blife_os.bisto.core.ReadingMoodSettings,
    val smartColors: com.blife_os.bisto.core.SmartColorSettings,
    val tableDefaultStyle: com.blife_os.bisto.core.Tables.TableColors
)

/**
 * Overview: categories, with Search over category and setting titles at
 * this level, and Filter by scope (this page / document / section-wide)
 * or changed-in-this-session — distinct from Search, as everywhere.
 */
@Composable
private fun SettingsOverview(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: PageSettingsFilter,
    onFilterChange: (PageSettingsFilter) -> Unit,
    sessionChanged: Boolean,
    onOpen: (SettingsCategory) -> Unit
) {
    val categories = SettingsCategory.entries
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 32.dp)
    ) {
        SettingsNote(stringResource(R.string.settings_page_settings_explanation))
        Spacer(Modifier.size(10.dp))
        SettingsSearchFilterBarOptions(
            query = query,
            onQueryChange = onQueryChange,
            filter = filter,
            onFilterChange = onFilterChange,
            options = listOf(
                PageSettingsFilter.ALL to R.string.settings_filter_all,
                PageSettingsFilter.PAGE to R.string.settings_filter_scope_page,
                PageSettingsFilter.DOCUMENT to
                    R.string.settings_filter_scope_document,
                PageSettingsFilter.SECTION to
                    R.string.settings_filter_scope_section,
                PageSettingsFilter.CHANGED to R.string.settings_filter_changed
            ),
            allValue = PageSettingsFilter.ALL
        )
        Spacer(Modifier.size(14.dp))
        val shown = categories.filter { entry ->
            val scopeMatches = when (filter) {
                PageSettingsFilter.ALL -> true
                PageSettingsFilter.PAGE -> entry.scope == CategoryScope.PAGE
                PageSettingsFilter.DOCUMENT ->
                    entry.scope == CategoryScope.DOCUMENT
                PageSettingsFilter.SECTION ->
                    entry.scope == CategoryScope.SECTION
                // Changed is judged for the session as a whole here; the
                // Appearance rows label each setting's own state.
                PageSettingsFilter.CHANGED -> sessionChanged
            }
            val searchMatches = query.isBlank() ||
                stringResource(entry.titleRes).contains(query, ignoreCase = true) ||
                stringResource(entry.bodyRes).contains(query, ignoreCase = true) ||
                entry.settingTitleRes.any {
                    stringResource(it).contains(query, ignoreCase = true)
                }
            scopeMatches && searchMatches
        }
        if (shown.isEmpty()) {
            SettingsNote(stringResource(R.string.settings_search_no_results))
        } else {
            SettingsCardGroup {
                shown.forEachIndexed { index, entry ->
                    if (index > 0) SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(entry.titleRes),
                        body = stringResource(entry.bodyRes),
                        onClick = { onOpen(entry) }
                    )
                }
            }
        }
    }
}

/**
 * Appearance: one set of rows showing this page's resolved look. Editing
 * any page-changing setting opens the small centred scope popup —
 * This page only / All pages in this document / New pages — and nothing
 * is written until Apply; Cancel applies nothing, and only the edited
 * setting is affected. The layers are never silently merged. Top and
 * Bottom Toolbar Colours live here in Appearance (beside Margin Colour),
 * each colouring its actual bar; they are section settings and are
 * labelled as such. Line spacing, heading size and accent colour are
 * page fields like the rest: per-page override over the section default.
 */
@Composable
private fun AppearanceCategory(
    overrides: PageOverrides,
    defaults: PageDefaults.Document,
    onOverride: (PageField, String?) -> Unit,
    onResetPage: () -> Unit,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    onResetDefaults: () -> Unit,
    lineSpacing: Float,
    onLineSpacing: (Float) -> Unit,
    ground: Long,
    documentInk: String,
    documentFontSp: Float,
    onDocumentInkFont: (String, Float) -> Unit,
    extras: NotesSettingsExtras,
    onMessage: (String) -> Unit
) {
    val resolved = PageDefaults.resolvePageLook(
        defaults.look,
        PageOverrides.fromDocument(documentInk, documentFontSp),
        overrides
    )
    val overridden = PageDefaults.overridden(overrides)
    var pending by remember { mutableStateOf<PendingScopeChange?>(null) }

    fun updateDefault(block: (PageLook) -> PageLook) =
        onDefaults { it.copy(look = block(it.look)) }

    /** One edited setting, held until the scope popup confirms. */
    fun request(
        title: String,
        field: PageField,
        value: String?,
        defaultBlock: (PageLook) -> PageLook
    ) {
        pending = PendingScopeChange(title) { scope ->
            when (scope) {
                PageSettingScope.THIS_PAGE -> onOverride(field, value)
                PageSettingScope.ALL_PAGES_IN_DOCUMENT ->
                    extras.onApplyToDocument(field, value)
                PageSettingScope.NEW_PAGES -> updateDefault(defaultBlock)
            }
        }
    }

    SettingsSection(
        stringResource(R.string.settings_preview),
        stringResource(R.string.notes_scope_page)
    ) {
        AppearancePreview(
            look = resolved,
            lineSpacing = PageDefaults.resolveLineSpacing(lineSpacing, overrides),
            ground = ground,
            externalColor = extras.externalColor,
            externalImage = extras.externalImage
        )
        SettingsNote(stringResource(R.string.settings_scope_appearance_note))
    }

    SettingsSection(
        stringResource(R.string.settings_cat_appearance),
        stringResource(R.string.notes_scope_page)
    ) {
        val textColorTitle = stringResource(R.string.settings_text_color)
        ScopeRow(
            title = textColorTitle,
            inherited = PageField.INK !in overridden,
            onReset = { onOverride(PageField.INK, null) }
        ) {
            SettingsColorRow(
                title = textColorTitle,
                value = inkPickerHex(resolved.ink, ground),
                valueLabel = inkValueLabel(resolved.ink),
                allowClear = true,
                clearLabel = stringResource(R.string.settings_value_auto),
                contrastGround = BlifeColor.hex(
                    blifeColorOrNull(resolved.background)?.let {
                        (it.value shr 32).toLong()
                    } ?: ground
                ),
                sampleColors = extras.documentColors,
                onValueChange = { chosen ->
                    val value = chosen ?: "auto"
                    request(textColorTitle, PageField.INK, value) {
                        it.copy(ink = value)
                    }
                }
            )
        }
        SettingsDivider()
        val pageColorTitle = stringResource(R.string.settings_page_color)
        ScopeRow(
            title = pageColorTitle,
            inherited = PageField.BACKGROUND !in overridden,
            onReset = { onOverride(PageField.BACKGROUND, null) }
        ) {
            SettingsColorRow(
                title = pageColorTitle,
                value = resolved.background,
                valueLabel = resolved.background
                    ?: stringResource(R.string.page_background_none),
                allowClear = true,
                clearLabel = stringResource(R.string.page_background_none),
                sampleColors = extras.documentColors,
                onValueChange = { chosen ->
                    request(pageColorTitle, PageField.BACKGROUND, chosen) {
                        it.copy(background = chosen)
                    }
                }
            )
        }
        SettingsDivider()
        // Page background image: select / change / remove, colour kept.
        // Choosing the scope comes first; the picker then writes there.
        val bgImageTitle = stringResource(R.string.settings_page_bg_image)
        ScopeRow(
            title = bgImageTitle,
            inherited = PageField.BACKGROUND_IMAGE !in overridden,
            onReset = { onOverride(PageField.BACKGROUND_IMAGE, null) }
        ) {
            ImageSettingRow(
                title = bgImageTitle,
                imagePath = resolved.backgroundImage,
                onPick = {
                    pending = PendingScopeChange(bgImageTitle) { scope ->
                        when (scope) {
                            PageSettingScope.THIS_PAGE -> extras.onPickPageImage()
                            PageSettingScope.ALL_PAGES_IN_DOCUMENT ->
                                extras.onPickDocumentImage()
                            PageSettingScope.NEW_PAGES ->
                                extras.onPickDefaultImage()
                        }
                    }
                },
                onRemove = {
                    request(bgImageTitle, PageField.BACKGROUND_IMAGE, null) {
                        it.copy(backgroundImage = null)
                    }
                }
            )
        }
        SettingsNote(stringResource(R.string.settings_image_note))
        SettingsDivider()
        val marginTitle = stringResource(R.string.settings_margin_color)
        ScopeRow(
            title = marginTitle,
            inherited = PageField.MARGIN_COLOR !in overridden,
            onReset = { onOverride(PageField.MARGIN_COLOR, null) }
        ) {
            SettingsColorRow(
                title = marginTitle,
                value = resolved.marginColor,
                valueLabel = resolved.marginColor
                    ?: stringResource(R.string.page_background_none),
                allowClear = true,
                clearLabel = stringResource(R.string.page_background_none),
                sampleColors = extras.documentColors,
                onValueChange = { chosen ->
                    request(marginTitle, PageField.MARGIN_COLOR, chosen) {
                        it.copy(marginColor = chosen)
                    }
                }
            )
        }
        SettingsDivider()
        // Top Toolbar Colour, in Appearance with Margin Colour, colouring
        // the actual top bar. Section setting, independent of the page.
        ToolbarPreview(top = true, hex = extras.topToolbarColor)
        SettingsColorRow(
            title = stringResource(R.string.settings_top_toolbar_color),
            body = stringResource(R.string.settings_top_toolbar_body),
            value = extras.topToolbarColor,
            valueLabel = extras.topToolbarColor
                ?: stringResource(R.string.page_background_none),
            allowClear = true,
            clearLabel = stringResource(R.string.page_background_none),
            sampleColors = extras.documentColors,
            onValueChange = extras.onTopToolbarColor
        )
        SettingsDivider()
        ToolbarPreview(top = false, hex = extras.toolbarColor)
        SettingsColorRow(
            title = stringResource(R.string.settings_bottom_toolbar_color),
            body = stringResource(R.string.settings_bottom_toolbar_body),
            value = extras.toolbarColor,
            valueLabel = extras.toolbarColor
                ?: stringResource(R.string.page_background_none),
            allowClear = true,
            clearLabel = stringResource(R.string.page_background_none),
            sampleColors = extras.documentColors,
            onValueChange = extras.onToolbarColor
        )
        SettingsDivider()
        val fontTitle = stringResource(R.string.settings_font_style)
        ScopeRow(
            title = fontTitle,
            inherited = PageField.FONT !in overridden,
            onReset = { onOverride(PageField.FONT, null) }
        ) {
            FloatingMenuRow(
                title = fontTitle,
                valueLabel = stringResource(
                    when (resolved.font) {
                        "serif" -> R.string.font_serif
                        "mono" -> R.string.font_mono
                        else -> R.string.font_sans
                    }
                ),
                options = listOf(
                    "sans" to R.string.font_sans,
                    "serif" to R.string.font_serif,
                    "mono" to R.string.font_mono
                ),
                selectedKey = resolved.font,
                onPick = { key ->
                    request(fontTitle, PageField.FONT, key) { it.copy(font = key) }
                }
            )
        }
        SettingsDivider()
        val paperTitle = stringResource(R.string.page_paper)
        ScopeRow(
            title = paperTitle,
            inherited = PageField.PAPER !in overridden,
            onReset = { onOverride(PageField.PAPER, null) }
        ) {
            FloatingMenuRow(
                title = paperTitle,
                valueLabel = stringResource(
                    paperLabel(PaperStyle.fromKey(resolved.paper))
                ),
                options = PaperStyle.entries.map { it.key to paperLabel(it) },
                selectedKey = resolved.paper,
                onPick = { key ->
                    request(paperTitle, PageField.PAPER, key) {
                        it.copy(paper = key)
                    }
                }
            )
        }
        SettingsDivider()
        val sizeTitle = stringResource(R.string.settings_text_size)
        ScopeRow(
            title = sizeTitle,
            inherited = PageField.SIZE !in overridden,
            onReset = { onOverride(PageField.SIZE, null) }
        ) {
            SettingsLabelledContent(title = sizeTitle) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotesSettings.textSizeChoices.forEach { size ->
                        FilterChip(
                            selected = resolved.fontSp == size.toFloat(),
                            onClick = {
                                request(
                                    sizeTitle, PageField.SIZE,
                                    size.toFloat().toString()
                                ) { it.copy(fontSp = size.toFloat()) }
                            },
                            label = { Text(size.toString()) }
                        )
                    }
                }
            }
        }
        SettingsDivider()
        val alignmentTitle = stringResource(R.string.settings_text_alignment)
        ScopeRow(
            title = alignmentTitle,
            inherited = PageField.ALIGNMENT !in overridden,
            onReset = { onOverride(PageField.ALIGNMENT, null) }
        ) {
            SettingsLabelledContent(title = alignmentTitle) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        BlockAlign.START to R.string.editor_align_start,
                        BlockAlign.CENTER to R.string.editor_align_center,
                        BlockAlign.END to R.string.editor_align_end,
                        BlockAlign.JUSTIFY to R.string.settings_align_justify
                    ).forEach { (align, label) ->
                        FilterChip(
                            selected = resolved.alignment == align.name,
                            onClick = {
                                request(
                                    alignmentTitle, PageField.ALIGNMENT, align.name
                                ) { it.copy(alignment = align.name) }
                            },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
            }
        }
        SettingsDivider()
        // Line Spacing: per-page override over the section default, with
        // the same three scopes as every other page field. "New pages"
        // writes the section default the other scopes inherit from.
        val spacingTitle = stringResource(R.string.notes_line_spacing)
        ScopeRow(
            title = spacingTitle,
            inherited = PageField.LINE_SPACING !in overridden,
            onReset = { onOverride(PageField.LINE_SPACING, null) }
        ) {
            SettingsLabelledContent(title = spacingTitle) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val resolvedSpacing = PageDefaults
                        .resolveLineSpacing(lineSpacing, overrides)
                    NotesSettings.lineSpacingChoices.forEach { spacing ->
                        FilterChip(
                            selected = resolvedSpacing == spacing,
                            onClick = {
                                pending = PendingScopeChange(spacingTitle) { scope ->
                                    when (scope) {
                                        PageSettingScope.THIS_PAGE -> onOverride(
                                            PageField.LINE_SPACING,
                                            spacing.toString()
                                        )
                                        PageSettingScope.ALL_PAGES_IN_DOCUMENT ->
                                            extras.onApplyToDocument(
                                                PageField.LINE_SPACING,
                                                spacing.toString()
                                            )
                                        PageSettingScope.NEW_PAGES ->
                                            onLineSpacing(spacing)
                                    }
                                }
                            },
                            label = { Text(spacing.toString()) }
                        )
                    }
                }
            }
        }
        SettingsDivider()
        val headingTitle = stringResource(R.string.settings_heading_size)
        ScopeRow(
            title = headingTitle,
            inherited = PageField.HEADING_SIZE !in overridden,
            onReset = { onOverride(PageField.HEADING_SIZE, null) }
        ) {
            SettingsLabelledContent(title = headingTitle) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotesSettings.headingScaleChoices.forEach { scale ->
                        FilterChip(
                            selected = resolved.headingScale == scale,
                            onClick = {
                                request(
                                    headingTitle, PageField.HEADING_SIZE,
                                    scale.toString()
                                ) { it.copy(headingScale = scale) }
                            },
                            label = {
                                Text(
                                    stringResource(
                                        when (scale) {
                                            0.85f ->
                                                R.string.settings_heading_compact
                                            1.15f -> R.string.settings_heading_large
                                            1.3f -> R.string.settings_heading_extra
                                            else ->
                                                R.string.settings_heading_default
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
        SettingsDivider()
        val accentTitle = stringResource(R.string.settings_accent_color)
        ScopeRow(
            title = accentTitle,
            inherited = PageField.ACCENT_COLOR !in overridden,
            onReset = { onOverride(PageField.ACCENT_COLOR, null) }
        ) {
            SettingsColorRow(
                title = accentTitle,
                body = stringResource(R.string.settings_accent_color_body),
                value = resolved.accentColor,
                valueLabel = resolved.accentColor
                    ?: stringResource(R.string.settings_value_auto),
                allowClear = true,
                clearLabel = stringResource(R.string.settings_value_auto),
                sampleColors = extras.documentColors,
                onValueChange = { chosen ->
                    request(accentTitle, PageField.ACCENT_COLOR, chosen) {
                        it.copy(accentColor = chosen)
                    }
                }
            )
        }
        // Resets: each layer's own, explicitly labelled.
        if (overrides.any) {
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_use_section_default),
                body = stringResource(R.string.notes_reset_page_body),
                onClick = onResetPage
            )
        }
        if (defaults.look != PageLook()) {
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.notes_reset_defaults),
                onClick = onResetDefaults
            )
        }
        if (documentInk.isNotBlank() || documentFontSp > 0f) {
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.notes_doc_style_clear),
                onClick = { onDocumentInkFont("", 0f) }
            )
        }
    }

    ThemesSection(
        defaults = defaults,
        currentLook = resolved,
        onDefaults = onDefaults,
        onOverride = onOverride,
        lineSpacing = lineSpacing,
        onLineSpacing = onLineSpacing,
        ground = ground,
        extras = extras,
        onMessage = onMessage
    )

    pending?.let { change ->
        SettingsScopeDialog(
            settingTitle = change.title,
            onConfirm = { scope ->
                pending = null
                change.apply(scope)
            },
            onDismiss = { pending = null }
        )
    }
}

/** One edited setting waiting for its scope confirmation. */
private class PendingScopeChange(
    val title: String,
    val apply: (PageSettingScope) -> Unit
)

/**
 * One Appearance row with its state: whether this page chose the setting
 * itself or inherits it, with a per-setting reset to inheriting.
 */
@Composable
private fun ScopeRow(
    title: String,
    inherited: Boolean,
    onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(
                    if (inherited) R.string.page_inherited
                    else R.string.page_overridden
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (inherited) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            if (!inherited) {
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.page_reset))
                }
            }
        }
        content()
    }
}

/** A value row opening an anchored Floating Menu (overlay, no layout shift). */
@Composable
private fun FloatingMenuRow(
    title: String,
    valueLabel: String,
    options: List<Pair<String, Int>>,
    selectedKey: String,
    onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button) { expanded = true }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = " ▾",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, labelRes) ->
                DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    trailingIcon = if (key == selectedKey) {
                        {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onPick(key)
                    }
                )
            }
        }
    }
}

/** Image setting row: thumbnail, choose/change, remove. */
@Composable
private fun ImageSettingRow(
    title: String,
    imagePath: String?,
    onPick: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (imagePath == null) {
                    stringResource(R.string.settings_image_none)
                } else {
                    imagePath.substringAfterLast('/')
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (imagePath != null) {
            UriImage(
                uri = imagePath,
                contentDescription = title,
                modifier = Modifier
                    .size(width = 52.dp, height = 40.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.size(8.dp))
        }
        TextButton(onClick = onPick) {
            Text(
                stringResource(
                    if (imagePath == null) {
                        R.string.settings_image_pick
                    } else {
                        R.string.settings_image_change
                    }
                )
            )
        }
        if (imagePath != null) {
            TextButton(onClick = onRemove) {
                Text(stringResource(R.string.settings_image_remove))
            }
        }
    }
}

/** The live preview: external ground, margin frame, page, sample words. */
@Composable
private fun AppearancePreview(
    look: PageLook,
    lineSpacing: Float,
    ground: Long,
    externalColor: String?,
    externalImage: String?
) {
    val pageGround = blifeColorOrNull(look.background)
        ?: MaterialTheme.colorScheme.background
    val ink = Color(TextInk.resolveValue(look.ink, ground))
    val lettering = when (look.font) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                blifeColorOrNull(externalColor)
                    ?: MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp)
            )
    ) {
        if (externalImage != null) {
            UriImage(
                uri = externalImage,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(blifeColorOrNull(look.marginColor) ?: pageGround)
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(pageGround)
            ) {
                if (look.backgroundImage != null) {
                    UriImage(
                        uri = look.backgroundImage,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                PagePaper(
                    style = PaperStyle.fromKey(look.paper),
                    colour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                )
                Text(
                    text = stringResource(R.string.settings_preview_sample),
                    color = ink,
                    fontFamily = lettering,
                    fontSize = look.fontSp.sp,
                    lineHeight = (look.fontSp * lineSpacing).sp,
                    textAlign = when (look.alignment) {
                        BlockAlign.CENTER.name -> TextAlign.Center
                        BlockAlign.END.name -> TextAlign.End
                        BlockAlign.JUSTIFY.name -> TextAlign.Justify
                        else -> TextAlign.Start
                    },
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun inkValueLabel(value: String?): String = when {
    value.isNullOrBlank() || value == "auto" ->
        stringResource(R.string.settings_value_auto)
    BlifeColor.normalize(value) != null -> BlifeColor.normalize(value)!!
    else -> value
}

private fun inkPickerHex(value: String?, ground: Long): String? =
    BlifeColor.normalize(value)
        ?: value?.takeIf { it.isNotBlank() && it != "auto" }
            ?.let { BlifeColor.hex(TextInk.resolveValue(it, ground)) }

/**
 * Themes: the action opens the centred Themes popup (browse by user
 * category, apply, save current, export/import, manage categories) —
 * never an inline list. Saved themes are global, shared by Notes and
 * Ideas; applying one here goes through the three-scope popup. Global
 * Looks stay apart: applying one to this section maps its colours into
 * section values through the same scope choice, and applying it to the
 * whole app is its own explicit action.
 */
@Composable
private fun ThemesSection(
    defaults: PageDefaults.Document,
    currentLook: PageLook,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    onOverride: (PageField, String?) -> Unit,
    lineSpacing: Float,
    onLineSpacing: (Float) -> Unit,
    ground: Long,
    extras: NotesSettingsExtras,
    onMessage: (String) -> Unit
) {
    var themesOpen by remember { mutableStateOf(false) }
    var pendingTheme by remember { mutableStateOf<NotesTheme?>(null) }
    val appliedMessage = stringResource(R.string.settings_theme_applied)

    fun applyTheme(theme: NotesTheme, scope: PageSettingScope) {
        // The page-look fields go to the chosen scope. External/top/bottom
        // toolbar colours and line spacing are section settings, so they
        // are written only for the New pages (section defaults) scope.
        val fields = listOf(
            PageField.PAPER to theme.look.paper,
            PageField.BACKGROUND to theme.look.background,
            PageField.INK to theme.look.ink,
            PageField.SIZE to theme.look.fontSp.toString(),
            PageField.FONT to theme.look.font,
            PageField.MARGIN_COLOR to theme.look.marginColor,
            PageField.BACKGROUND_IMAGE to theme.look.backgroundImage,
            PageField.ALIGNMENT to theme.look.alignment,
            PageField.LINE_SPACING to theme.lineSpacing.toString(),
            PageField.HEADING_SIZE to theme.look.headingScale.toString(),
            PageField.ACCENT_COLOR to theme.look.accentColor
        )
        when (scope) {
            PageSettingScope.THIS_PAGE ->
                fields.forEach { (field, value) -> onOverride(field, value) }
            PageSettingScope.ALL_PAGES_IN_DOCUMENT ->
                fields.forEach { (field, value) ->
                    extras.onApplyToDocument(field, value)
                }
            PageSettingScope.NEW_PAGES -> {
                onDefaults { it.copy(look = theme.look) }
                extras.onExternalColor(theme.externalColor)
                extras.onTopToolbarColor(theme.topToolbarColor)
                extras.onToolbarColor(theme.toolbarColor)
                onLineSpacing(NotesSettings.clampLineSpacing(theme.lineSpacing))
            }
        }
        onMessage(appliedMessage)
    }

    SettingsSection(
        stringResource(R.string.settings_theme_section),
        stringResource(R.string.notes_scope_default)
    ) {
        SettingsActionRow(
            title = stringResource(R.string.settings_themes),
            body = stringResource(R.string.settings_theme_browse_body),
            onClick = { themesOpen = true }
        )
    }

    SettingsSection(
        stringResource(R.string.settings_theme_global),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsNote(stringResource(R.string.settings_theme_global_note))
        val globals = (Looks.presets + extras.savedLooks)
            .distinctBy { it.name }
        globals.forEachIndexed { index, look ->
            if (index > 0) SettingsDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(look.background, look.surface, look.accent, look.ink)
                        .forEach { hex ->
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
                Text(
                    text = look.name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    pendingTheme = NotesThemes.fromLook(look)
                }) {
                    Text(stringResource(R.string.settings_theme_apply_notes))
                }
                TextButton(onClick = { extras.onApplyLookToApp(look) }) {
                    Text(stringResource(R.string.settings_theme_apply_app))
                }
            }
        }
    }

    if (themesOpen) {
        ThemesPopupDialog(
            themes = extras.notesThemes,
            categories = extras.themeCategories,
            onThemes = extras.onNotesThemes,
            onCategories = extras.onThemeCategories,
            currentTheme = { name, category ->
                NotesTheme(
                    name = name,
                    category = category,
                    // Save what this page actually looks like (resolved
                    // through overrides), not the section defaults.
                    look = currentLook,
                    externalColor = extras.externalColor,
                    topToolbarColor = extras.topToolbarColor,
                    toolbarColor = extras.toolbarColor,
                    lineSpacing = lineSpacing
                )
            },
            onApply = { theme ->
                themesOpen = false
                pendingTheme = theme
            },
            onExport = extras.onExportThemes,
            onImport = extras.onImportThemes,
            previewContent = { theme ->
                AppearancePreview(
                    look = theme.look,
                    lineSpacing = theme.lineSpacing,
                    ground = ground,
                    externalColor = theme.externalColor,
                    externalImage = null
                )
            },
            onDismiss = { themesOpen = false }
        )
    }

    pendingTheme?.let { theme ->
        SettingsScopeDialog(
            settingTitle = theme.name,
            initial = PageSettingScope.THIS_PAGE,
            onConfirm = { scope ->
                pendingTheme = null
                applyTheme(theme, scope)
            },
            onDismiss = { pendingTheme = null }
        )
    }
}

/**
 * Look (spec §2.2): the document's external face — external colour and
 * image behind the page, cover photo, page icon. Internal page colours
 * live in Appearance; the two are never merged.
 */
@Composable
private fun LookCategory(
    coverUri: String?,
    icon: String,
    onPickCover: (() -> Unit)?,
    onClearCover: (() -> Unit)?,
    onIconChange: ((String) -> Unit)?,
    extras: NotesSettingsExtras
) {
    SettingsSection(
        stringResource(R.string.settings_cat_look),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsNote(stringResource(R.string.settings_external_note))
        SettingsColorRow(
            title = stringResource(R.string.settings_external_color),
            value = extras.externalColor,
            valueLabel = extras.externalColor
                ?: stringResource(R.string.page_background_none),
            allowClear = true,
            clearLabel = stringResource(R.string.page_background_none),
            sampleColors = extras.documentColors,
            onValueChange = extras.onExternalColor
        )
        SettingsDivider()
        ImageSettingRow(
            title = stringResource(R.string.settings_external_image),
            imagePath = extras.externalImage,
            onPick = extras.onPickExternalImage,
            onRemove = { extras.onExternalImage(null) }
        )
    }
    if (onPickCover != null || onIconChange != null) {
        CoverIconContent(
            coverUri = coverUri,
            icon = icon,
            onPickCover = onPickCover,
            onClearCover = onClearCover,
            onIconChange = onIconChange
        )
    }
}

/** Layout / Interaction (spec §2.3). */
@Composable
private fun LayoutCategory(
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    pageMarginDp: Int,
    onPageMarginDp: (Int) -> Unit,
    animationsEnabled: Boolean,
    onAnimationsEnabled: (Boolean) -> Unit,
    extras: NotesSettingsExtras
) {
    SettingsSection(
        stringResource(R.string.notes_cat_layout),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsLabelledContent(
            title = stringResource(R.string.settings_page_moving),
            body = stringResource(R.string.settings_moving_note)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = extras.pageMovingMode == PageMovingMode.SWIPE,
                    onClick = { extras.onPageMovingMode(PageMovingMode.SWIPE) },
                    label = { Text(stringResource(R.string.settings_moving_swipe)) }
                )
                FilterChip(
                    selected = extras.pageMovingMode == PageMovingMode.BUTTONS,
                    onClick = { extras.onPageMovingMode(PageMovingMode.BUTTONS) },
                    label = { Text(stringResource(R.string.settings_moving_buttons)) }
                )
            }
        }
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_page_direction)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = defaults.nav == PageNav.HORIZONTAL,
                    onClick = { onDefaults { it.copy(nav = PageNav.HORIZONTAL) } },
                    label = { Text(stringResource(R.string.settings_direction_rl)) }
                )
                FilterChip(
                    selected = defaults.nav == PageNav.VERTICAL,
                    onClick = { onDefaults { it.copy(nav = PageNav.VERTICAL) } },
                    label = { Text(stringResource(R.string.settings_direction_ud)) }
                )
            }
        }
        SettingsDivider()
        // Page Margin: numeric slider, 10–32, value shown (vocabulary §6).
        var marginDraft by remember(pageMarginDp) {
            mutableFloatStateOf(pageMarginDp.toFloat())
        }
        SettingsLabelledContent(
            title = stringResource(R.string.notes_page_margin) +
                " · " + marginDraft.roundToInt()
        ) {
            Slider(
                value = marginDraft,
                onValueChange = { marginDraft = it },
                onValueChangeFinished = {
                    onPageMarginDp(
                        NotesSettings.clampMarginDp(marginDraft.roundToInt())
                    )
                },
                valueRange = NotesSettings.MIN_MARGIN_DP.toFloat()..
                    NotesSettings.MAX_MARGIN_DP.toFloat(),
                steps = NotesSettings.MAX_MARGIN_DP - NotesSettings.MIN_MARGIN_DP - 1
            )
        }
        SettingsDivider()
        SettingsLabelledContent(title = stringResource(R.string.page_separator)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.notes_animations),
            body = stringResource(R.string.notes_animations_body),
            checked = animationsEnabled,
            onCheckedChange = onAnimationsEnabled
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_transition)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TransitionStyle.SLIDE to R.string.settings_transition_slide,
                    TransitionStyle.FADE to R.string.settings_transition_fade,
                    TransitionStyle.NONE to R.string.settings_transition_none
                ).forEach { (style, label) ->
                    FilterChip(
                        selected = extras.transitionStyle == style,
                        onClick = { extras.onTransitionStyle(style) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_transition_speed)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    TransitionSpeed.SLOW to R.string.settings_speed_slow,
                    TransitionSpeed.NORMAL to R.string.settings_speed_normal,
                    TransitionSpeed.FAST to R.string.settings_speed_fast
                ).forEach { (speed, label) ->
                    FilterChip(
                        selected = extras.transitionSpeed == speed,
                        onClick = { extras.onTransitionSpeed(speed) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    }
}

/**
 * Toolbar: Multi-Select List for shown/hidden tools plus a Reorderable
 * List (drag handles) for their order, icon size, density, and the ink
 * palette. Toolbar colours are in Appearance. Hidden is never deleted.
 */
@Composable
private fun ToolbarCategory(
    toolbarCompact: Boolean,
    onToolbarCompact: (Boolean) -> Unit,
    bar: List<EditorAction>,
    onToggleBarAction: (EditorAction) -> Unit,
    palette: List<String>,
    onTogglePalette: (String) -> Unit,
    ground: Long,
    extras: NotesSettingsExtras
) {
    SettingsSection(
        stringResource(R.string.notes_cat_toolbar),
        stringResource(R.string.notes_scope_wide)
    ) {
        // Top/Bottom Toolbar Colours live in Appearance, beside Margin
        // Colour; this group keeps icon size, density, tools and palette.
        SettingsLabelledContent(
            title = stringResource(R.string.settings_toolbar_icon_size)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    ToolbarIconSize.SMALL to R.string.settings_size_small,
                    ToolbarIconSize.MEDIUM to R.string.settings_size_medium,
                    ToolbarIconSize.LARGE to R.string.settings_size_large
                ).forEach { (size, label) ->
                    FilterChip(
                        selected = extras.toolbarIconSize == size,
                        onClick = { extras.onToolbarIconSize(size) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.notes_toolbar_density)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        }
    }

    SettingsSection(
        stringResource(R.string.settings_toolbar_tools),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsNote(stringResource(R.string.settings_toolbar_tools_note))
        Spacer(Modifier.size(6.dp))
        // Shown tools first, in the writer's own order, each with a drag
        // handle; hidden tools below, still listed, never deleted.
        val shown = EditorToolbarModel.editingOnly(bar)
        val hidden = EditorAction.entries
            .filter { it !in EditorToolbarModel.notInBottomToolbar }
            .filter { it !in shown }
        shown.forEachIndexed { index, action ->
            ReorderableToolRow(
                action = action,
                shown = true,
                locked = action in EditorToolbarModel.alwaysOn,
                onToggle = { onToggleBarAction(action) },
                onMove = { delta ->
                    val target = (index + delta).coerceIn(shown.indices)
                    if (target != index) {
                        // Store the shown tools in their new order, keeping
                        // any non-toolbar keys the selection still holds.
                        val movedShown = EditorToolbarModel.move(shown, index, target)
                        extras.onSetBar(movedShown + bar.filter { it !in movedShown })
                    }
                }
            )
            if (index < shown.lastIndex) SettingsDivider()
        }
        if (hidden.isNotEmpty()) {
            Spacer(Modifier.size(10.dp))
            hidden.forEachIndexed { index, action ->
                ReorderableToolRow(
                    action = action,
                    shown = false,
                    locked = false,
                    onToggle = { onToggleBarAction(action) },
                    onMove = {}
                )
                if (index < hidden.lastIndex) SettingsDivider()
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_toolbar_reset),
            onClick = extras.onResetBar
        )
    }

    SettingsSection(
        stringResource(R.string.notes_palette_title),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsNote(stringResource(R.string.notes_palette_body))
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
    }
}

/**
 * One toolbar tool: drag handle (shown tools), glyph, name, and the
 * show/hide checkbox. Dragging the handle moves the tool a row at a
 * time through [onMove]; the stored order is what the editor draws.
 */
@Composable
private fun ReorderableToolRow(
    action: EditorAction,
    shown: Boolean,
    locked: Boolean,
    onToggle: () -> Unit,
    onMove: (Int) -> Unit
) {
    val density = LocalDensity.current
    var rowHeightPx by remember { mutableStateOf(0) }
    val latestOnMove by rememberUpdatedState(onMove)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowHeightPx = it.height }
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !locked) { onToggle() }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (shown) {
            Icon(
                Icons.Filled.Menu,
                contentDescription = stringResource(R.string.settings_toolbar_tools),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(40.dp)
                    .padding(8.dp)
                    .pointerInput(action) {
                        var remainder = 0f
                        detectVerticalDragGestures(
                            onDragEnd = { remainder = 0f },
                            onDragCancel = { remainder = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                remainder += dragAmount
                                val row = rowHeightPx.toFloat()
                                    .takeIf { it > 0f } ?: return@detectVerticalDragGestures
                                while (remainder >= row) {
                                    remainder -= row
                                    latestOnMove(1)
                                }
                                while (remainder <= -row) {
                                    remainder += row
                                    latestOnMove(-1)
                                }
                            }
                        )
                    }
            )
        } else {
            Spacer(Modifier.size(40.dp))
        }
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
            checked = shown,
            onCheckedChange = { if (!locked) onToggle() },
            enabled = !locked
        )
    }
}

/** General (spec §2.5). */
@Composable
private fun GeneralCategory(
    historyEnabled: Boolean,
    onHistoryEnabled: (Boolean) -> Unit,
    extras: NotesSettingsExtras
) {
    var confirmingReset by remember { mutableStateOf(false) }
    SettingsSection(
        stringResource(R.string.notes_cat_general),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsLabelledContent(
            title = stringResource(R.string.settings_default_template),
            body = stringResource(R.string.settings_template_note)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PageTemplate.entries.forEach { template ->
                    FilterChip(
                        selected = extras.pageTemplate == template,
                        onClick = { extras.onPageTemplate(template) },
                        label = {
                            Text(
                                stringResource(
                                    when (template) {
                                        PageTemplate.BLANK ->
                                            R.string.settings_template_blank
                                        PageTemplate.RULED ->
                                            R.string.settings_template_ruled
                                        PageTemplate.JOURNAL ->
                                            R.string.settings_template_journal
                                        PageTemplate.CHECKLIST ->
                                            R.string.settings_template_checklist
                                        PageTemplate.MEETING ->
                                            R.string.settings_template_meeting
                                        PageTemplate.CORNELL ->
                                            R.string.settings_template_cornell
                                    }
                                )
                            )
                        }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.settings_confirm_delete),
            body = stringResource(R.string.settings_confirm_delete_body),
            checked = extras.confirmDelete,
            onCheckedChange = extras.onConfirmDelete
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.history_enabled),
            body = stringResource(R.string.history_enabled_sub),
            checked = historyEnabled,
            onCheckedChange = onHistoryEnabled
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_reset_notes),
            destructive = true,
            onClick = { confirmingReset = true }
        )
    }
    if (confirmingReset) {
        AlertDialog(
            onDismissRequest = { confirmingReset = false },
            title = { Text(stringResource(R.string.settings_reset_notes)) },
            text = { Text(stringResource(R.string.settings_reset_notes_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingReset = false
                    extras.onResetNotesSettings()
                }) {
                    Text(
                        stringResource(R.string.settings_reset_notes),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingReset = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * Commands & mentions (Advanced Editor Upgrade Phase 2): the slash menu
 * switch, which commands it shows, the @ switch, and mention preview.
 * Every row writes the section's EditorAssistSettings immediately, like
 * every other setting here; Cancel restores the session snapshot.
 */
@Composable
private fun CommandsCategory(extras: NotesSettingsExtras) {
    val assist = extras.editorAssist
    SettingsSection(
        stringResource(R.string.settings_commands_group),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_commands_enabled),
            body = stringResource(R.string.settings_commands_enabled_body),
            checked = assist.slashEnabled,
            onCheckedChange = {
                extras.onEditorAssist(assist.copy(slashEnabled = it))
            }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_commands_visibility),
            body = stringResource(R.string.settings_commands_visibility_body)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    CommandVisibility.ALL to
                        R.string.settings_commands_visibility_all,
                    CommandVisibility.SELECTED to
                        R.string.settings_commands_visibility_selected,
                    CommandVisibility.HIDDEN to
                        R.string.settings_commands_visibility_hidden
                ).forEach { (mode, labelRes) ->
                    FilterChip(
                        selected = assist.visibility == mode,
                        onClick = {
                            extras.onEditorAssist(assist.copy(visibility = mode))
                        },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }
        }
        if (assist.visibility != CommandVisibility.ALL) {
            SettingsDivider()
            EditorCommands.all.forEachIndexed { index, def ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable {
                            extras.onEditorAssist(assist.toggleCommand(def.id))
                        }
                        .padding(vertical = 2.dp)
                ) {
                    Checkbox(
                        checked = assist.isCommandShown(def.id),
                        onCheckedChange = {
                            extras.onEditorAssist(assist.toggleCommand(def.id))
                        }
                    )
                    Text(
                        text = stringResource(commandNameRes(def.id)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "/" + def.id,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (index < EditorCommands.all.lastIndex) SettingsDivider()
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_commands_restore),
            onClick = { extras.onEditorAssist(assist.restored()) }
        )
    }

    SettingsSection(
        stringResource(R.string.settings_mentions_group),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_mentions_enabled),
            body = stringResource(R.string.settings_mentions_enabled_body),
            checked = assist.mentionsEnabled,
            onCheckedChange = {
                extras.onEditorAssist(assist.copy(mentionsEnabled = it))
            }
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.settings_mentions_preview),
            body = stringResource(R.string.settings_mentions_preview_body),
            checked = assist.mentionPreview,
            onCheckedChange = {
                extras.onEditorAssist(assist.copy(mentionPreview = it))
            }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_mentions_preview_height)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    0.4f to R.string.settings_mentions_preview_small,
                    0.5f to R.string.settings_mentions_preview_half,
                    0.65f to R.string.settings_mentions_preview_large
                ).forEach { (fraction, labelRes) ->
                    FilterChip(
                        selected = assist.mentionPreviewFraction == fraction,
                        onClick = {
                            extras.onEditorAssist(
                                assist.copy(mentionPreviewFraction = fraction)
                            )
                        },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }
        }
    }
}

/**
 * Interactions (Advanced Editor Upgrade Phase 4): contextual editing of
 * tables and images. Long-press selects an object and shows only its
 * toolbar; a normal tap never opens it. Turning long-press off keeps
 * the menu button on each object (and the TalkBack custom action), so
 * editing is never removed. The duration row chooses the hold time:
 * System (the default) follows the device timeout, a custom value is
 * timed by the object detector's own press wait. Every row writes the
 * section's InteractionSettings immediately; Cancel restores the
 * snapshot.
 */
@Composable
private fun InteractionsCategory(extras: NotesSettingsExtras) {
    val interactions = extras.interactions
    SettingsSection(
        stringResource(R.string.settings_interactions_group),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_interactions_long_press),
            body = stringResource(
                R.string.settings_interactions_long_press_body
            ),
            checked = interactions.longPressEnabled,
            onCheckedChange = {
                extras.onInteractions(
                    interactions.copy(longPressEnabled = it)
                )
            }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(
                R.string.settings_interactions_duration
            ),
            body = stringResource(
                R.string.settings_interactions_duration_body
            )
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InteractionSettings.DURATION_CHOICES.forEach { duration ->
                    FilterChip(
                        selected = interactions.longPressDurationMs ==
                            duration,
                        enabled = interactions.longPressEnabled,
                        onClick = {
                            extras.onInteractions(
                                interactions.copy(
                                    longPressDurationMs = duration
                                )
                            )
                        },
                        label = {
                            Text(
                                if (duration ==
                                    InteractionSettings.SYSTEM_DURATION
                                ) {
                                    stringResource(
                                        R.string
                                            .settings_interactions_duration_system
                                    )
                                } else {
                                    stringResource(
                                        R.string
                                            .settings_interactions_duration_ms,
                                        duration
                                    )
                                }
                            )
                        }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(
                R.string.settings_interactions_dismiss_scroll
            ),
            body = stringResource(
                R.string.settings_interactions_dismiss_scroll_body
            ),
            checked = interactions.dismissOnScroll,
            onCheckedChange = {
                extras.onInteractions(
                    interactions.copy(dismissOnScroll = it)
                )
            }
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(
                R.string.settings_interactions_dismiss_edit
            ),
            body = stringResource(
                R.string.settings_interactions_dismiss_edit_body
            ),
            checked = interactions.dismissOnEdit,
            onCheckedChange = {
                extras.onInteractions(
                    interactions.copy(dismissOnEdit = it)
                )
            }
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_interactions_restore),
            onClick = { extras.onInteractions(interactions.restored()) }
        )
    }
}

/**
 * Reading Mood (Advanced Editor Upgrade Phase 5): the read-only mode's
 * own group. The colour row opens the one shared picker, like every
 * other colour in settings. Temporary highlights themselves are never
 * stored — only these three settings persist, per section, and Cancel
 * restores the session snapshot like every other row here.
 */
@Composable
private fun ReadingCategory(extras: NotesSettingsExtras) {
    val reading = extras.readingMood
    SettingsSection(
        stringResource(R.string.settings_reading_group),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_reading_enabled),
            body = stringResource(R.string.settings_reading_enabled_body),
            checked = reading.enabled,
            onCheckedChange = {
                extras.onReadingMood(reading.copy(enabled = it))
            }
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(
                R.string.settings_reading_highlight_enabled
            ),
            body = stringResource(
                R.string.settings_reading_highlight_enabled_body
            ),
            checked = reading.tempHighlightEnabled,
            onCheckedChange = {
                extras.onReadingMood(
                    reading.copy(tempHighlightEnabled = it)
                )
            }
        )
        SettingsDivider()
        SettingsColorRow(
            title = stringResource(
                R.string.settings_reading_highlight_color
            ),
            body = stringResource(
                R.string.settings_reading_highlight_color_body
            ),
            value = reading.defaultHighlightColor,
            valueLabel = reading.defaultHighlightColor,
            onValueChange = { chosen ->
                if (chosen != null) {
                    extras.onReadingMood(
                        reading.copy(defaultHighlightColor = chosen)
                    )
                }
            }
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_reading_restore),
            onClick = { extras.onReadingMood(reading.restored()) }
        )
    }
    SettingsNote(stringResource(R.string.settings_reading_session_note))
}

/** Import / Export (spec §2.6): existing formats only, honest feedback. */
@Composable
private fun ImportExportCategory(
    showMarkdown: Boolean,
    onExportPageMarkdown: () -> Unit,
    onExportPagePdf: () -> Unit,
    onExportDocumentMarkdown: () -> Unit,
    onExportDocumentPdf: () -> Unit,
    onImportMarkdownFile: () -> Unit,
    onImportMarkdownFolder: () -> Unit,
    extras: NotesSettingsExtras
) {
    SettingsSection(
        stringResource(R.string.notes_cat_import_export),
        stringResource(R.string.notes_scope_document)
    ) {
        if (showMarkdown) {
            SettingsActionRow(
                title = stringResource(R.string.notes_export_page_md),
                onClick = onExportPageMarkdown
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.notes_export_doc_md),
                onClick = onExportDocumentMarkdown
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_export_all_notes),
                onClick = extras.onExportAllNotes
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.import_md_file),
                onClick = onImportMarkdownFile
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.import_md_folder),
                onClick = onImportMarkdownFolder
            )
            SettingsDivider()
        }
        SettingsActionRow(
            title = stringResource(R.string.notes_export_page_pdf),
            onClick = onExportPagePdf
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.notes_export_doc_pdf),
            onClick = onExportDocumentPdf
        )
        SettingsNote(stringResource(R.string.notes_import_export_limits))
    }
    SettingsSection(
        stringResource(R.string.settings_settings_backup),
        stringResource(R.string.notes_scope_wide)
    ) {
        SettingsActionRow(
            title = stringResource(R.string.settings_settings_backup),
            onClick = extras.onBackupSettings
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_settings_restore),
            onClick = extras.onRestoreSettings
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_theme_export),
            onClick = extras.onExportThemes
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_theme_import),
            onClick = extras.onImportThemes
        )
    }
}

/** Storage (spec §2.7): real numbers; cleanup is cache-only, confirmed. */
@Composable
private fun StorageCategory(
    documentPageCount: Int,
    documentTextBytes: Long,
    onMessage: (String) -> Unit,
    extras: NotesSettingsExtras
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var media by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var totals by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    var confirmingClear by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(refresh) {
        totals = runCatching { extras.storageCounts() }.getOrNull()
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

    SettingsSection(
        stringResource(R.string.notes_cat_storage),
        stringResource(R.string.notes_scope_wide)
    ) {
        val totalsNow = totals
        if (totalsNow != null) {
            SettingsRow(
                title = stringResource(
                    R.string.settings_storage_pages, totalsNow.first
                ),
                body = NotesSettings.formatBytes(totalsNow.second)
            )
            SettingsDivider()
        }
        SettingsRow(
            title = stringResource(
                R.string.notes_storage_doc,
                documentPageCount,
                NotesSettings.formatBytes(documentTextBytes)
            )
        )
        SettingsDivider()
        SettingsRow(
            title = stringResource(
                R.string.settings_storage_themes, extras.notesThemes.size
            )
        )
        val mediaNow = media
        val cacheNow = cacheBytes
        if (mediaNow == null || cacheNow == null) {
            SettingsDivider()
            SettingsNote(stringResource(R.string.notes_storage_loading))
        } else {
            SettingsDivider()
            SettingsRow(
                title = stringResource(
                    R.string.notes_storage_media,
                    mediaNow.first,
                    NotesSettings.formatBytes(mediaNow.second)
                )
            )
            SettingsDivider()
            SettingsRow(
                title = stringResource(
                    R.string.notes_storage_cache,
                    NotesSettings.formatBytes(cacheNow)
                )
            )
            if (cacheNow > 0L) {
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.notes_clear_cache),
                    onClick = { confirmingClear = true }
                )
            }
        }
        SettingsNote(stringResource(R.string.settings_storage_note))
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
                            // Cache contents only; the cache directory stays.
                            context.cacheDir.listFiles()?.forEach {
                                it.deleteRecursively()
                            }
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
    EditorAction.HIGHLIGHT -> R.string.action_highlight
    EditorAction.BOLD -> R.string.action_bold
    EditorAction.ITALIC -> R.string.action_italic
    EditorAction.UNDERLINE -> R.string.action_underline
    EditorAction.STRIKE -> R.string.action_strike
    EditorAction.LINK -> R.string.action_link
    EditorAction.DIVIDER -> R.string.action_divider
    EditorAction.TABLE -> R.string.action_table
    EditorAction.TOGGLE -> R.string.action_toggle
    EditorAction.INDENT -> R.string.action_indent
    EditorAction.OUTDENT -> R.string.action_outdent
    EditorAction.BLOCK -> R.string.action_block
    EditorAction.IMAGE -> R.string.action_image
    EditorAction.PREV -> R.string.action_prev
    EditorAction.NEXT -> R.string.action_next
    EditorAction.ADD -> R.string.action_add
    EditorAction.UNDO -> R.string.action_undo
    EditorAction.REDO -> R.string.action_redo
    EditorAction.STYLE -> R.string.action_style
}

/** Miniature of the exact bar a toolbar colour setting targets. */
@Composable
private fun ToolbarPreview(top: Boolean, hex: String?) {
    val bar = blifeColorOrNull(hex) ?: MaterialTheme.colorScheme.surface
    val fg = Color(
        com.blife_os.bisto.core.Contrast.readable(
            bar.toArgb().toLong() and 0xFFFFFFFFL
        )
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bar)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (top) "←  Title" else "B  I  U  •  1.",
            color = fg,
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            text = if (top) "3 / 8  ⚙" else "↩  ↪",
            color = fg,
            style = MaterialTheme.typography.labelMedium
        )
    }
    Spacer(Modifier.size(4.dp))
}
