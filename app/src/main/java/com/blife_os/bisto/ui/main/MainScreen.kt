package com.blife_os.bisto.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.StableIds
import com.blife_os.bisto.core.engines.main.BadgeRule
import com.blife_os.bisto.core.engines.main.BadgeState
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainLayoutCodec
import com.blife_os.bisto.core.engines.main.MainLayoutMode
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainPresets
import com.blife_os.bisto.core.engines.main.MainRules
import com.blife_os.bisto.core.engines.main.MainSettings
import com.blife_os.bisto.core.engines.main.MainShape
import com.blife_os.bisto.core.engines.main.MainShapes
import com.blife_os.bisto.core.engines.main.SlotKind
import com.blife_os.bisto.core.engines.main.SlotSize
import com.blife_os.bisto.core.engines.room.FurnitureCatalog
import com.blife_os.bisto.core.engines.room.RoomMaterial
import com.blife_os.bisto.core.engines.sections.SectionCapability
import com.blife_os.bisto.data.repository.MainPickerItem
import com.blife_os.bisto.ui.shell.BlifeSectionRegistry
import com.blife_os.bisto.ui.shell.sectionIcon
import com.blife_os.bisto.ui.shell.sectionLabelRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How Main asks the shell to open things; Main never navigates itself. */
data class MainCallbacks(
    val onOpenSectionRoute: (String) -> Unit,
    val onOpenItem: (kind: String, id: Long) -> Unit,
    val onQuickAction: (actionId: String) -> Unit
)

/**
 * Edit-session actions the shell's one top bar shows while
 * Customize is active (Done/Cancel/Add live in the top bar, not
 * in a second bar over the content — phone-feedback item 8).
 */
data class MainEditActions(
    val onDone: () -> Unit,
    val onCancel: () -> Unit,
    val onAddSlot: () -> Unit
)

/**
 * Main, shared layer (G6 + phone-feedback round): named pages in
 * 30 shapes (Room/Orbit/Dashboard ×10, same placements in every
 * shape), Work/Customize with a Done/Cancel edit session,
 * long-press slot tools, live badges, per-type/page/slot
 * settings, first-run builder, open-in-place preview,
 * accessibility list twin and return state.
 *
 * The screen itself is full content: page chips, Work/Customize
 * bar, hints and toolbars are gone. Everything they held lives
 * in Main settings (gear in the shell top bar) or, while
 * editing, in that same top bar. Vault content never appears.
 */
