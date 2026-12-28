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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
import com.blife_os.bisto.core.EditorAction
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
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.PageTemplate
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.core.TodoCompletedStyle
import com.blife_os.bisto.core.TodoDefaults
import com.blife_os.bisto.core.TodoMarker
import com.blife_os.bisto.core.TodoReminderPreset
import com.blife_os.bisto.core.TodoSort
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
    val savedLooks: List<Look>,
    val currentLook: Look,
    val onApplyLookToApp: (Look) -> Unit,
    val todoDefaults: TodoDefaults,
    val onTodoDefaults: (TodoDefaults) -> Unit,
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
    /** Real Notes totals: page count to text bytes. */
    val storageCounts: suspend () -> Pair<Int, Long>,
    /**
     * The Ideas category's content (Done archive entry), provided only in
     * the Ideas context; null hides the category entirely.
     */
    val ideasContent: (@Composable () -> Unit)? = null
)

private enum class SettingsCategory(val titleRes: Int, val bodyRes: Int) {
    APPEARANCE(R.string.settings_cat_appearance, R.string.notes_scope_page),
    LOOK(R.string.settings_cat_look, R.string.notes_scope_document),
    LAYOUT(R.string.notes_cat_layout, R.string.notes_scope_wide),
    TOOLBAR(R.string.notes_cat_toolbar, R.string.notes_scope_wide),
    GENERAL(R.string.notes_cat_general, R.string.notes_scope_wide),
    TODO(R.string.settings_cat_todo, R.string.settings_todo_defaults_note),
    IDEAS(R.string.settings_cat_ideas, R.string.settings_ideas_done_body),
    IMPORT_EXPORT(R.string.notes_cat_import_export, R.string.notes_scope_document),
    STORAGE(R.string.notes_cat_storage, R.string.notes_scope_wide)
}

