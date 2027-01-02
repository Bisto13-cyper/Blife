package com.blife_os.bisto.ui.notes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlockAlign
import com.blife_os.bisto.core.NotesSettings
import com.blife_os.bisto.core.NotesTheme
import com.blife_os.bisto.core.NotesThemes
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageMovingMode
import com.blife_os.bisto.core.PageNav
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.PageTemplate
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.SettingsFilter
import com.blife_os.bisto.core.SettingsFiltering
import com.blife_os.bisto.core.SettingsRowKind
import com.blife_os.bisto.core.ToolbarIconSize
import com.blife_os.bisto.core.TransitionSpeed
import com.blife_os.bisto.core.TransitionStyle
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsColorRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsRow
import com.blife_os.bisto.ui.components.SettingsSearchFilterBar
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The section-wide values beyond the defaults/colours, grouped so the
 * tab passes one object. Every value is this section's own store —
 * Notes and Ideas never share these.
 */
class SectionSettingsExtras(
    val lineSpacing: Float,
    val onLineSpacing: (Float) -> Unit,
    val pageMarginDp: Int,
    val onPageMarginDp: (Int) -> Unit,
    val pageMovingMode: PageMovingMode,
    val onPageMovingMode: (PageMovingMode) -> Unit,
    val transitionStyle: TransitionStyle,
    val onTransitionStyle: (TransitionStyle) -> Unit,
    val transitionSpeed: TransitionSpeed,
    val onTransitionSpeed: (TransitionSpeed) -> Unit,
    val animationsEnabled: Boolean,
    val onAnimationsEnabled: (Boolean) -> Unit,
    val toolbarCompact: Boolean,
    val onToolbarCompact: (Boolean) -> Unit,
    val toolbarIconSize: ToolbarIconSize,
    val onToolbarIconSize: (ToolbarIconSize) -> Unit,
    val confirmDelete: Boolean,
    val onConfirmDelete: (Boolean) -> Unit,
    val pageTemplate: PageTemplate,
    val onPageTemplate: (PageTemplate) -> Unit,
    /** Icon/cover new documents in this section start with. */
    val defaultIcon: String,
    val onDefaultIcon: (String) -> Unit,
    val defaultCover: String?,
    val onDefaultCover: (String?) -> Unit,
    /** Saved themes are global, shared by both sections. */
    val themes: List<NotesTheme>,
    val themeCategories: List<String>,
    val onThemes: (List<NotesTheme>) -> Unit,
    val onThemeCategories: (List<String>) -> Unit,
    /** Real totals for this section: page count to text bytes. */
    val storageCounts: suspend () -> Pair<Int, Long>
)

/**
 * General section settings: the defaults and shared behaviour for ALL
 * pages in Notes ("Notes settings") or Ideas ("Ideas settings"), opened
 * from the section tab itself — never from inside an individual page.
 * The two sections have separate stores; a page that never overrode a
 * field follows these defaults, and a page's own override is never
 * rewritten when a default changes here.
 *
 * Groups, in order: Appearance (page/background, Margin Colour, Top
 * Toolbar Colour, Bottom Toolbar Colour — each independent), Look,
 * Layout / Interaction, Toolbar, General, Import / Export,
 * Storage / Media. Ideas additionally contains the default To-do
 * settings and Done ([todoContent], [doneContent]); To-do's internal
 * settings stay in the To-do interface, never in page settings.
 *
 * Search matches setting text at this level; Filter narrows by criteria
 * (changed / colours / behaviour). Changes preview live; Done keeps
 * them, Cancel restores the values the dialog opened with. Theme
 * save/rename/delete, imports/exports and To-do/Done actions are their
 * own actions and are not undone by Cancel, as in page settings.
 */