@Composable
fun MainScreen(
    callbacks: MainCallbacks,
    settingsOpen: Boolean = false,
    onSettingsOpenChange: (Boolean) -> Unit = {},
    onEditingActions: (MainEditActions?) -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as BlifeApplication
    val repo = app.mainRepository
    val preferences = app.preferences
    val scope = rememberCoroutineScope()

    val workspaces by repo.observeWorkspaces()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val counts by repo.observeSectionCounts()
        .collectAsStateWithLifecycle(initialValue = emptyMap())
    val mainState by preferences.mainState.collectAsStateWithLifecycle()
    val petChoice by preferences.pet.collectAsStateWithLifecycle()

    val defaultName = stringResource(R.string.main_default_page)
    val studyName = stringResource(R.string.main_preset_study)
    val focusName = stringResource(R.string.main_preset_focus)
    LaunchedEffect(Unit) { repo.seedIfEmpty(defaultName, studyName, focusName) }

    val now = remember { LocalDateTime.now() }
    val selected = workspaces.firstOrNull { it.id == mainState.workspaceId }
        ?: MainRules.pageForTime(
            workspaces, now.dayOfWeek.value, now.hour * 60 + now.minute
        )
        ?: workspaces.firstOrNull()

    if (selected == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.main_empty_slot))
        }
        return
    }

    val placements by remember(selected.id) { repo.observePlacements(selected.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val groups by remember(selected.id) { repo.observeGroups(selected.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val history by remember(selected.id) { repo.observeHistory(selected.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var editing by remember(selected.id) { mutableStateOf(false) }
    var draft by remember(selected.id) { mutableStateOf<MainLayout?>(null) }
    val layout = if (editing && draft != null) draft!!
    else MainLayout(selected, groups, placements)

    var pickerFor by remember { mutableStateOf<String?>(null) } // placement id or "new"
    var toolsFor by remember { mutableStateOf<String?>(null) }
    var previewFor by remember { mutableStateOf<String?>(null) }
    var showPageSettings by remember { mutableStateOf(false) }
    var roomSearchRequest by remember { mutableStateOf(0) }
    var roomFocusRequest by remember { mutableStateOf(0) }
    var roomTopDownRequest by remember { mutableStateOf(0) }
    var showHistory by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var showBuilder by remember { mutableStateOf(false) }
    var confirmDeletePage by remember { mutableStateOf(false) }
    var quickActionsOpen by remember { mutableStateOf(false) }
    var refreshedCounts by remember { mutableStateOf<Map<String, Int>?>(null) }
    val liveCounts = refreshedCounts ?: counts

    fun selectPage(id: String) {
        preferences.setMainState(
            mainState.copy(workspaceId = id, scrollIndex = 0, scrollOffset = 0)
        )
    }

    fun startEditing() {
        draft = MainLayout(selected, groups, placements)
        editing = true
    }

    fun finishEditing(save: Boolean) {
        val current = draft
        editing = false
        draft = null
        if (save && current != null) {
            scope.launch { repo.saveLayout(current, "customize") }
        }
    }

    fun mutate(transform: (MainLayout) -> MainLayout) {
        val base = draft ?: MainLayout(selected, groups, placements)
        draft = transform(base)
        editing = true
    }

    val shape = MainShapes.resolve(selected)

    // While Customize is active the shell top bar carries
    // Done/Cancel/Add; otherwise it carries search/gear/menu.
    LaunchedEffect(editing) {
        onEditingActions(
            if (editing) {
                MainEditActions(
                    onDone = { finishEditing(save = true) },
                    onCancel = { finishEditing(save = false) },
                    onAddSlot = { pickerFor = "new" }
                )
            } else {
                null
            }
        )
    }

    /** Sections eligible for Main slots, in registry order. */
    fun eligibleSectionIds(): List<String> = BlifeSectionRegistry
        .withCapability(SectionCapability.MAIN_PLACEMENT)
        .filter { !it.isMain && it.id != "vault" }
        .map { it.id }

    /**
     * Fill [base] with every eligible section not placed yet.
     * Snapshot-first via saveLayout, so Undo takes it back.
     */
    fun addMissingSections(base: MainLayout, label: String) {
        val missing = MainShapes.missingSections(base, eligibleSectionIds())
        if (missing.isEmpty()) return
        var pos = (base.placements.maxOfOrNull { it.position } ?: -1) + 1
        val added = missing.map { sectionId ->
            MainPlacement(
                id = StableIds.newId(),
                workspaceId = base.workspace.id,
                kind = SlotKind.SECTION,
                sectionId = sectionId,
                position = pos++,
                size = SlotSize.M
            )
        }
        val filled = base.copy(placements = base.placements + added)
        // While Customize is active the draft is the truth: fill
        // it, or Done would save the stale draft over this write.
        if (editing && draft != null) {
            draft = filled
            return
        }
        scope.launch { repo.saveLayout(filled, label) }
    }

    /**
     * Apply a shape to this page (item 5): mode follows the shape
     * and the shape id persists in page config. A sparse page
     * (clock/quick/empty only — the screenshot Orbit) is filled
     * with all sections so the new renderer opens populated; a
     * page that already holds sections keeps exactly its slots.
     * The list twin steps aside so the shape actually shows.
     */
    fun applyShape(newShape: MainShape) {
        if (mainState.listTwin) {
            preferences.setMainState(mainState.copy(listTwin = false))
        }
        // Audit fix (0.70.1): settings can be reopened over an
        // active Customize draft (builder card). Applying a shape
        // to the stored page while the draft still held the old
        // mode/shape/placements meant Done silently reverted the
        // shape. Save the draft first, in the same coroutine and
        // in order, then apply on top of it.
        val pendingDraft = if (editing) draft else null
        if (pendingDraft != null) {
            editing = false
            draft = null
        }
        scope.launch {
            if (pendingDraft != null) {
                repo.saveLayout(pendingDraft, "customize")
            }
            // Atomic in the repository: DB-read, Undo snapshot,
            // mode+shape, sparse populate — one transaction.
            repo.applyShape(selected.id, newShape, eligibleSectionIds())
        }
    }

    fun openPlacement(p: MainPlacement) {
        when (p.kind) {
            SlotKind.SECTION, SlotKind.SAVED_VIEW -> {
                val def = BlifeSectionRegistry.byId(p.sectionId)
                if (def != null) callbacks.onOpenSectionRoute(def.route)
            }
            SlotKind.ITEM -> callbacks.onOpenItem(p.itemKind, p.itemId)
            SlotKind.ACTION -> {
                val action = p.config["actionId"].orEmpty()
                if (action == "quick_actions") quickActionsOpen = true
                else callbacks.onQuickAction(action)
            }
            SlotKind.GROUP -> {
                val group = layout.groups.firstOrNull {
                    it.id == (p.config["groupId"] ?: p.groupId)
                }
                if (group != null) {
                    scope.launch { repo.setGroupCollapsed(group, !group.collapsed) }
                }
            }
            SlotKind.CLOCK -> callbacks.onOpenSectionRoute("clock")
            SlotKind.EMPTY -> {
                if (!editing) startEditing()
                pickerFor = p.id
            }
        }
    }

    fun onSlotTap(p: MainPlacement) {
        if (editing) {
            toolsFor = p.id
            return
        }
        val settings = resolvedSettings(mainState, layout, p)
        if (settings[MainSettings.PREVIEW_ON_TAP] == "1" &&
            p.kind != SlotKind.EMPTY && p.kind != SlotKind.GROUP &&
            p.kind != SlotKind.ACTION
        ) {
            previewFor = p.id
        } else {
            openPlacement(p)
        }
    }

    // Full content, no chrome: the shell top bar above is the
    // only bar. First run shows one invitation card (content,
    // not a toolbar) into Main settings where the builder lives.
    Box(Modifier.fillMaxSize()) {
            if (mainState.listTwin) {
                MainListTwin(
                    layout = layout, counts = liveCounts, mainState = mainState,
                    editing = editing,
                    onTap = { onSlotTap(it) },
                    onLongPress = { toolsFor = it.id },
                    onToggleGroup = { group ->
                        scope.launch {
                            repo.setGroupCollapsed(group, !group.collapsed)
                        }
                    }
                )
            } else if (selected.mode == MainLayoutMode.ORBIT) {
                OrbitView(
                    layout = layout, counts = liveCounts, mainState = mainState,
                    editing = editing, shape = shape,
                    onTap = { onSlotTap(it) },
                    onLongPress = { toolsFor = it.id },
                    onToggleGroup = { group ->
                        scope.launch {
                            repo.setGroupCollapsed(group, !group.collapsed)
                        }
                    },
                    onPageConfig = { key, value ->
                        scope.launch {
                            repo.updateWorkspace(
                                selected.copy(
                                    config = selected.config + (key to value)
                                )
                            )
                        }
                    }
                )
            } else if (selected.mode == MainLayoutMode.ROOM) {
                RoomView(
                    layout = layout, counts = liveCounts, mainState = mainState,
                    editing = editing, shape = shape,
                    searchRequest = roomSearchRequest,
                    focusRequest = roomFocusRequest,
                    topDownRequest = roomTopDownRequest,
                    onTap = { onSlotTap(it) },
                    onLongPress = { toolsFor = it.id },
                    onToggleGroup = { group ->
                        scope.launch {
                            repo.setGroupCollapsed(group, !group.collapsed)
                        }
                    },
                    onPageConfig = { key, value ->
                        scope.launch {
                            repo.updateWorkspace(
                                selected.copy(
                                    config = selected.config + (key to value)
                                )
                            )
                        }
                    },
                    onMovePlacement = { id, x, z, zone ->
                        mutate { current ->
                            current.copy(
                                placements = current.placements.map { p ->
                                    if (p.id == id) {
                                        p.copy(
                                            config = p.config +
                                                ("roomX" to x.toString()) +
                                                ("roomZ" to z.toString()) +
                                                (zone?.let {
                                                    mapOf("roomZone" to it.name)
                                                } ?: emptyMap())
                                        )
                                    } else p
                                }
                            )
                        }
                    },
                    onPlacementConfig = { placement ->
                        scope.launch { repo.updatePlacement(placement) }
                    },
                    onLayoutPersist = { transform, label ->
                        scope.launch {
                            repo.saveLayout(transform(layout), label)
                        }
                    },
                    petChoice = petChoice
                )
            } else {
                DashboardView(
                    layout = layout, counts = liveCounts, mainState = mainState,
                    editing = editing, shape = shape,
                    onTap = { onSlotTap(it) },
                    onLongPress = { toolsFor = it.id },
                    onToggleGroup = { group ->
                        scope.launch {
                            repo.setGroupCollapsed(group, !group.collapsed)
                        }
                    },
                    onQuickAction = { callbacks.onQuickAction(it) },
                    onRefresh = { refreshedCounts = repo.sectionCountsOnce() },
                    onScrollChanged = { index, offset ->
                        if (mainState.workspaceId == selected.id) {
                            preferences.setMainState(
                                mainState.copy(scrollIndex = index, scrollOffset = offset)
                            )
                        }
                    }
                )
            }
        if (!mainState.builderDone && !settingsOpen) {
            Card(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth().padding(12.dp)
                    .clickable { onSettingsOpenChange(true) },
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.main_settings_builder_invite),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(
                            R.string.main_settings_builder_invite_body
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // ---- Dialogs -------------------------------------------------------

    pickerFor?.let { target ->
        SlotPickerDialog(
            onDismiss = { pickerFor = null },
            onPick = { placement ->
                pickerFor = null
                mutate { current ->
                    if (target == "new") {
                        val pos = (current.placements.maxOfOrNull { it.position } ?: -1) + 1
                        current.copy(
                            placements = current.placements + placement.copy(
                                id = StableIds.newId(),
                                workspaceId = current.workspace.id,
                                position = pos
                            )
                        )
                    } else {
                        current.copy(
                            placements = current.placements.map { existing ->
                                if (existing.id == target) {
                                    placement.copy(
                                        id = existing.id,
                                        workspaceId = existing.workspaceId,
                                        groupId = existing.groupId,
                                        position = existing.position,
                                        size = existing.size
                                    )
                                } else existing
                            }
                        )
                    }
                }
            },
            onPickGroup = { name ->
                pickerFor = null
                mutate { current ->
                    val group = MainGroup(
                        id = StableIds.newId(), workspaceId = current.workspace.id,
                        name = name,
                        position = (current.groups.maxOfOrNull { it.position } ?: -1) + 1
                    )
                    val pos = (current.placements.maxOfOrNull { it.position } ?: -1) + 1
                    current.copy(
                        groups = current.groups + group,
                        placements = current.placements + MainPlacement(
                            id = StableIds.newId(), workspaceId = current.workspace.id,
                            kind = SlotKind.GROUP, position = pos, size = SlotSize.L,
                            config = mapOf("groupId" to group.id)
                        )
                    )
                }
            }
        )
    }

    toolsFor?.let { id ->
        val placement = layout.placements.firstOrNull { it.id == id }
        if (placement == null) {
            toolsFor = null
        } else {
            SlotToolsDialog(
                layout = layout, placement = placement, mainState = mainState,
                onDismiss = { toolsFor = null },
                onOpen = { toolsFor = null; openPlacement(placement) },
                onPreview = { toolsFor = null; previewFor = placement.id },
                onReplace = { toolsFor = null; pickerFor = placement.id },
                onChange = { changed ->
                    mutate { current ->
                        current.copy(
                            placements = current.placements.map {
                                if (it.id == changed.id) changed else it
                            }
                        )
                    }
                },
                onMove = { delta ->
                    mutate { current -> movePlacement(current, placement.id, delta) }
                },
                onRemove = {
                    toolsFor = null
                    mutate { current ->
                        current.copy(
                            placements = current.placements.filter { it.id != placement.id }
                        )
                    }
                }
            )
        }
    }

    previewFor?.let { id ->
        val placement = layout.placements.firstOrNull { it.id == id }
        if (placement == null) {
            previewFor = null
        } else {
            SlotPreviewDialog(
                placement = placement, counts = liveCounts,
                onDismiss = { previewFor = null },
                onOpenOriginal = { previewFor = null; openPlacement(placement) },
                onRemove = {
                    previewFor = null
                    scope.launch { repo.deletePlacement(placement.id, "remove-slot") }
                }
            )
        }
    }

    if (quickActionsOpen) {
        QuickActionsDialog(
            onDismiss = { quickActionsOpen = false },
            onAction = { quickActionsOpen = false; callbacks.onQuickAction(it) }
        )
    }

    if (settingsOpen) {
        MainSettingsScreen(
            state = MainSettingsState(
                workspaces = workspaces,
                selected = selected,
                shape = shape,
                layout = layout,
                editing = editing,
                listTwin = mainState.listTwin,
                appSettings = mainState.appSettings,
                typeSettings = mainState.typeSettings[selected.mode.name]
                    .orEmpty(),
                groupingAvailable =
                    com.blife_os.bisto.core.engines.room.RoomArranging
                        .groupingSuggestion(layout) != null
            ),
            actions = MainSettingsActions(
                onClose = { onSettingsOpenChange(false) },
                onSelectPage = { id ->
                    if (!editing) {
                        selectPage(id)
                        onSettingsOpenChange(false)
                    }
                },
                onNewPage = { showBuilder = true },
                onApplyShape = { newShape -> applyShape(newShape) },
                // Customize lives in settings (item 6), but turning
                // it on must take the user to the slots: settings is
                // a full-size surface over them, so staying open
                // left long-press tools unreachable (0.70.1 audit).
                // Done/Cancel/Add are in the one top bar from here.
                onStartEditing = {
                    startEditing()
                    onSettingsOpenChange(false)
                },
                onFinishEditing = { save ->
                    finishEditing(save)
                    onSettingsOpenChange(false)
                },
                onAddSlot = {
                    if (!editing) startEditing()
                    onSettingsOpenChange(false)
                    pickerFor = "new"
                },
                onToggleListTwin = {
                    preferences.setMainState(
                        mainState.copy(listTwin = !mainState.listTwin)
                    )
                },
                onRefresh = {
                    scope.launch {
                        refreshedCounts = repo.sectionCountsOnce()
                    }
                },
                onBuilder = { showBuilder = true },
                onAddAllSections = {
                    addMissingSections(layout, "add-all-sections")
                },
                onPageSettings = { showPageSettings = true },
                onDuplicatePage = {
                    scope.launch {
                        repo.duplicatePage(selected.id, " copy")
                            ?.let { selectPage(it.id) }
                    }
                },
                onDeletePage = { confirmDeletePage = true },
                onAppSettings = { values ->
                    preferences.setMainState(
                        mainState.copy(appSettings = values)
                    )
                },
                onTypeSettings = { values ->
                    preferences.setMainState(
                        mainState.copy(
                            typeSettings = mainState.typeSettings +
                                (selected.mode.name to values)
                        )
                    )
                },
                onPageConfig = { key, value ->
                    scope.launch {
                        repo.updateWorkspace(
                            selected.copy(
                                config = if (value == null) {
                                    selected.config - key
                                } else {
                                    selected.config + (key to value)
                                }
                            )
                        )
                    }
                },
                onRoomSearch = {
                    onSettingsOpenChange(false)
                    roomSearchRequest++
                },
                onRoomTidy = {
                    val tidy = com.blife_os.bisto.core.engines.room
                        .RoomArranging.tidy(layout)
                    scope.launch {
                        repo.saveLayout(
                            layout.copy(
                                placements = layout.placements.map { p ->
                                    tidy[p.id]?.let { (x, z) ->
                                        p.copy(
                                            config = p.config +
                                                ("roomX" to x.toString()) +
                                                ("roomZ" to z.toString()) +
                                                ("roomZone" to
                                                    com.blife_os.bisto.core
                                                        .engines.room
                                                        .RoomEngine
                                                        .snapZone(x, z).name)
                                        )
                                    } ?: p
                                }
                            ),
                            "tidy"
                        )
                    }
                    onSettingsOpenChange(false)
                },
                onRoomFocus = {
                    onSettingsOpenChange(false)
                    roomFocusRequest++
                },
                onRoomTopDown = {
                    onSettingsOpenChange(false)
                    roomTopDownRequest++
                },
                onRoomGrouping = {
                    val grouping = com.blife_os.bisto.core.engines.room
                        .RoomArranging.groupingSuggestion(layout)
                    if (grouping != null) {
                        val groupId = StableIds.newId()
                        val pos = (layout.placements
                            .maxOfOrNull { it.position } ?: -1) + 1
                        scope.launch {
                            repo.saveLayout(
                                layout.copy(
                                    groups = layout.groups + MainGroup(
                                        id = groupId,
                                        workspaceId = layout.workspace.id,
                                        name = "Group",
                                        position = layout.groups.size
                                    ),
                                    placements = layout.placements.map { p ->
                                        if (p.id in grouping.candidateIds) {
                                            p.copy(groupId = groupId)
                                        } else {
                                            p
                                        }
                                    } + MainPlacement(
                                        id = StableIds.newId(),
                                        workspaceId = layout.workspace.id,
                                        kind = SlotKind.GROUP,
                                        position = pos,
                                        config = mapOf("groupId" to groupId)
                                    )
                                ),
                                "grouping"
                            )
                        }
                    }
                    onSettingsOpenChange(false)
                },
                onResetRoomPositions = {
                    scope.launch {
                        repo.saveLayout(
                            layout.copy(
                                placements = layout.placements.map { p ->
                                    p.copy(
                                        config = p.config - "roomX" -
                                            "roomZ" - "roomZone"
                                    )
                                }
                            ),
                            "reset-room-positions"
                        )
                    }
                },
                onUndo = { scope.launch { repo.undo(selected.id) } },
                onHistory = { showHistory = true },
                onExport = { showExport = true },
                onImport = { showImport = true }
            )
        )
    }

    if (showBuilder) {
        Dialog(onDismissRequest = { showBuilder = false }) {
            BuilderCard(
                onCreate = { presetId, name ->
                    scope.launch {
                        val page = repo.createPage(
                            name.ifBlank { defaultName },
                            MainLayoutMode.DASHBOARD, presetId
                        )
                        preferences.setMainState(
                            mainState.copy(
                                workspaceId = page.id, builderDone = true
                            )
                        )
                        showBuilder = false
                        onSettingsOpenChange(false)
                    }
                },
                onSkip = {
                    preferences.setMainState(
                        mainState.copy(builderDone = true)
                    )
                    showBuilder = false
                }
            )
        }
    }

    if (showPageSettings) {
        PageSettingsDialog(
            layout = layout,
            onDismiss = { showPageSettings = false },
            onSave = { workspace ->
                showPageSettings = false
                scope.launch { repo.updateWorkspace(workspace) }
            }
        )
    }

    if (showHistory) {
        HistoryDialog(
            layout = layout, history = history,
            onDismiss = { showHistory = false },
            onRestore = { entryId ->
                showHistory = false
                scope.launch { repo.restoreHistory(entryId, selected.id) }
            }
        )
    }

    if (showExport) {
        ExportDialog(
            json = MainLayoutCodec.encode(layout),
            onDismiss = { showExport = false }
        )
    }

    if (showImport) {
        ImportDialog(
            onDismiss = { showImport = false },
            onImport = { json, done ->
                scope.launch {
                    val page = repo.importLayout(json)
                    if (page != null) {
                        selectPage(page.id)
                        showImport = false
                    } else {
                        done(false)
                    }
                }
            }
        )
    }

    if (confirmDeletePage) {
        AlertDialog(
            onDismissRequest = { confirmDeletePage = false },
            title = { Text(stringResource(R.string.main_delete_page)) },
            text = { Text(stringResource(R.string.main_delete_page_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeletePage = false
                    scope.launch {
                        if (repo.deletePage(selected.id)) {
                            workspaces.firstOrNull { it.id != selected.id }
                                ?.let { selectPage(it.id) }
                        }
                    }
                }) { Text(stringResource(R.string.main_delete_page)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePage = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

internal fun resolvedSettings(
    mainState: com.blife_os.bisto.core.engines.main.MainReturnState,
    layout: MainLayout,
    placement: MainPlacement?
): Map<String, String> = MainSettings.resolve(
    app = mainState.appSettings,
    type = mainState.typeSettings[layout.workspace.mode.name].orEmpty(),
    page = layout.workspace.config,
    slot = placement?.config.orEmpty()
)

private fun movePlacement(layout: MainLayout, id: String, delta: Int): MainLayout {
    val sorted = layout.placements.sortedWith(compareBy({ it.position }, { it.id }))
        .toMutableList()
    val index = sorted.indexOfFirst { it.id == id }
    val target = index + delta
    if (index < 0 || target !in sorted.indices) return layout
    val moved = sorted.removeAt(index)
    sorted.add(target, moved)
    return layout.copy(
        placements = sorted.mapIndexed { i, p -> p.copy(position = i) }
    )
}

@Composable
private fun BuilderCard(onCreate: (String, String) -> Unit, onSkip: () -> Unit) {
    var presetId by remember { mutableStateOf(MainPresets.ALL.first().id) }
    var name by remember { mutableStateOf("") }
    val preset = MainPresets.byId(presetId) ?: MainPresets.ALL.first()
    val arabic = Locale.getDefault().language == "ar"
    Card(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.main_builder_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                stringResource(R.string.main_builder_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MainPresets.ALL, key = { it.id }) { candidate ->
                    FilterChip(
                        selected = candidate.id == presetId,
                        onClick = { presetId = candidate.id },
                        label = {
                            Text(if (arabic) candidate.nameAr else candidate.nameEn)
                        }
                    )
                }
            }
            // Design preview: what the preset page will hold.
            Text(
                preset.sectionIds.mapNotNull { BlifeSectionRegistry.byId(it) }
                    .joinToString(" · ") { def ->
                        if (arabic) def.titleAr else def.titleEn
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text(stringResource(R.string.main_page_name)) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onCreate(presetId, name) }) {
                    Text(stringResource(R.string.main_builder_create))
                }
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.main_builder_skip))
                }
            }
        }
    }
}

/** Accessibility twin: every slot as a plain list row, same actions. */
@Composable
private fun MainListTwin(
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: com.blife_os.bisto.core.engines.main.MainReturnState,
    editing: Boolean,
    onTap: (MainPlacement) -> Unit,
    onLongPress: (MainPlacement) -> Unit,
    onToggleGroup: (MainGroup) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(layout.placements.sortedWith(compareBy({ it.position }, { it.id })),
            key = { it.id }) { placement ->
            SlotCard(
                placement = placement, layout = layout, counts = counts,
                settings = resolvedSettings(mainState, layout, placement),
                editing = editing, wide = true,
                onTap = { onTap(placement) },
                onLongPress = { onLongPress(placement) },
                onToggleGroup = onToggleGroup,
                onQuickAction = {}
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SlotCard(
    placement: MainPlacement,
    layout: MainLayout,
    counts: Map<String, Int>,
    settings: Map<String, String>,
    editing: Boolean,
    wide: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onToggleGroup: (MainGroup) -> Unit,
    onQuickAction: (String) -> Unit
) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BlifeApplication).mainRepository
    val shapeOnly = settings[MainSettings.SHAPE_ONLY] == "1"
    val showLabels = settings[MainSettings.SHOW_LABELS] != "0" && !shapeOnly
    val sectionDef = BlifeSectionRegistry.byId(placement.sectionId)
    // remember + LaunchedEffect, not produceState: the compose
    // ProduceStateDoesNotAssignValue lint check (error severity)
    // does not trace the `value =` assignment in this form and
    // failed the 0.69.3 lint job. Semantics are the same: reset
    // to null when the placement changes, then load the title.
    var itemTitle by remember(placement.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(placement.id) {
        itemTitle = if (placement.kind == SlotKind.ITEM) {
            repo.itemTitle(placement.itemKind, placement.itemId)
        } else null
    }
    val missing = placement.kind == SlotKind.ITEM && itemTitle == null ||
        (placement.kind == SlotKind.SECTION && sectionDef == null)
    val group = layout.groups.firstOrNull {
        it.id == (placement.config["groupId"] ?: placement.groupId)
    }
    val title = when {
        placement.titleOverride.isNotBlank() -> placement.titleOverride
        missing -> stringResource(R.string.main_missing_source)
        placement.kind == SlotKind.SECTION || placement.kind == SlotKind.SAVED_VIEW ->
            sectionDef?.let { stringResource(sectionLabelRes(it)) }
                ?: placement.sectionId
        placement.kind == SlotKind.ITEM -> itemTitle ?: placement.itemKind
        placement.kind == SlotKind.GROUP ->
            group?.name ?: stringResource(R.string.main_group)
        placement.kind == SlotKind.CLOCK -> stringResource(R.string.main_clock)
        placement.kind == SlotKind.ACTION ->
            if (placement.config["actionId"] == "quick_actions") {
                stringResource(R.string.main_quick_actions)
            } else stringResource(R.string.main_action)
        else -> stringResource(R.string.main_empty)
    }
    val count = when (placement.kind) {
        SlotKind.SECTION, SlotKind.SAVED_VIEW -> counts[placement.sectionId]
        SlotKind.GROUP -> group?.let { layout.inGroup(it.id).size }
        else -> null
    }
    val badge = count?.let {
        BadgeRule.fromSettings(settings).resolve(it, shapeOnly = shapeOnly)
    } ?: BadgeState.None

    Card(
        modifier = Modifier.fillMaxWidth()
            .semantics { contentDescription = title }
            .combinedClickable(onClick = onTap, onLongClick = onLongPress),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (placement.kind) {
                    SlotKind.CLOCK -> Icons.Filled.DateRange
                    SlotKind.EMPTY -> Icons.Filled.Add
                    SlotKind.GROUP -> Icons.Filled.List
                    SlotKind.ACTION -> Icons.Filled.Star
                    else -> sectionDef?.let { sectionIcon(it) } ?: Icons.Filled.Edit
                }
                Icon(
                    icon, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.size(10.dp))
                if (showLabels) {
                    Text(
                        title, style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                when (badge) {
                    BadgeState.None -> Unit
                    BadgeState.Dot -> Box(
                        Modifier.size(10.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    is BadgeState.Count -> Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            badge.text,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                if (editing) {
                    Icon(
                        Icons.Filled.Edit, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            when (placement.kind) {
                SlotKind.CLOCK -> ClockFace(settings)
                SlotKind.EMPTY -> if (showLabels) {
                    Text(
                        stringResource(R.string.main_empty_slot),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.main_empty_slot_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SlotKind.ACTION ->
                    if (placement.config["actionId"] == "quick_actions") {
                        QuickActionsRow(onQuickAction)
                    }
                SlotKind.SECTION, SlotKind.SAVED_VIEW -> if (showLabels && count != null) {
                    Text(
                        if (placement.sectionId == "tasks") {
                            stringResource(R.string.main_today_open, count)
                        } else {
                            stringResource(R.string.main_items_count, count)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (placement.kind == SlotKind.SAVED_VIEW &&
                        placement.config["filter"].isNullOrBlank().not()
                    ) {
                        Text(
                            placement.config.getValue("filter"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SlotKind.GROUP -> if (group != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(
                                R.string.main_items_count, layout.inGroup(group.id).size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onToggleGroup(group) }) {
                            Icon(
                                if (group.collapsed) Icons.Filled.KeyboardArrowDown
                                else Icons.Filled.KeyboardArrowUp,
                                contentDescription = stringResource(
                                    if (group.collapsed) R.string.main_expand
                                    else R.string.main_collapse
                                )
                            )
                        }
                    }
                }
                else -> Unit
            }
            if (missing && showLabels) {
                Text(
                    stringResource(R.string.main_missing_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
internal fun ClockFace(settings: Map<String, String>) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }
    val pattern = if (settings[MainSettings.CLOCK_24H] == "0") "h:mm a" else "HH:mm"
    Column {
        Text(
            now.format(DateTimeFormatter.ofPattern(pattern)),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Next Alarm Everywhere (G11): the clock slot always says
        // what rings next, fed by the clock repository flow.
        com.blife_os.bisto.ui.clock.NextAlarmLine()
    }
}

@Composable
internal fun QuickActionsRow(onQuickAction: (String) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val actions = listOf(
            "task" to R.string.main_quick_task,
            "note" to R.string.main_quick_note,
            "idea" to R.string.main_quick_idea,
            "sheet" to R.string.main_quick_sheet
        )
        actions.forEach { (id, label) ->
            OutlinedButton(
                onClick = { onQuickAction(id) },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    stringResource(label), maxLines = 1,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun QuickActionsDialog(onDismiss: () -> Unit, onAction: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.main_quick_actions),
                    style = MaterialTheme.typography.titleMedium
                )
                QuickActionsRow(onAction)
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.nav_close))
                }
            }
        }
    }
}

@Composable
private fun SlotPreviewDialog(
    placement: MainPlacement,
    counts: Map<String, Int>,
    onDismiss: () -> Unit,
    onOpenOriginal: () -> Unit,
    onRemove: () -> Unit
) {
    val sectionDef = BlifeSectionRegistry.byId(placement.sectionId)
    val context = LocalContext.current
    val repo = (context.applicationContext as BlifeApplication).mainRepository
    // remember + LaunchedEffect, not produceState: the compose
    // ProduceStateDoesNotAssignValue lint check (error severity)
    // does not trace the `value =` assignment in this form and
    // failed the 0.69.3 lint job. Semantics are the same: reset
    // to null when the placement changes, then load the title.
    var itemTitle by remember(placement.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(placement.id) {
        itemTitle = if (placement.kind == SlotKind.ITEM) {
            repo.itemTitle(placement.itemKind, placement.itemId)
        } else null
    }
    val missing = placement.kind == SlotKind.ITEM && itemTitle == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    placement.titleOverride.isNotBlank() -> placement.titleOverride
                    missing -> stringResource(R.string.main_missing_source)
                    placement.kind == SlotKind.ITEM -> itemTitle ?: placement.itemKind
                    placement.kind == SlotKind.CLOCK ->
                        stringResource(R.string.main_clock)
                    else -> sectionDef?.let { stringResource(sectionLabelRes(it)) }
                        ?: placement.sectionId
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (placement.kind == SlotKind.CLOCK) {
                    ClockFace(MainSettings.DEFAULTS)
                }
                counts[placement.sectionId]?.let { count ->
                    Text(stringResource(R.string.main_items_count, count))
                }
                if (missing) Text(stringResource(R.string.main_missing_body))
            }
        },
        confirmButton = {
            if (!missing) {
                TextButton(onClick = onOpenOriginal) {
                    Text(stringResource(R.string.main_open_original))
                }
            }
        },
        dismissButton = {
            Row {
                if (missing) {
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.main_remove_slot))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.nav_close))
                }
            }
        }
    )
}

@Composable
private fun SlotPickerDialog(
    onDismiss: () -> Unit,
    onPick: (MainPlacement) -> Unit,
    onPickGroup: (String) -> Unit
) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BlifeApplication).mainRepository
    var tab by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filterText by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    // See the itemTitle note above: produceState trips the
    // ProduceStateDoesNotAssignValue lint error here.
    var pickerItems by remember(query) {
        mutableStateOf<List<MainPickerItem>>(emptyList())
    }
    LaunchedEffect(query) {
        pickerItems = repo.pickerItems(query)
    }
    fun base(kind: SlotKind) = MainPlacement(
        id = "", workspaceId = "", kind = kind
    )
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.main_add_slot),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        R.string.main_pick_section,
                        R.string.main_pick_item,
                        R.string.main_pick_more
                    ).forEachIndexed { index, label ->
                        FilterChip(
                            selected = tab == index,
                            onClick = { tab = index },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                when (tab) {
                    0 -> LazyColumn(Modifier.height(360.dp)) {
                        val sections = BlifeSectionRegistry
                            .withCapability(SectionCapability.MAIN_PLACEMENT)
                            .filter { !it.isMain }
                        items(sections, key = { it.id }) { def ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        onPick(base(SlotKind.SECTION)
                                            .copy(sectionId = def.id))
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(sectionIcon(def), contentDescription = null)
                                Spacer(Modifier.size(12.dp))
                                Text(stringResource(sectionLabelRes(def)))
                            }
                        }
                    }
                    1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(Modifier.height(320.dp)) {
                            items(pickerItems, key = { "${it.itemKind}:${it.itemId}" }) { item ->
                                Column(
                                    Modifier.fillMaxWidth()
                                        .clickable {
                                            onPick(
                                                base(SlotKind.ITEM).copy(
                                                    sectionId = item.sectionId,
                                                    itemKind = item.itemKind,
                                                    itemId = item.itemId,
                                                    itemStableId = item.itemStableId,
                                                    titleOverride = ""
                                                )
                                            )
                                        }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(item.title, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text(
                                        item.itemKind,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                onPick(base(SlotKind.CLOCK).copy(size = SlotSize.L))
                            }) { Text(stringResource(R.string.main_pick_clock)) }
                            OutlinedButton(onClick = { onPick(base(SlotKind.EMPTY)) }) {
                                Text(stringResource(R.string.main_pick_empty))
                            }
                            OutlinedButton(onClick = {
                                onPick(
                                    base(SlotKind.ACTION).copy(
                                        size = SlotSize.L,
                                        config = mapOf("actionId" to "quick_actions")
                                    )
                                )
                            }) { Text(stringResource(R.string.main_quick_actions)) }
                        }
                        OutlinedTextField(
                            value = groupName, onValueChange = { groupName = it },
                            label = { Text(stringResource(R.string.main_group_name)) },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                onPickGroup(groupName.ifBlank { "Group" })
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.main_pick_group)) }
                        OutlinedTextField(
                            value = filterText, onValueChange = { filterText = it },
                            label = {
                                Text(stringResource(R.string.main_saved_view_filter))
                            },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            stringResource(R.string.main_pick_saved_view),
                            style = MaterialTheme.typography.titleSmall
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val sections = BlifeSectionRegistry
                                .withCapability(SectionCapability.MAIN_PLACEMENT)
                                .filter { !it.isMain }
                            items(sections, key = { it.id }) { def ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onPick(
                                            base(SlotKind.SAVED_VIEW).copy(
                                                sectionId = def.id,
                                                config = mapOf("filter" to filterText)
                                            )
                                        )
                                    },
                                    label = { Text(stringResource(sectionLabelRes(def))) }
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun SlotToolsDialog(
    layout: MainLayout,
    placement: MainPlacement,
    mainState: com.blife_os.bisto.core.engines.main.MainReturnState,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
    onReplace: () -> Unit,
    onChange: (MainPlacement) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit
) {
    var title by remember(placement.id) { mutableStateOf(placement.titleOverride) }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(
                Modifier.padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(R.string.main_slot_settings),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.main_slot_level),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        onChange(placement.copy(titleOverride = it))
                    },
                    label = { Text(stringResource(R.string.main_title_override)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.main_size))
                    SlotSize.values().forEach { size ->
                        FilterChip(
                            selected = placement.size == size,
                            onClick = { onChange(placement.copy(size = size)) },
                            label = {
                                Text(
                                    stringResource(
                                        when (size) {
                                            SlotSize.S -> R.string.main_size_s
                                            SlotSize.M -> R.string.main_size_m
                                            SlotSize.L -> R.string.main_size_l
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
                // Per-slot overrides; absent key = inherited.
                listOf(
                    MainSettings.SHOW_LABELS to R.string.main_show_labels,
                    MainSettings.SHOW_BADGES to R.string.main_show_badges,
                    MainSettings.BADGE_DOT to R.string.main_badge_dot,
                    MainSettings.SHAPE_ONLY to R.string.main_shape_only
                ).forEach { (key, label) ->
                    val resolved = resolvedSettings(mainState, layout, placement)[key]
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(label),
                            modifier = Modifier.weight(1f)
                        )
                        if (key in placement.config) {
                            TextButton(onClick = {
                                onChange(placement.copy(config = placement.config - key))
                            }) { Text(stringResource(R.string.main_reset_inherited)) }
                        }
                        Switch(
                            checked = resolved == "1",
                            onCheckedChange = { on ->
                                onChange(
                                    placement.copy(
                                        config = placement.config +
                                            (key to if (on) "1" else "0")
                                    )
                                )
                            }
                        )
                    }
                }

                if (layout.workspace.mode == MainLayoutMode.ROOM) {
                    Text(
                        stringResource(R.string.main_room_furniture),
                        style = MaterialTheme.typography.titleSmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FurnitureCatalog.ALL, key = { it.kind.name }) { def ->
                            FilterChip(
                                selected = FurnitureCatalog
                                    .resolve(placement).kind == def.kind,
                                onClick = {
                                    onChange(
                                        placement.copy(
                                            config = placement.config +
                                                ("roomFurniture" to def.kind.name) +
                                                ("roomZone" to def.defaultZone.name)
                                        )
                                    )
                                },
                                label = {
                                    Text(stringResource(furnitureLabelRes(def.kind)))
                                }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.main_room_color),
                        style = MaterialTheme.typography.titleSmall
                    )
                    FurnitureCatalog.PALETTES.forEach { (_, colors) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            colors.forEach { argb ->
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape)
                                        .background(Color(argb.toInt()))
                                        .clickable {
                                            onChange(
                                                placement.copy(
                                                    config = placement.config +
                                                        ("roomColor" to
                                                            argb.toString(16))
                                                )
                                            )
                                        }
                                )
                            }
                        }
                    }
                    TextButton(onClick = {
                        onChange(
                            placement.copy(config = placement.config - "roomColor")
                        )
                    }) {
                        Text(stringResource(R.string.main_reset_inherited))
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RoomMaterial.values().toList(), key = { it.name }) { mat ->
                            FilterChip(
                                selected = placement.config["roomMaterial"] ==
                                    mat.name,
                                onClick = {
                                    onChange(
                                        placement.copy(
                                            config = placement.config +
                                                ("roomMaterial" to mat.name)
                                        )
                                    )
                                },
                                label = { Text(mat.name.lowercase()) }
                            )
                        }
                    }
                    listOf(
                        "roomPinned" to R.string.main_room_pinned,
                        "roomAutoOpen" to R.string.main_room_auto_open,
                        "roomOpen" to R.string.main_room_open
                    ).forEach { (key, label) ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(label),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = placement.config[key] == "1",
                                onCheckedChange = { on ->
                                    onChange(
                                        placement.copy(
                                            config = placement.config +
                                                (key to if (on) "1" else "0")
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                if (layout.groups.isNotEmpty()) {
                    Text(
                        stringResource(R.string.main_group),
                        style = MaterialTheme.typography.titleSmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = placement.groupId == null,
                                onClick = { onChange(placement.copy(groupId = null)) },
                                label = { Text(stringResource(R.string.main_ungrouped)) }
                            )
                        }
                        items(layout.groups, key = { it.id }) { group ->
                            FilterChip(
                                selected = placement.groupId == group.id,
                                onClick = {
                                    onChange(placement.copy(groupId = group.id))
                                },
                                label = { Text(group.name) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onMove(-1) }) {
                        Text(stringResource(R.string.main_move_up))
                    }
                    OutlinedButton(onClick = { onMove(1) }) {
                        Text(stringResource(R.string.main_move_down))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onPreview) {
                        Text(stringResource(R.string.main_preview))
                    }
                    TextButton(onClick = onOpen) {
                        Text(stringResource(R.string.main_open_original))
                    }
                    TextButton(onClick = onReplace) {
                        Text(stringResource(R.string.main_add_slot))
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onRemove) {
                        Text(
                            stringResource(R.string.main_remove_slot),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.main_done))
                    }
                }
            }
        }
    }
}

@Composable
private fun PageSettingsDialog(
    layout: MainLayout,
    onDismiss: () -> Unit,
    onSave: (com.blife_os.bisto.core.engines.main.MainWorkspace) -> Unit
) {
    var workspace by remember { mutableStateOf(layout.workspace) }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(
                Modifier.padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(R.string.main_page_settings),
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = workspace.name,
                    onValueChange = { workspace = workspace.copy(name = it) },
                    label = { Text(stringResource(R.string.main_page_name)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MainLayoutMode.values().forEach { mode ->
                        FilterChip(
                            selected = workspace.mode == mode,
                            onClick = { workspace = workspace.copy(mode = mode) },
                            label = {
                                Text(
                                    stringResource(
                                        when (mode) {
                                            MainLayoutMode.DASHBOARD ->
                                                R.string.main_mode_dashboard
                                            MainLayoutMode.ORBIT -> R.string.main_mode_orbit
                                            MainLayoutMode.ROOM -> R.string.main_mode_room
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
                Text(
                    stringResource(R.string.main_page_level),
                    style = MaterialTheme.typography.titleSmall
                )
                listOf(
                    MainSettings.SHOW_LABELS to R.string.main_show_labels,
                    MainSettings.SHOW_BADGES to R.string.main_show_badges,
                    MainSettings.SHAPE_ONLY to R.string.main_shape_only
                ).forEach { (key, label) ->
                    val resolved = workspace.config[key] ?: MainSettings.DEFAULTS[key]
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(label), modifier = Modifier.weight(1f))
                        Switch(
                            checked = resolved == "1",
                            onCheckedChange = { on ->
                                workspace = workspace.copy(
                                    config = workspace.config +
                                        (key to if (on) "1" else "0")
                                )
                            }
                        )
                    }
                }
                if (workspace.mode == MainLayoutMode.ORBIT) {
                    listOf(
                        MainSettings.ORBIT_AUTO_ROTATE to
                            R.string.main_orbit_auto_rotate,
                        MainSettings.ORBIT_MOONS to R.string.main_orbit_moons,
                        MainSettings.ORBIT_TIMELINE to
                            R.string.main_orbit_timeline,
                        MainSettings.ORBIT_CALM to R.string.main_orbit_calm
                    ).forEach { (key, label) ->
                        val resolved =
                            workspace.config[key] ?: MainSettings.DEFAULTS[key]
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(label),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = resolved == "1",
                                onCheckedChange = { on ->
                                    workspace = workspace.copy(
                                        config = workspace.config +
                                            (key to if (on) "1" else "0")
                                    )
                                }
                            )
                        }
                    }
                }
                if (workspace.mode == MainLayoutMode.ROOM) {
                    listOf(
                        MainSettings.ROOM_FOLLOW_LOOK to
                            R.string.main_room_follow_look,
                        MainSettings.ROOM_GRID to R.string.main_room_grid,
                        MainSettings.ROOM_LIGHT_TIME to
                            R.string.main_room_light_time,
                        MainSettings.ROOM_LIVING to R.string.main_room_living,
                        MainSettings.ROOM_PET to R.string.main_room_pet,
                        MainSettings.ROOM_PET_FREE to R.string.main_room_pet_free
                    ).forEach { (key, label) ->
                        val resolved =
                            workspace.config[key] ?: MainSettings.DEFAULTS[key]
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(label),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = resolved == "1",
                                onCheckedChange = { on ->
                                    workspace = workspace.copy(
                                        config = workspace.config +
                                            (key to if (on) "1" else "0")
                                    )
                                }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.main_room_scale))
                        listOf(
                            "small" to R.string.main_size_s,
                            "medium" to R.string.main_size_m,
                            "large" to R.string.main_size_l
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = (workspace.config[
                                    MainSettings.ROOM_SCALE
                                ] ?: "medium") == value,
                                onClick = {
                                    workspace = workspace.copy(
                                        config = workspace.config +
                                            (MainSettings.ROOM_SCALE to value)
                                    )
                                },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.main_room_light_room))
                        listOf(
                            "auto" to R.string.main_room_auto,
                            "1" to R.string.main_room_on,
                            "0" to R.string.main_room_off
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = (workspace.config[
                                    MainSettings.ROOM_LIGHT_ROOM
                                ] ?: "auto") == value,
                                onClick = {
                                    workspace = workspace.copy(
                                        config = workspace.config +
                                            (MainSettings.ROOM_LIGHT_ROOM to value)
                                    )
                                },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }

                if (workspace.mode == MainLayoutMode.ROOM) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.main_room_season))
                        listOf(
                            "off" to R.string.main_room_off,
                            "auto" to R.string.main_room_auto,
                            "spring" to R.string.main_season_spring,
                            "summer" to R.string.main_season_summer,
                            "autumn" to R.string.main_season_autumn,
                            "winter" to R.string.main_season_winter
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = (workspace.config[
                                    MainSettings.ROOM_SEASON
                                ] ?: "off") == value,
                                onClick = {
                                    workspace = workspace.copy(
                                        config = workspace.config +
                                            (MainSettings.ROOM_SEASON to value)
                                    )
                                },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(stringResource(R.string.main_room_pet_allowed))
                        listOf(
                            "all" to R.string.main_room_pet_all,
                            "bear" to R.string.main_room_pet_bear,
                            "duck" to R.string.main_room_pet_duck,
                            "none" to R.string.main_room_off
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = (workspace.config[
                                    MainSettings.ROOM_PET_ALLOWED
                                ] ?: "all") == value,
                                onClick = {
                                    workspace = workspace.copy(
                                        config = workspace.config +
                                            (MainSettings.ROOM_PET_ALLOWED to value)
                                    )
                                },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.main_time_rule))
                        Text(
                            stringResource(R.string.main_time_rule_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = workspace.timeRule.enabled,
                        onCheckedChange = { on ->
                            workspace = workspace.copy(
                                timeRule = workspace.timeRule.copy(enabled = on)
                            )
                        }
                    )
                }
                if (workspace.timeRule.enabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..7).forEach { day ->
                            FilterChip(
                                selected = day in workspace.timeRule.days,
                                onClick = {
                                    val days = workspace.timeRule.days
                                    workspace = workspace.copy(
                                        timeRule = workspace.timeRule.copy(
                                            days = if (day in days) days - day
                                            else days + day
                                        )
                                    )
                                },
                                label = { Text(day.toString()) }
                            )
                        }
                    }
                    HourStepper(
                        labelRes = R.string.main_from_hour,
                        hour = workspace.timeRule.startMinute / 60,
                        onHour = { hour ->
                            workspace = workspace.copy(
                                timeRule = workspace.timeRule.copy(
                                    startMinute = hour * 60
                                )
                            )
                        }
                    )
                    HourStepper(
                        labelRes = R.string.main_to_hour,
                        hour = workspace.timeRule.endMinute / 60,
                        onHour = { hour ->
                            workspace = workspace.copy(
                                timeRule = workspace.timeRule.copy(
                                    endMinute = hour * 60
                                )
                            )
                        }
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(onClick = { onSave(workspace) }) {
                        Text(stringResource(R.string.save))
                    }
                }
            }
        }
    }
}

@Composable
private fun HourStepper(labelRes: Int, hour: Int, onHour: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(labelRes), modifier = Modifier.weight(1f))
        IconButton(onClick = { onHour((hour + 23) % 24) }) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        Text(hour.toString().padStart(2, '0'))
        IconButton(onClick = { onHour((hour + 1) % 24) }) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
        }
    }
}

@Composable
private fun HistoryDialog(
    layout: MainLayout,
    history: List<com.blife_os.bisto.core.engines.main.MainLayoutHistoryEntry>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_history)) },
        text = {
            if (history.isEmpty()) {
                Text(stringResource(R.string.main_history_empty))
            } else {
                LazyColumn(Modifier.height(320.dp)) {
                    items(history, key = { it.id }) { entry ->
                        val snapshot = remember(entry.id) {
                            MainLayoutCodec.decode(entry.snapshotJson)
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.label.ifBlank { entry.id.take(8) })
                                if (snapshot != null) {
                                    val diff = MainRules.diffSummary(layout, snapshot)
                                    Text(
                                        stringResource(
                                            R.string.main_layout_diff,
                                            diff.added, diff.removed, diff.changed
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(onClick = { onRestore(entry.id) }) {
                                Text(stringResource(R.string.main_restore_layout))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.nav_close))
            }
        }
    )
}

@Composable
private fun ExportDialog(json: String, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_export_layout)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = json, onValueChange = {},
                    readOnly = true, modifier = Modifier.fillMaxWidth().height(160.dp)
                )
                if (copied) Text(stringResource(R.string.main_copied))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(json))
                copied = true
            }) { Text(stringResource(R.string.main_copy)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.nav_close))
            }
        }
    )
}

@Composable
private fun ImportDialog(
    onDismiss: () -> Unit,
    onImport: (String, (Boolean) -> Unit) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_import_layout)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.main_import_hint))
                OutlinedTextField(
                    value = text, onValueChange = { text = it; failed = false },
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
                if (failed) {
                    Text(
                        stringResource(R.string.main_import_failed),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onImport(text) { ok -> failed = !ok } }) {
                Text(stringResource(R.string.main_import_layout))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