/** Which layer an Appearance edit writes to. The three never mix. */
private enum class AppearanceScope { PAGE, NEW_PAGES, DOCUMENT }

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
 * confirming, restores the exact values the session opened with. Theme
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
        toolbarColor = extras.toolbarColor,
        toolbarIconSize = extras.toolbarIconSize,
        confirmDelete = extras.confirmDelete,
        pageTemplate = extras.pageTemplate,
        todoDefaults = extras.todoDefaults
    )
    val snapshot = remember { bundle }
    val dirty = bundle != snapshot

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
        if (extras.todoDefaults != s.todoDefaults) {
            extras.onTodoDefaults(s.todoDefaults)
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
                    ?: stringResource(R.string.notes_settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                if (dirty) {
                    restoreSnapshot()
                }
                onClose()
            }) { Text(stringResource(R.string.common_cancel)) }
            TextButton(onClick = onClose) {
                Text(
                    stringResource(R.string.common_done),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        val open = category
        if (open == null) {
            SettingsOverview(
                query = query,
                onQueryChange = { query = it },
                showIdeas = extras.ideasContent != null,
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
                    SettingsCategory.TODO -> TodoCategory(extras = extras)
                    SettingsCategory.IDEAS -> extras.ideasContent?.invoke()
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
    val toolbarColor: String?,
    val toolbarIconSize: ToolbarIconSize,
    val confirmDelete: Boolean,
    val pageTemplate: PageTemplate,
    val todoDefaults: TodoDefaults
)

/** Overview: categories only, with search filtering the category list. */
@Composable
private fun SettingsOverview(
    query: String,
    onQueryChange: (String) -> Unit,
    showIdeas: Boolean,
    onOpen: (SettingsCategory) -> Unit
) {
    val categories = SettingsCategory.entries.filter {
        it != SettingsCategory.IDEAS || showIdeas
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 32.dp)
    ) {
        SettingsNote(stringResource(R.string.notes_settings_shared_note))
        Spacer(Modifier.size(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(stringResource(R.string.settings_search_hint)) },
            leadingIcon = {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = stringResource(R.string.settings_search_hint)
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.a11y_close)
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.size(14.dp))
        val shown = categories.filter { entry ->
            query.isBlank() ||
                stringResource(entry.titleRes).contains(query, ignoreCase = true) ||
                stringResource(entry.bodyRes).contains(query, ignoreCase = true)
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
 * Appearance (spec §2.1): one set of rows, three labelled scopes. The
 * segmented control chooses which layer the rows write to — this page's
 * overrides, the new-page defaults, or the document's ink/size — and the
 * layers are never silently merged. Live preview card on top.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    var scope by remember { mutableStateOf(AppearanceScope.PAGE) }
    val resolved = PageDefaults.resolvePageLook(
        defaults.look,
        PageOverrides.fromDocument(documentInk, documentFontSp),
        overrides
    )
    val overridden = PageDefaults.overridden(overrides)

    fun updateDefault(block: (PageLook) -> PageLook) =
        onDefaults { it.copy(look = block(it.look)) }

    // The value each row shows, per scope: page override (or inherited
    // resolved value, labelled), the default itself, or the document layer.
    val inkValue: String? = when (scope) {
        AppearanceScope.PAGE -> overrides.ink ?: resolved.ink
        AppearanceScope.NEW_PAGES -> defaults.look.ink
        AppearanceScope.DOCUMENT -> documentInk.ifBlank { null }
    }
    val pageColorValue: String? = when (scope) {
        AppearanceScope.PAGE -> overrides.background ?: resolved.background
        AppearanceScope.NEW_PAGES -> defaults.look.background
        AppearanceScope.DOCUMENT -> null
    }
    val marginColorValue: String? = when (scope) {
        AppearanceScope.PAGE -> overrides.marginColor ?: resolved.marginColor
        AppearanceScope.NEW_PAGES -> defaults.look.marginColor
        AppearanceScope.DOCUMENT -> null
    }
    val bgImageValue: String? = when (scope) {
        AppearanceScope.PAGE -> overrides.backgroundImage ?: resolved.backgroundImage
        AppearanceScope.NEW_PAGES -> defaults.look.backgroundImage
        AppearanceScope.DOCUMENT -> null
    }
    val paperValue: String = when (scope) {
        AppearanceScope.PAGE -> overrides.paper ?: resolved.paper
        AppearanceScope.NEW_PAGES -> defaults.look.paper
        AppearanceScope.DOCUMENT -> resolved.paper
    }
    val fontValue: String = when (scope) {
        AppearanceScope.PAGE -> overrides.font ?: resolved.font
        AppearanceScope.NEW_PAGES -> defaults.look.font
        AppearanceScope.DOCUMENT -> resolved.font
    }
    val sizeValue: Float = when (scope) {
        AppearanceScope.PAGE -> overrides.fontSp ?: resolved.fontSp
        AppearanceScope.NEW_PAGES -> defaults.look.fontSp
        AppearanceScope.DOCUMENT ->
            documentFontSp.takeIf { it > 0f } ?: resolved.fontSp
    }
    val alignmentValue: String = when (scope) {
        AppearanceScope.PAGE -> overrides.alignment ?: resolved.alignment
        AppearanceScope.NEW_PAGES -> defaults.look.alignment
        AppearanceScope.DOCUMENT -> resolved.alignment
    }

    SettingsSection(
        stringResource(R.string.settings_preview),
        stringResource(
            when (scope) {
                AppearanceScope.PAGE -> R.string.notes_scope_page
                AppearanceScope.NEW_PAGES -> R.string.notes_scope_default
                AppearanceScope.DOCUMENT -> R.string.notes_scope_document
            }
        )
    ) {
        AppearancePreview(
            look = resolved,
            lineSpacing = lineSpacing,
            ground = ground,
            externalColor = extras.externalColor,
            externalImage = extras.externalImage
        )
        Spacer(Modifier.size(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf(
                AppearanceScope.PAGE to R.string.settings_scope_this_page,
                AppearanceScope.NEW_PAGES to R.string.settings_scope_new_pages,
                AppearanceScope.DOCUMENT to R.string.settings_scope_document
            ).forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = scope == value,
                    onClick = { scope = value },
                    shape = SegmentedButtonDefaults.itemShape(index, 3)
                ) { Text(stringResource(label)) }
            }
        }
        SettingsNote(stringResource(R.string.settings_scope_appearance_note))
    }

    SettingsSection(
        stringResource(R.string.settings_cat_appearance),
        stringResource(
            when (scope) {
                AppearanceScope.PAGE -> R.string.notes_scope_page
                AppearanceScope.NEW_PAGES -> R.string.notes_scope_default
                AppearanceScope.DOCUMENT -> R.string.notes_scope_document
            }
        )
    ) {
        // Text colour: picker with Automatic as the clear choice.
        ScopeRow(
            title = stringResource(R.string.settings_text_color),
            scope = scope,
            inherited = PageField.INK !in overridden,
            onReset = { onOverride(PageField.INK, null) }
        ) {
            SettingsColorRow(
                title = stringResource(R.string.settings_text_color),
                value = inkPickerHex(inkValue, ground),
                valueLabel = inkValueLabel(inkValue),
                allowClear = true,
                clearLabel = stringResource(R.string.settings_value_auto),
                contrastGround = BlifeColor.hex(
                    blifeColorOrNull(resolved.background)?.let {
                        (it.value shr 32).toLong()
                    } ?: ground
                ),
                sampleColors = listOfNotNull(
                    BlifeColor.normalize(resolved.background),
                    resolved.marginColor,
                    extras.externalColor,
                    extras.toolbarColor
                ),
                onValueChange = { chosen ->
                    val value = chosen ?: "auto"
                    when (scope) {
                        AppearanceScope.PAGE -> onOverride(PageField.INK, value)
                        AppearanceScope.NEW_PAGES ->
                            updateDefault { it.copy(ink = value) }
                        AppearanceScope.DOCUMENT ->
                            onDocumentInkFont(chosen.orEmpty(), documentFontSp)
                    }
                }
            )
        }
        if (scope != AppearanceScope.DOCUMENT) {
            SettingsDivider()
            ScopeRow(
                title = stringResource(R.string.settings_page_color),
                scope = scope,
                inherited = PageField.BACKGROUND !in overridden,
                onReset = { onOverride(PageField.BACKGROUND, null) }
            ) {
                SettingsColorRow(
                    title = stringResource(R.string.settings_page_color),
                    value = pageColorValue,
                    valueLabel = pageColorValue
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    sampleColors = listOfNotNull(
                        inkPickerHex(resolved.ink, ground),
                        resolved.marginColor,
                        extras.externalColor
                    ),
                    onValueChange = { chosen ->
                        when (scope) {
                            AppearanceScope.PAGE ->
                                onOverride(PageField.BACKGROUND, chosen)
                            AppearanceScope.NEW_PAGES ->
                                updateDefault { it.copy(background = chosen) }
                            AppearanceScope.DOCUMENT -> Unit
                        }
                    }
                )
            }
            SettingsDivider()
            // Page background image: select / change / remove, colour kept.
            ScopeRow(
                title = stringResource(R.string.settings_page_bg_image),
                scope = scope,
                inherited = PageField.BACKGROUND_IMAGE !in overridden,
                onReset = { onOverride(PageField.BACKGROUND_IMAGE, null) }
            ) {
                ImageSettingRow(
                    title = stringResource(R.string.settings_page_bg_image),
                    imagePath = bgImageValue,
                    onPick = {
                        if (scope == AppearanceScope.PAGE) {
                            extras.onPickPageImage()
                        } else {
                            extras.onPickDefaultImage()
                        }
                    },
                    onRemove = {
                        when (scope) {
                            AppearanceScope.PAGE ->
                                onOverride(PageField.BACKGROUND_IMAGE, null)
                            AppearanceScope.NEW_PAGES ->
                                updateDefault { it.copy(backgroundImage = null) }
                            AppearanceScope.DOCUMENT -> Unit
                        }
                    }
                )
            }
            SettingsNote(stringResource(R.string.settings_image_note))
            SettingsDivider()
            ScopeRow(
                title = stringResource(R.string.settings_margin_color),
                scope = scope,
                inherited = PageField.MARGIN_COLOR !in overridden,
                onReset = { onOverride(PageField.MARGIN_COLOR, null) }
            ) {
                SettingsColorRow(
                    title = stringResource(R.string.settings_margin_color),
                    value = marginColorValue,
                    valueLabel = marginColorValue
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    sampleColors = listOfNotNull(
                        BlifeColor.normalize(resolved.background),
                        extras.externalColor
                    ),
                    onValueChange = { chosen ->
                        when (scope) {
                            AppearanceScope.PAGE ->
                                onOverride(PageField.MARGIN_COLOR, chosen)
                            AppearanceScope.NEW_PAGES ->
                                updateDefault { it.copy(marginColor = chosen) }
                            AppearanceScope.DOCUMENT -> Unit
                        }
                    }
                )
            }
            SettingsDivider()
            // Font Style: Floating Menu (anchored overlay, no layout push).
            ScopeRow(
                title = stringResource(R.string.settings_font_style),
                scope = scope,
                inherited = PageField.FONT !in overridden,
                onReset = { onOverride(PageField.FONT, null) }
            ) {
                FloatingMenuRow(
                    title = stringResource(R.string.settings_font_style),
                    valueLabel = stringResource(
                        when (fontValue) {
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
                    selectedKey = fontValue,
                    onPick = { key ->
                        when (scope) {
                            AppearanceScope.PAGE -> onOverride(PageField.FONT, key)
                            AppearanceScope.NEW_PAGES ->
                                updateDefault { it.copy(font = key) }
                            AppearanceScope.DOCUMENT -> Unit
                        }
                    }
                )
            }
            SettingsDivider()
            // Paper: Floating Menu over the content, never pushing it down.
            ScopeRow(
                title = stringResource(R.string.page_paper),
                scope = scope,
                inherited = PageField.PAPER !in overridden,
                onReset = { onOverride(PageField.PAPER, null) }
            ) {
                FloatingMenuRow(
                    title = stringResource(R.string.page_paper),
                    valueLabel = stringResource(
                        paperLabel(PaperStyle.fromKey(paperValue))
                    ),
                    options = PaperStyle.entries.map { it.key to paperLabel(it) },
                    selectedKey = paperValue,
                    onPick = { key ->
                        when (scope) {
                            AppearanceScope.PAGE -> onOverride(PageField.PAPER, key)
                            AppearanceScope.NEW_PAGES ->
                                updateDefault { it.copy(paper = key) }
                            AppearanceScope.DOCUMENT -> Unit
                        }
                    }
                )
            }
        }
        SettingsDivider()
        // Text Size: compact selectable block, 12–20.
        ScopeRow(
            title = stringResource(R.string.settings_text_size),
            scope = scope,
            inherited = PageField.SIZE !in overridden,
            onReset = { onOverride(PageField.SIZE, null) }
        ) {
            SettingsLabelledContent(title = stringResource(R.string.settings_text_size)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotesSettings.textSizeChoices.forEach { size ->
                        FilterChip(
                            selected = sizeValue == size.toFloat(),
                            onClick = {
                                when (scope) {
                                    AppearanceScope.PAGE -> onOverride(
                                        PageField.SIZE, size.toFloat().toString()
                                    )
                                    AppearanceScope.NEW_PAGES -> updateDefault {
                                        it.copy(fontSp = size.toFloat())
                                    }
                                    AppearanceScope.DOCUMENT -> onDocumentInkFont(
                                        documentInk, size.toFloat()
                                    )
                                }
                            },
                            label = { Text(size.toString()) }
                        )
                    }
                }
            }
        }
        if (scope != AppearanceScope.DOCUMENT) {
            SettingsDivider()
            ScopeRow(
                title = stringResource(R.string.settings_text_alignment),
                scope = scope,
                inherited = PageField.ALIGNMENT !in overridden,
                onReset = { onOverride(PageField.ALIGNMENT, null) }
            ) {
                SettingsLabelledContent(
                    title = stringResource(R.string.settings_text_alignment)
                ) {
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
                                selected = alignmentValue == align.name,
                                onClick = {
                                    when (scope) {
                                        AppearanceScope.PAGE -> onOverride(
                                            PageField.ALIGNMENT, align.name
                                        )
                                        AppearanceScope.NEW_PAGES -> updateDefault {
                                            it.copy(alignment = align.name)
                                        }
                                        AppearanceScope.DOCUMENT -> Unit
                                    }
                                },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
            }
        }
        SettingsDivider()
        // Line Spacing: Notes-wide, exactly the five spec values.
        SettingsLabelledContent(
            title = stringResource(R.string.notes_line_spacing),
            body = stringResource(R.string.notes_scope_wide)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NotesSettings.lineSpacingChoices.forEach { spacing ->
                    FilterChip(
                        selected = lineSpacing == spacing,
                        onClick = { onLineSpacing(spacing) },
                        label = { Text(spacing.toString()) }
                    )
                }
            }
        }
        SettingsDivider()
        // Resets: one scope at a time, category reset confirmed.
        when (scope) {
            AppearanceScope.PAGE -> {
                if (overrides.any) {
                    SettingsActionRow(
                        title = stringResource(R.string.notes_reset_page),
                        body = stringResource(R.string.notes_reset_page_body),
                        onClick = onResetPage
                    )
                }
            }
            AppearanceScope.NEW_PAGES -> {
                if (defaults.look != PageLook()) {
                    SettingsActionRow(
                        title = stringResource(R.string.notes_reset_defaults),
                        onClick = onResetDefaults
                    )
                }
            }
            AppearanceScope.DOCUMENT -> {
                if (documentInk.isNotBlank() || documentFontSp > 0f) {
                    SettingsActionRow(
                        title = stringResource(R.string.notes_doc_style_clear),
                        onClick = { onDocumentInkFont("", 0f) }
                    )
                }
            }
        }
    }

    ThemesSection(
        defaults = defaults,
        onDefaults = onDefaults,
        lineSpacing = lineSpacing,
        onLineSpacing = onLineSpacing,
        ground = ground,
        extras = extras,
        onMessage = onMessage
    )
}

/**
 * One Appearance row with its scope state: in page scope, whether the
 * page chose this itself or inherits it, with a per-setting reset.
 */
@Composable
private fun ScopeRow(
    title: String,
    scope: AppearanceScope,
    inherited: Boolean,
    onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (scope == AppearanceScope.PAGE) {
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
 * Themes (spec §2.1J, §7): Notes section themes and global Looks, kept
 * apart. A section theme applies to Notes defaults/external/toolbar only;
 * a global theme applied to Notes maps its colours into Notes values, and
 * applying it to the whole app is its own explicit action. Preview shows
 * the theme on a sample page before anything is applied.
 */
@Composable
private fun ThemesSection(
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    lineSpacing: Float,
    onLineSpacing: (Float) -> Unit,
    ground: Long,
    extras: NotesSettingsExtras,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var saving by remember { mutableStateOf(false) }
    var previewing by remember { mutableStateOf<NotesTheme?>(null) }
    var renaming by remember { mutableStateOf<NotesTheme?>(null) }
    var deleting by remember { mutableStateOf<NotesTheme?>(null) }
    val appliedMessage = stringResource(R.string.settings_theme_applied)

    fun currentTheme(name: String): NotesTheme = NotesTheme(
        name = name,
        look = defaults.look,
        externalColor = extras.externalColor,
        toolbarColor = extras.toolbarColor,
        lineSpacing = lineSpacing
    )

    fun applyTheme(theme: NotesTheme) {
        // Section scope only: new-page defaults + external + toolbar.
        // Page overrides and other sections are never touched.
        onDefaults { it.copy(look = theme.look) }
        extras.onExternalColor(theme.externalColor)
        extras.onToolbarColor(theme.toolbarColor)
        onLineSpacing(NotesSettings.clampLineSpacing(theme.lineSpacing))
        onMessage(appliedMessage)
    }

    SettingsSection(
        stringResource(R.string.settings_theme_section),
        stringResource(R.string.notes_scope_default)
    ) {
        if (extras.notesThemes.isEmpty()) {
            SettingsNote(stringResource(R.string.settings_theme_none))
        }
        extras.notesThemes.forEachIndexed { index, theme ->
            if (index > 0) SettingsDivider()
            ThemeRow(
                name = theme.name,
                swatches = listOfNotNull(
                    theme.externalColor,
                    BlifeColor.normalize(theme.look.background),
                    theme.look.marginColor,
                    inkPickerHex(theme.look.ink, ground),
                    theme.toolbarColor
                ),
                onPreview = { previewing = theme },
                onApply = { applyTheme(theme) },
                onRename = { renaming = theme },
                onDuplicate = {
                    extras.onNotesThemes(
                        NotesThemes.duplicated(extras.notesThemes, theme.name)
                    )
                },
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
            onClick = extras.onExportThemes
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.settings_theme_import),
            onClick = extras.onImportThemes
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
                TextButton(onClick = { previewing = NotesThemes.fromLook(look) }) {
                    Text(stringResource(R.string.settings_theme_preview))
                }
                TextButton(onClick = {
                    applyTheme(NotesThemes.fromLook(look))
                }) {
                    Text(stringResource(R.string.settings_theme_apply_notes))
                }
                TextButton(onClick = { extras.onApplyLookToApp(look) }) {
                    Text(stringResource(R.string.settings_theme_apply_app))
                }
            }
        }
    }

    if (saving) {
        var name by remember { mutableStateOf("") }
        val problem = NotesThemes.nameProblem(name, extras.notesThemes)
        AlertDialog(
            onDismissRequest = { saving = false },
            title = { Text(stringResource(R.string.settings_theme_save_current)) },
            text = {
                Column {
                    AppearancePreview(
                        look = defaults.look,
                        lineSpacing = lineSpacing,
                        ground = ground,
                        externalColor = extras.externalColor,
                        externalImage = extras.externalImage
                    )
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.settings_theme_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val theme = currentTheme(
                            if (problem == null) {
                                name.trim()
                            } else {
                                NotesThemes.freeName(name, extras.notesThemes)
                            }
                        )
                        extras.onNotesThemes(
                            NotesThemes.withSaved(extras.notesThemes, theme)
                        )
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

    previewing?.let { theme ->
        AlertDialog(
            onDismissRequest = { previewing = null },
            title = { Text(theme.name) },
            text = {
                AppearancePreview(
                    look = theme.look,
                    lineSpacing = theme.lineSpacing,
                    ground = ground,
                    externalColor = theme.externalColor,
                    externalImage = null
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    previewing = null
                    applyTheme(theme)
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
                        extras.onNotesThemes(
                            NotesThemes.renamed(
                                extras.notesThemes, theme.name, name
                            )
                        )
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

    deleting?.let { theme ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.common_delete)) },
            text = {
                Text(stringResource(R.string.settings_theme_delete_body, theme.name))
            },
            confirmButton = {
                TextButton(onClick = {
                    extras.onNotesThemes(
                        NotesThemes.without(extras.notesThemes, theme.name)
                    )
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
private fun ThemeRow(
    name: String,
    swatches: List<String>,
    onPreview: () -> Unit,
    onApply: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            swatches.take(5).forEach { hex ->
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
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onPreview) {
            Text(stringResource(R.string.settings_theme_preview))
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
                    text = { Text(stringResource(R.string.settings_theme_duplicate)) },
                    onClick = { menu = false; onDuplicate() }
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
 * Toolbar (spec §2.4): Multi-Select List for shown/hidden tools plus a
 * Reorderable List (drag handles) for their order, toolbar colour, icon
 * size, density, and the ink palette. Hidden is never deleted.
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
        SettingsColorRow(
            title = stringResource(R.string.settings_toolbar_color),
            value = extras.toolbarColor,
            valueLabel = extras.toolbarColor
                ?: stringResource(R.string.page_background_none),
            allowClear = true,
            clearLabel = stringResource(R.string.page_background_none),
            onValueChange = extras.onToolbarColor
        )
        SettingsDivider()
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
 * Todo Settings (spec §3): Todo's own defaults, independent of page
 * defaults. New lists snapshot these; existing lists are never rewritten.
 */
@Composable
private fun TodoCategory(extras: NotesSettingsExtras) {
    val defaults = extras.todoDefaults
    fun update(block: (TodoDefaults) -> TodoDefaults) =
        extras.onTodoDefaults(block(defaults))

    SettingsSection(
        stringResource(R.string.settings_cat_todo),
        stringResource(R.string.settings_todo_defaults_note)
    ) {
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_marker)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoMarker.CHECKBOX to R.string.settings_marker_checkbox,
                    TodoMarker.SQUARE to R.string.settings_marker_square,
                    TodoMarker.CIRCLE to R.string.settings_marker_circle,
                    TodoMarker.DIAMOND to R.string.settings_marker_diamond
                ).forEach { (marker, label) ->
                    FilterChip(
                        selected = defaults.marker == marker,
                        onClick = { update { it.copy(marker = marker) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsColorRow(
            title = stringResource(R.string.settings_todo_text_color),
            value = defaults.textColor,
            valueLabel = defaults.textColor
                ?: stringResource(R.string.settings_value_auto),
            allowClear = true,
            clearLabel = stringResource(R.string.settings_value_auto),
            onValueChange = { chosen -> update { it.copy(textColor = chosen) } }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_completed)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoCompletedStyle.STRIKETHROUGH_DIM to
                        R.string.settings_completed_strike_dim,
                    TodoCompletedStyle.STRIKETHROUGH to
                        R.string.settings_completed_strike,
                    TodoCompletedStyle.DIM to R.string.settings_completed_dim,
                    TodoCompletedStyle.PLAIN to R.string.settings_completed_plain
                ).forEach { (style, label) ->
                    FilterChip(
                        selected = defaults.completedStyle == style,
                        onClick = { update { it.copy(completedStyle = style) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        var spacingDraft by remember(defaults.taskSpacingDp) {
            mutableFloatStateOf(defaults.taskSpacingDp.toFloat())
        }
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_spacing) +
                " · " + spacingDraft.roundToInt()
        ) {
            Slider(
                value = spacingDraft,
                onValueChange = { spacingDraft = it },
                onValueChangeFinished = {
                    update { it.copy(taskSpacingDp = spacingDraft.roundToInt()) }
                },
                valueRange = TodoDefaults.MIN_SPACING_DP.toFloat()..
                    TodoDefaults.MAX_SPACING_DP.toFloat(),
                steps = TodoDefaults.MAX_SPACING_DP -
                    TodoDefaults.MIN_SPACING_DP - 1
            )
        }
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_sort)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoSort.MANUAL to R.string.settings_sort_manual,
                    TodoSort.COMPLETED_LAST to R.string.settings_sort_completed_last,
                    TodoSort.COMPLETED_FIRST to
                        R.string.settings_sort_completed_first
                ).forEach { (sort, label) ->
                    FilterChip(
                        selected = defaults.sort == sort,
                        onClick = { update { it.copy(sort = sort) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    }

    SettingsSection(
        stringResource(R.string.settings_todo_reminders),
        stringResource(R.string.settings_todo_defaults_note)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_todo_reminders),
            checked = defaults.remindersEnabled,
            onCheckedChange = { on -> update { it.copy(remindersEnabled = on) } }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.settings_todo_reminder_preset)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TodoReminderPreset.NONE to R.string.settings_preset_none,
                    TodoReminderPreset.TODAY_EVENING to
                        R.string.settings_preset_evening,
                    TodoReminderPreset.TOMORROW_MORNING to
                        R.string.settings_preset_tomorrow,
                    TodoReminderPreset.NEXT_WEEK to R.string.settings_preset_week
                ).forEach { (preset, label) ->
                    FilterChip(
                        selected = defaults.reminderPreset == preset,
                        onClick = { update { it.copy(reminderPreset = preset) } },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsNote(stringResource(R.string.settings_todo_notification_note))
    }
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