@Composable
fun SectionSettingsDialog(
    title: String,
    scopeLabel: String,
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    topToolbarColor: String?,
    onTopToolbarColor: (String?) -> Unit,
    toolbarColor: String?,
    onToolbarColor: (String?) -> Unit,
    externalColor: String?,
    onExternalColor: (String?) -> Unit,
    extras: SectionSettingsExtras,
    onExportThemes: () -> Unit = {},
    onImportThemes: () -> Unit = {},
    onBackupSettings: () -> Unit = {},
    onRestoreSettings: () -> Unit = {},
    todoContent: (@Composable () -> Unit)? = null,
    doneContent: (@Composable () -> Unit)? = null,
    onClose: () -> Unit
) {
    val look = defaults.look
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SettingsFilter.ALL) }
    // One shape everywhere (round 3): the same title, then the tabs that
    // belong to it, then one organised screen per tab. A search or a
    // filter reaches across every tab, so nothing can hide from it.
    var tab by remember { mutableStateOf(0) }
    var themesOpen by remember { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }
    var storage by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    LaunchedEffect(Unit) {
        storage = runCatching { extras.storageCounts() }.getOrNull()
    }

    // Session snapshot for Cancel, as in page settings.
    val bundle = SectionBundle(
        defaults = defaults,
        topToolbarColor = topToolbarColor,
        toolbarColor = toolbarColor,
        externalColor = externalColor,
        lineSpacing = extras.lineSpacing,
        pageMarginDp = extras.pageMarginDp,
        pageMovingMode = extras.pageMovingMode,
        transitionStyle = extras.transitionStyle,
        transitionSpeed = extras.transitionSpeed,
        animationsEnabled = extras.animationsEnabled,
        toolbarCompact = extras.toolbarCompact,
        toolbarIconSize = extras.toolbarIconSize,
        confirmDelete = extras.confirmDelete,
        pageTemplate = extras.pageTemplate,
        defaultIcon = extras.defaultIcon,
        defaultCover = extras.defaultCover
    )
    val snapshot = remember { bundle }
    val dirty = bundle != snapshot

    fun restoreSnapshot() {
        val s = snapshot
        if (defaults != s.defaults) onDefaults { s.defaults }
        if (topToolbarColor != s.topToolbarColor) {
            onTopToolbarColor(s.topToolbarColor)
        }
        if (toolbarColor != s.toolbarColor) onToolbarColor(s.toolbarColor)
        if (externalColor != s.externalColor) {
            onExternalColor(s.externalColor)
        }
        if (extras.lineSpacing != s.lineSpacing) {
            extras.onLineSpacing(s.lineSpacing)
        }
        if (extras.pageMarginDp != s.pageMarginDp) {
            extras.onPageMarginDp(s.pageMarginDp)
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
        if (extras.animationsEnabled != s.animationsEnabled) {
            extras.onAnimationsEnabled(s.animationsEnabled)
        }
        if (extras.toolbarCompact != s.toolbarCompact) {
            extras.onToolbarCompact(s.toolbarCompact)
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
        if (extras.defaultIcon != s.defaultIcon) {
            extras.onDefaultIcon(s.defaultIcon)
        }
        if (extras.defaultCover != s.defaultCover) {
            extras.onDefaultCover(s.defaultCover)
        }
    }

    fun updateLook(
        block: (com.blife_os.bisto.core.PageLook) ->
        com.blife_os.bisto.core.PageLook
    ) = onDefaults { it.copy(look = block(it.look)) }

    fun visible(
        group: String,
        rowTitle: String,
        kind: SettingsRowKind,
        changed: Boolean
    ): Boolean = SettingsFiltering.matchesSearch(query, rowTitle, group) &&
        SettingsFiltering.matches(filter, kind, changed)

    val groupAppearance = stringResource(R.string.settings_cat_appearance)
    val groupLook = stringResource(R.string.settings_cat_look)
    val groupLayout = stringResource(R.string.notes_cat_layout)
    val groupToolbar = stringResource(R.string.notes_cat_toolbar)
    val groupGeneral = stringResource(R.string.notes_cat_general)
    val groupImportExport = stringResource(R.string.notes_cat_import_export)
    val groupStorage = stringResource(R.string.notes_cat_storage)
    val groupTodo = stringResource(R.string.settings_cat_todo)

    val defaultLook = com.blife_os.bisto.core.PageLook()
    val showPageBg = visible(
        groupAppearance, stringResource(R.string.page_background),
        SettingsRowKind.COLOR, look.background != null
    )
    val showMargin = visible(
        groupAppearance, stringResource(R.string.settings_margin_color),
        SettingsRowKind.COLOR, look.marginColor != null
    )
    val showTopToolbar = visible(
        groupAppearance, stringResource(R.string.settings_top_toolbar_color),
        SettingsRowKind.COLOR, topToolbarColor != null
    )
    val showBottomToolbar = visible(
        groupAppearance,
        stringResource(R.string.settings_bottom_toolbar_color),
        SettingsRowKind.COLOR, toolbarColor != null
    )
    val showTextColor = visible(
        groupAppearance, stringResource(R.string.settings_text_color),
        SettingsRowKind.COLOR, look.ink != "auto"
    )
    val showPaper = visible(
        groupAppearance, stringResource(R.string.settings_paper),
        SettingsRowKind.OTHER, look.paper != defaultLook.paper
    )
    val showAlignment = visible(
        groupAppearance, stringResource(R.string.settings_alignment),
        SettingsRowKind.OTHER, look.alignment != defaultLook.alignment
    )
    val showTextSize = visible(
        groupAppearance,
        stringResource(R.string.settings_text_size_value, look.fontSp.roundToInt()),
        SettingsRowKind.OTHER, look.fontSp != defaultLook.fontSp
    )
    val showLineSpacing = visible(
        groupAppearance, stringResource(R.string.notes_line_spacing),
        SettingsRowKind.OTHER,
        extras.lineSpacing != NotesSettings.DEFAULT_LINE_SPACING
    )
    val showHeadingSize = visible(
        groupAppearance, stringResource(R.string.settings_heading_size),
        SettingsRowKind.OTHER,
        look.headingScale != defaultLook.headingScale
    )
    val showAccent = visible(
        groupAppearance, stringResource(R.string.settings_accent_color),
        SettingsRowKind.COLOR, look.accentColor != null
    )
    val showThemes = visible(
        groupAppearance, stringResource(R.string.settings_themes),
        SettingsRowKind.OTHER, false
    )
    val showDefaultIconCover = visible(
        groupLook, stringResource(R.string.settings_default_icon_cover),
        SettingsRowKind.OTHER,
        extras.defaultIcon.isNotBlank() || extras.defaultCover != null
    )
    val showExternal = visible(
        groupLook, stringResource(R.string.settings_external_color),
        SettingsRowKind.COLOR, externalColor != null
    )
    val showMoving = visible(
        groupLayout, stringResource(R.string.settings_page_moving),
        SettingsRowKind.BEHAVIOUR, extras.pageMovingMode != PageMovingMode.SWIPE
    )
    val showDirection = visible(
        groupLayout, stringResource(R.string.settings_page_direction),
        SettingsRowKind.BEHAVIOUR, defaults.nav != PageNav.HORIZONTAL
    )
    val showMarginDp = visible(
        groupLayout, stringResource(R.string.notes_page_margin),
        SettingsRowKind.BEHAVIOUR,
        extras.pageMarginDp != NotesSettings.DEFAULT_MARGIN_DP
    )
    val showSeparator = visible(
        groupLayout, stringResource(R.string.page_separator),
        SettingsRowKind.BEHAVIOUR, defaults.separator != PageSeparator.VERTICAL
    )
    val showAnimations = visible(
        groupLayout, stringResource(R.string.notes_animations),
        SettingsRowKind.BEHAVIOUR, !extras.animationsEnabled
    )
    val showTransition = visible(
        groupLayout, stringResource(R.string.settings_transition),
        SettingsRowKind.BEHAVIOUR,
        extras.transitionStyle != TransitionStyle.SLIDE
    )
    val showTransitionSpeed = visible(
        groupLayout, stringResource(R.string.settings_transition_speed),
        SettingsRowKind.BEHAVIOUR,
        extras.transitionSpeed != TransitionSpeed.NORMAL
    )
    val showIconSize = visible(
        groupToolbar, stringResource(R.string.settings_toolbar_icon_size),
        SettingsRowKind.BEHAVIOUR,
        extras.toolbarIconSize != ToolbarIconSize.MEDIUM
    )
    val showDensity = visible(
        groupToolbar, stringResource(R.string.notes_toolbar_density),
        SettingsRowKind.BEHAVIOUR, extras.toolbarCompact
    )
    val showTemplate = visible(
        groupGeneral, stringResource(R.string.settings_default_template),
        SettingsRowKind.BEHAVIOUR, extras.pageTemplate != PageTemplate.BLANK
    )
    val showConfirmDelete = visible(
        groupGeneral, stringResource(R.string.settings_confirm_delete),
        SettingsRowKind.BEHAVIOUR, !extras.confirmDelete
    )
    val showBackup = visible(
        groupImportExport, stringResource(R.string.settings_settings_backup),
        SettingsRowKind.OTHER, false
    )
    val showRestore = visible(
        groupImportExport, stringResource(R.string.settings_settings_restore),
        SettingsRowKind.OTHER, false
    )
    val showExportThemes = visible(
        groupImportExport, stringResource(R.string.settings_theme_export),
        SettingsRowKind.OTHER, false
    )
    val showImportThemes = visible(
        groupImportExport, stringResource(R.string.settings_theme_import),
        SettingsRowKind.OTHER, false
    )
    val showStorage = visible(
        groupStorage, groupStorage, SettingsRowKind.OTHER, false
    )
    // To-do/Done content is opaque here: shown when the search names the
    // group (or is blank) and the filter is not narrowing to colours or
    // changed-only, which this level cannot judge for those rows.
    val showTodo = todoContent != null &&
        SettingsFiltering.matchesSearch(query, groupTodo, groupTodo) &&
        filter != SettingsFilter.COLORS && filter != SettingsFilter.CHANGED
    val showDone = doneContent != null &&
        SettingsFiltering.matchesSearch(query, groupTodo, groupTodo) &&
        filter != SettingsFilter.COLORS && filter != SettingsFilter.CHANGED

    val anyVisible = listOf(
        showPageBg, showMargin, showTopToolbar, showBottomToolbar,
        showTextColor, showPaper, showAlignment, showTextSize,
        showLineSpacing, showHeadingSize, showAccent, showThemes,
        showExternal, showDefaultIconCover, showMoving,
        showDirection, showMarginDp, showSeparator, showAnimations,
        showTransition, showTransitionSpeed, showIconSize, showDensity,
        showTemplate, showConfirmDelete, showBackup, showRestore,
        showExportThemes, showImportThemes, showStorage, showTodo, showDone
    ).any { it }

    Dialog(
        onDismissRequest = { if (dirty) confirmingDiscard = true else onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout)
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (dirty) confirmingDiscard = true else onClose()
                    }
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.a11y_close)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = scopeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = {
                    if (dirty) restoreSnapshot()
                    onClose()
                }) { Text(stringResource(R.string.common_cancel)) }
                TextButton(onClick = onClose) {
                    Text(
                        stringResource(R.string.common_done),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            SettingsNote(stringResource(R.string.settings_general_explanation))
            Spacer(Modifier.size(10.dp))
            SettingsSearchFilterBar(
                query = query,
                onQueryChange = { query = it },
                filter = filter,
                onFilterChange = { filter = it }
            )
            val groupTabs = buildList {
                add(groupAppearance)
                add(groupLook)
                add(groupLayout)
                add(groupToolbar)
                add(groupGeneral)
                if (todoContent != null || doneContent != null) add(groupTodo)
                add(groupImportExport)
                add(groupStorage)
            }
            val searching = query.isNotBlank() || filter != SettingsFilter.ALL
            val current = groupTabs.getOrNull(tab.coerceIn(0, groupTabs.size - 1))
            fun inTab(label: String): Boolean = searching || current == label
            ScrollableTabRow(
                selectedTabIndex = tab.coerceIn(0, groupTabs.size - 1),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                groupTabs.forEachIndexed { index, label ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.size(4.dp))
            if (!anyVisible) {
                Spacer(Modifier.size(14.dp))
                SettingsNote(stringResource(R.string.settings_search_no_results))
            }

            if (inTab(groupAppearance) && (showPageBg || showMargin ||
                    showTopToolbar || showBottomToolbar || showTextColor ||
                    showPaper || showAlignment || showTextSize ||
                    showLineSpacing || showHeadingSize || showAccent ||
                    showThemes)
            ) {
                SettingsSection(groupAppearance, scopeLabel) {
                    SettingsNote(
                        stringResource(R.string.settings_section_appearance_note)
                    )
                    Spacer(Modifier.size(6.dp))
                    if (showPageBg) {
                        SettingsColorRow(
                            title = stringResource(R.string.page_background),
                            value = look.background,
                            valueLabel = look.background
                                ?: stringResource(R.string.page_background_none),
                            allowClear = true,
                            clearLabel = stringResource(
                                R.string.page_background_none
                            ),
                            onValueChange = {
                                updateLook { l -> l.copy(background = it) }
                            }
                        )
                    }
                    if (showMargin) {
                        if (showPageBg) SettingsDivider()
                        SettingsColorRow(
                            title = stringResource(R.string.settings_margin_color),
                            value = look.marginColor,
                            valueLabel = look.marginColor
                                ?: stringResource(R.string.page_background_none),
                            allowClear = true,
                            clearLabel = stringResource(
                                R.string.page_background_none
                            ),
                            onValueChange = {
                                updateLook { l -> l.copy(marginColor = it) }
                            }
                        )
                    }
                    // Top Toolbar Colour lives in Appearance, beside Margin
                    // Colour, and colours the actual top bar; the bottom
                    // toolbar colour is its own independent setting.
                    if (showTopToolbar) {
                        SettingsDivider()
                        SettingsColorRow(
                            title = stringResource(
                                R.string.settings_top_toolbar_color
                            ),
                            body = stringResource(
                                R.string.settings_top_toolbar_body
                            ),
                            value = topToolbarColor,
                            valueLabel = topToolbarColor
                                ?: stringResource(R.string.page_background_none),
                            allowClear = true,
                            clearLabel = stringResource(
                                R.string.page_background_none
                            ),
                            onValueChange = onTopToolbarColor
                        )
                    }
                    if (showBottomToolbar) {
                        SettingsDivider()
                        SettingsColorRow(
                            title = stringResource(
                                R.string.settings_bottom_toolbar_color
                            ),
                            body = stringResource(
                                R.string.settings_bottom_toolbar_body
                            ),
                            value = toolbarColor,
                            valueLabel = toolbarColor
                                ?: stringResource(R.string.page_background_none),
                            allowClear = true,
                            clearLabel = stringResource(
                                R.string.page_background_none
                            ),
                            onValueChange = onToolbarColor
                        )
                    }
                    if (showTextColor) {
                        SettingsDivider()
                        SettingsColorRow(
                            title = stringResource(R.string.settings_text_color),
                            value = look.ink.takeIf { it != "auto" },
                            valueLabel = look.ink.takeIf { it != "auto" }
                                ?: stringResource(R.string.settings_value_auto),
                            allowClear = true,
                            clearLabel = stringResource(
                                R.string.settings_value_auto
                            ),
                            onValueChange = {
                                updateLook { l -> l.copy(ink = it ?: "auto") }
                            }
                        )
                    }
                    if (showPaper) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(R.string.settings_paper)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PaperStyle.entries.forEach { paper ->
                                    FilterChip(
                                        selected = look.paper == paper.key,
                                        onClick = {
                                            updateLook { it.copy(paper = paper.key) }
                                        },
                                        label = {
                                            Text(paper.key.replace('_', ' '))
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (showAlignment) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(R.string.settings_alignment)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BlockAlign.entries.forEach { align ->
                                    FilterChip(
                                        selected = look.alignment == align.name,
                                        onClick = {
                                            updateLook {
                                                it.copy(alignment = align.name)
                                            }
                                        },
                                        label = { Text(align.name.lowercase()) }
                                    )
                                }
                            }
                        }
                    }
                    if (showTextSize) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(
                                R.string.settings_text_size_value,
                                look.fontSp.roundToInt()
                            )
                        ) {
                            Slider(
                                value = look.fontSp.coerceIn(12f, 20f),
                                onValueChange = { size ->
                                    updateLook {
                                        it.copy(fontSp = size.roundToInt().toFloat())
                                    }
                                },
                                valueRange = 12f..20f,
                                steps = 7,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (showLineSpacing) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(R.string.notes_line_spacing)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NotesSettings.lineSpacingChoices.forEach { spacing ->
                                    FilterChip(
                                        selected = extras.lineSpacing == spacing,
                                        onClick = { extras.onLineSpacing(spacing) },
                                        label = { Text(spacing.toString()) }
                                    )
                                }
                            }
                        }
                    }
                    if (showHeadingSize) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(
                                R.string.settings_heading_size
                            )
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {
                                NotesSettings.headingScaleChoices
                                    .forEach { scale ->
                                        FilterChip(
                                            selected = look.headingScale == scale,
                                            onClick = {
                                                updateLook {
                                                    it.copy(headingScale = scale)
                                                }
                                            },
                                            label = {
                                                Text(
                                                    stringResource(
                                                        when (scale) {
                                                            0.85f -> R.string
                                                                .settings_heading_compact
                                                            1.15f -> R.string
                                                                .settings_heading_large
                                                            1.3f -> R.string
                                                                .settings_heading_extra
                                                            else -> R.string
                                                                .settings_heading_default
                                                        }
                                                    )
                                                )
                                            }
                                        )
                                    }
                            }
                        }
                    }
                    if (showAccent) {
                        SettingsDivider()
                        SettingsColorRow(
                            title = stringResource(
                                R.string.settings_accent_color
                            ),
                            body = stringResource(
                                R.string.settings_accent_color_body
                            ),
                            value = look.accentColor,
                            valueLabel = look.accentColor
                                ?: stringResource(R.string.settings_value_auto),
                            allowClear = true,
                            clearLabel = stringResource(
                                R.string.settings_value_auto
                            ),
                            sampleColors = listOfNotNull(
                                look.background, look.marginColor,
                                externalColor, toolbarColor, topToolbarColor
                            ),
                            onValueChange = {
                                updateLook { l -> l.copy(accentColor = it) }
                            }
                        )
                    }
                    if (showThemes) {
                        SettingsDivider()
                        SettingsActionRow(
                            title = stringResource(R.string.settings_themes),
                            body = stringResource(
                                R.string.settings_theme_browse_body
                            ),
                            onClick = { themesOpen = true }
                        )
                    }
                }
            }

            if (inTab(groupLook) && showExternal) {
                SettingsSection(groupLook, scopeLabel) {
                    SettingsNote(stringResource(R.string.settings_external_note))
                    SettingsColorRow(
                        title = stringResource(R.string.settings_external_color),
                        value = externalColor,
                        valueLabel = externalColor
                            ?: stringResource(R.string.page_background_none),
                        allowClear = true,
                        clearLabel = stringResource(R.string.page_background_none),
                        onValueChange = onExternalColor
                    )
                }
            }

            if (showDefaultIconCover) {
                val coverContext = LocalContext.current
                val coverScope = rememberCoroutineScope()
                val pickDefaultCover = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        coverScope.launch {
                            val copied = withContext(Dispatchers.IO) {
                                NoteImages.copyInto(coverContext, uri)
                            }
                            if (copied != null) extras.onDefaultCover(copied)
                        }
                    }
                }
                CoverIconContent(
                    coverUri = extras.defaultCover,
                    icon = extras.defaultIcon,
                    onPickCover = { pickDefaultCover.launch(arrayOf("image/*")) },
                    onClearCover = { extras.onDefaultCover(null) },
                    onIconChange = extras.onDefaultIcon,
                    titleRes = R.string.settings_default_icon_cover,
                    noteRes = R.string.settings_default_icon_cover_note
                )
            }

            if (inTab(groupLayout) && (showMoving || showDirection ||
                    showMarginDp || showSeparator || showAnimations ||
                    showTransition || showTransitionSpeed)
            ) {
                SettingsSection(groupLayout, scopeLabel) {
                    if (showMoving) {
                        SettingsLabelledContent(
                            title = stringResource(R.string.settings_page_moving),
                            body = stringResource(R.string.settings_moving_note)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = extras.pageMovingMode ==
                                        PageMovingMode.SWIPE,
                                    onClick = {
                                        extras.onPageMovingMode(PageMovingMode.SWIPE)
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.settings_moving_swipe
                                            )
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = extras.pageMovingMode ==
                                        PageMovingMode.BUTTONS,
                                    onClick = {
                                        extras.onPageMovingMode(
                                            PageMovingMode.BUTTONS
                                        )
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.settings_moving_buttons
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                    if (showDirection) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(
                                R.string.settings_page_direction
                            )
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = defaults.nav == PageNav.HORIZONTAL,
                                    onClick = {
                                        onDefaults { it.copy(nav = PageNav.HORIZONTAL) }
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.settings_direction_rl
                                            )
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = defaults.nav == PageNav.VERTICAL,
                                    onClick = {
                                        onDefaults { it.copy(nav = PageNav.VERTICAL) }
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.settings_direction_ud
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                    if (showMarginDp) {
                        SettingsDivider()
                        var marginDraft by remember(extras.pageMarginDp) {
                            mutableFloatStateOf(extras.pageMarginDp.toFloat())
                        }
                        SettingsLabelledContent(
                            title = stringResource(R.string.notes_page_margin) +
                                " · " + marginDraft.roundToInt()
                        ) {
                            Slider(
                                value = marginDraft,
                                onValueChange = { marginDraft = it },
                                onValueChangeFinished = {
                                    extras.onPageMarginDp(
                                        NotesSettings.clampMarginDp(
                                            marginDraft.roundToInt()
                                        )
                                    )
                                },
                                valueRange = NotesSettings.MIN_MARGIN_DP.toFloat()..
                                    NotesSettings.MAX_MARGIN_DP.toFloat(),
                                steps = NotesSettings.MAX_MARGIN_DP -
                                    NotesSettings.MIN_MARGIN_DP - 1
                            )
                        }
                    }
                    if (showSeparator) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(R.string.page_separator)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    PageSeparator.VERTICAL to
                                        R.string.page_separator_vertical,
                                    PageSeparator.HORIZONTAL to
                                        R.string.page_separator_horizontal,
                                    PageSeparator.NONE to
                                        R.string.page_separator_none
                                ).forEach { (separator, label) ->
                                    FilterChip(
                                        selected = defaults.separator == separator,
                                        onClick = {
                                            onDefaults {
                                                it.copy(separator = separator)
                                            }
                                        },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }
                        }
                    }
                    if (showAnimations) {
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.notes_animations),
                            body = stringResource(R.string.notes_animations_body),
                            checked = extras.animationsEnabled,
                            onCheckedChange = extras.onAnimationsEnabled
                        )
                    }
                    if (showTransition) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(R.string.settings_transition)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    TransitionStyle.SLIDE to
                                        R.string.settings_transition_slide,
                                    TransitionStyle.FADE to
                                        R.string.settings_transition_fade,
                                    TransitionStyle.NONE to
                                        R.string.settings_transition_none
                                ).forEach { (style, label) ->
                                    FilterChip(
                                        selected = extras.transitionStyle == style,
                                        onClick = {
                                            extras.onTransitionStyle(style)
                                        },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }
                        }
                    }
                    if (showTransitionSpeed) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(
                                R.string.settings_transition_speed
                            )
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    TransitionSpeed.SLOW to
                                        R.string.settings_speed_slow,
                                    TransitionSpeed.NORMAL to
                                        R.string.settings_speed_normal,
                                    TransitionSpeed.FAST to
                                        R.string.settings_speed_fast
                                ).forEach { (speed, label) ->
                                    FilterChip(
                                        selected = extras.transitionSpeed == speed,
                                        onClick = {
                                            extras.onTransitionSpeed(speed)
                                        },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (inTab(groupToolbar) && (showIconSize || showDensity)) {
                SettingsSection(groupToolbar, scopeLabel) {
                    if (showIconSize) {
                        SettingsLabelledContent(
                            title = stringResource(
                                R.string.settings_toolbar_icon_size
                            )
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    ToolbarIconSize.SMALL to
                                        R.string.settings_size_small,
                                    ToolbarIconSize.MEDIUM to
                                        R.string.settings_size_medium,
                                    ToolbarIconSize.LARGE to
                                        R.string.settings_size_large
                                ).forEach { (size, label) ->
                                    FilterChip(
                                        selected = extras.toolbarIconSize == size,
                                        onClick = { extras.onToolbarIconSize(size) },
                                        label = { Text(stringResource(label)) }
                                    )
                                }
                            }
                        }
                    }
                    if (showDensity) {
                        SettingsDivider()
                        SettingsLabelledContent(
                            title = stringResource(R.string.notes_toolbar_density)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = extras.toolbarCompact,
                                    onClick = { extras.onToolbarCompact(true) },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.notes_toolbar_compact
                                            )
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = !extras.toolbarCompact,
                                    onClick = { extras.onToolbarCompact(false) },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.notes_toolbar_expanded
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (inTab(groupGeneral) && (showTemplate || showConfirmDelete)) {
                SettingsSection(groupGeneral, scopeLabel) {
                    if (showTemplate) {
                        SettingsLabelledContent(
                            title = stringResource(
                                R.string.settings_default_template
                            ),
                            body = stringResource(R.string.settings_template_note)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(
                                    rememberScrollState()
                                ),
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
                                                            R.string
                                                                .settings_template_blank
                                                        PageTemplate.RULED ->
                                                            R.string
                                                                .settings_template_ruled
                                                        PageTemplate.JOURNAL ->
                                                            R.string
                                                                .settings_template_journal
                                                        PageTemplate.CHECKLIST ->
                                                            R.string
                                                                .settings_template_checklist
                                                        PageTemplate.MEETING ->
                                                            R.string
                                                                .settings_template_meeting
                                                        PageTemplate.CORNELL ->
                                                            R.string
                                                                .settings_template_cornell
                                                    }
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (showConfirmDelete) {
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = stringResource(
                                R.string.settings_confirm_delete
                            ),
                            body = stringResource(
                                R.string.settings_confirm_delete_body
                            ),
                            checked = extras.confirmDelete,
                            onCheckedChange = extras.onConfirmDelete
                        )
                    }
                }
            }

            // Default To-do settings and Done belong to general Ideas
            // settings, not to a page and not to Notes.
            if (inTab(groupTodo) && showTodo) todoContent?.invoke()
            if (inTab(groupTodo) && showDone) doneContent?.invoke()

            if (inTab(groupImportExport) && (showBackup || showRestore ||
                    showExportThemes || showImportThemes)
            ) {
                SettingsSection(groupImportExport, scopeLabel) {
                    if (showBackup) {
                        SettingsActionRow(
                            title = stringResource(
                                R.string.settings_settings_backup
                            ),
                            onClick = onBackupSettings
                        )
                    }
                    if (showRestore) {
                        SettingsDivider()
                        SettingsActionRow(
                            title = stringResource(
                                R.string.settings_settings_restore
                            ),
                            onClick = onRestoreSettings
                        )
                    }
                    if (showExportThemes) {
                        SettingsDivider()
                        SettingsActionRow(
                            title = stringResource(R.string.settings_theme_export),
                            onClick = onExportThemes
                        )
                    }
                    if (showImportThemes) {
                        SettingsDivider()
                        SettingsActionRow(
                            title = stringResource(R.string.settings_theme_import),
                            onClick = onImportThemes
                        )
                    }
                }
            }

            if (inTab(groupStorage) && showStorage) {
                SettingsSection(groupStorage, scopeLabel) {
                    val totals = storage
                    if (totals != null) {
                        SettingsRow(
                            title = stringResource(
                                R.string.settings_storage_pages, totals.first
                            ),
                            body = NotesSettings.formatBytes(totals.second)
                        )
                        SettingsDivider()
                    }
                    SettingsRow(
                        title = stringResource(
                            R.string.settings_storage_themes, extras.themes.size
                        )
                    )
                    SettingsNote(stringResource(R.string.settings_storage_note))
                }
            }
        }
    }

    if (themesOpen) {
        ThemesPopupDialog(
            themes = extras.themes,
            categories = extras.themeCategories,
            onThemes = extras.onThemes,
            onCategories = extras.onThemeCategories,
            currentTheme = { name, category ->
                NotesTheme(
                    name = name,
                    category = category,
                    look = defaults.look,
                    externalColor = externalColor,
                    topToolbarColor = topToolbarColor,
                    toolbarColor = toolbarColor,
                    lineSpacing = extras.lineSpacing
                )
            },
            onApply = { theme ->
                // Section scope: this section's defaults and colours only.
                onDefaults { it.copy(look = theme.look) }
                onExternalColor(theme.externalColor)
                onTopToolbarColor(theme.topToolbarColor)
                onToolbarColor(theme.toolbarColor)
                extras.onLineSpacing(
                    NotesSettings.clampLineSpacing(theme.lineSpacing)
                )
                themesOpen = false
            },
            onExport = onExportThemes,
            onImport = onImportThemes,
            onDismiss = { themesOpen = false }
        )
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

private data class SectionBundle(
    val defaults: PageDefaults.Document,
    val topToolbarColor: String?,
    val toolbarColor: String?,
    val externalColor: String?,
    val lineSpacing: Float,
    val pageMarginDp: Int,
    val pageMovingMode: PageMovingMode,
    val transitionStyle: TransitionStyle,
    val transitionSpeed: TransitionSpeed,
    val animationsEnabled: Boolean,
    val toolbarCompact: Boolean,
    val toolbarIconSize: ToolbarIconSize,
    val confirmDelete: Boolean,
    val pageTemplate: PageTemplate,
    val defaultIcon: String,
    val defaultCover: String?
)

/**
 * [SectionSettingsDialog] with its Import / Export file actions wired:
 * themes export/import (categories included) and settings
 * backup/restore, using the same file formats as page settings.
 */
@Composable
fun SectionSettingsHost(
    title: String,
    scopeLabel: String,
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    topToolbarColor: String?,
    onTopToolbarColor: (String?) -> Unit,
    toolbarColor: String?,
    onToolbarColor: (String?) -> Unit,
    externalColor: String?,
    onExternalColor: (String?) -> Unit,
    extras: SectionSettingsExtras,
    settingsSnapshot: () -> Map<String, Any?>,
    onRestoreSettings: (Map<String, Any?>) -> Unit,
    onMessage: (String) -> Unit,
    todoContent: (@Composable () -> Unit)? = null,
    doneContent: (@Composable () -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportText by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<Map<String, Any?>?>(null) }

    val saver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = exportText
        exportText = null
        if (uri != null && text != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(text.toByteArray())
                }
            }.isSuccess
            onMessage(
                context.getString(
                    if (written) R.string.export_done else R.string.export_failed
                )
            )
        }
    }
    val themesImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    SafTree.readText(context, uri)
                }
                val imported = text?.let { NotesThemes.decodeFile(it) }.orEmpty()
                if (imported.isEmpty()) {
                    onMessage(
                        context.getString(R.string.settings_theme_import_failed)
                    )
                } else {
                    var merged = extras.themes
                    imported.forEach { theme ->
                        val named = if (merged.any {
                                it.name.equals(theme.name, ignoreCase = true)
                            }
                        ) {
                            theme.copy(
                                name = NotesThemes.freeName(theme.name, merged)
                            )
                        } else {
                            theme
                        }
                        merged = NotesThemes.withSaved(merged, named)
                    }
                    extras.onThemes(merged)
                    val importedCategories = text?.let {
                        NotesThemes.decodeCategories(it)
                    }.orEmpty()
                    if (importedCategories.isNotEmpty()) {
                        extras.onThemeCategories(
                            importedCategories.fold(extras.themeCategories) {
                                    acc, name ->
                                NotesThemes.withCategory(acc, name)
                            }
                        )
                    }
                    onMessage(
                        context.getString(R.string.settings_theme_imported)
                    )
                }
            }
        }
    }
    val settingsRestorePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    SafTree.readText(context, uri)
                }
                val values = text?.let { parseNotesSettingsBackup(it) }
                if (values == null) {
                    onMessage(
                        context.getString(
                            R.string.settings_settings_restore_failed
                        )
                    )
                } else {
                    pendingRestore = values
                }
            }
        }
    }

    SectionSettingsDialog(
        title = title,
        scopeLabel = scopeLabel,
        defaults = defaults,
        onDefaults = onDefaults,
        topToolbarColor = topToolbarColor,
        onTopToolbarColor = onTopToolbarColor,
        toolbarColor = toolbarColor,
        onToolbarColor = onToolbarColor,
        externalColor = externalColor,
        onExternalColor = onExternalColor,
        extras = extras,
        onExportThemes = {
            exportText = NotesThemes.encodeSaved(
                extras.themes, extras.themeCategories
            )
            saver.launch("blife-notes-themes.json")
        },
        onImportThemes = {
            themesImportPicker.launch(arrayOf("application/json", "text/*"))
        },
        onBackupSettings = {
            exportText = notesSettingsBackupText(settingsSnapshot())
            saver.launch("blife-notes-settings.json")
        },
        onRestoreSettings = {
            settingsRestorePicker.launch(arrayOf("application/json", "text/*"))
        },
        todoContent = todoContent,
        doneContent = doneContent,
        onClose = onClose
    )

    pendingRestore?.let { values ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = {
                Text(stringResource(R.string.settings_settings_restore))
            },
            text = {
                Text(stringResource(R.string.settings_settings_restore_body))
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    onRestoreSettings(values)
                    onMessage(
                        context.getString(R.string.settings_settings_restored)
                    )
                }) { Text(stringResource(R.string.settings_settings_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
