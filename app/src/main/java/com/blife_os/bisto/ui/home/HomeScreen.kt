package com.blife_os.bisto.ui.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.navigation.NavMode
import com.blife_os.bisto.core.engines.navigation.ShellBackAction
import com.blife_os.bisto.core.engines.navigation.shellBackAction
import com.blife_os.bisto.core.engines.sections.SectionDef
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.ideas.IdeasTabScreen
import com.blife_os.bisto.ui.notes.NotesTabScreen
import com.blife_os.bisto.ui.projects.ProjectsScreen
import com.blife_os.bisto.ui.sheets.SheetsScreen
import com.blife_os.bisto.ui.shell.BlifeSectionRegistry
import com.blife_os.bisto.ui.shell.SectionIds
import com.blife_os.bisto.ui.shell.defaultNavigationConfig
import com.blife_os.bisto.ui.shell.moreEligibleIds
import com.blife_os.bisto.ui.shell.sectionIcon
import com.blife_os.bisto.ui.shell.sectionLabelRes
import com.blife_os.bisto.ui.today.TodayScreen
import com.blife_os.bisto.ui.main.MainCallbacks
import com.blife_os.bisto.ui.main.MainEditActions
import com.blife_os.bisto.ui.main.MainScreen
import com.blife_os.bisto.ui.side.SideBar

/** Sections whose content lives inside the shell; others open by route. */
private val inPlaceSections = setOf(
    SectionIds.MAIN, SectionIds.TASKS, SectionIds.IDEAS,
    SectionIds.SHEETS, SectionIds.NOTES, SectionIds.WORKS
)

/**
 * App shell (G2): global top entry, centered larger raised Main with
 * four user slots around it (or Main + 3 + More), optional side
 * navigation (drawer on phone, rail when wide). Destinations come
 * from the Section Registry; arrangement from NavigationConfig.
 * Hiding a section never deletes or disables it.
 */
@Composable
fun HomeScreen(
    onAddTask: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenIdea: (Long) -> Unit,
    onOpenSheet: (Long) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenPeople: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMemorization: () -> Unit,
    onOpenRanking: () -> Unit,
    onOpenImportant: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenRoadmap: () -> Unit,
    onOpenConnect: () -> Unit,
    onOpenSection: (String) -> Unit = {},
    onOpenSearchWithQuery: (String) -> Unit = { onOpenSearch() },
    onOpenNavSettings: () -> Unit = onOpenSettings,
    onOpenRelated: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null
) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val storedConfig by preferences.navConfig.collectAsStateWithLifecycle()
    val knownIds = remember { BlifeSectionRegistry.all().map { it.id }.toSet() }
    val config = remember(storedConfig) {
        val base = if (storedConfig.slots.all { it == null } &&
            storedConfig.moreEntries.isEmpty()
        ) defaultNavigationConfig() else storedConfig
        base.validated(knownIds, moreEligibleIds = moreEligibleIds())
    }
    var selected by rememberSaveable {
        mutableStateOf(
            config.startSectionId.takeIf { it in inPlaceSections } ?: SectionIds.MAIN
        )
    }
    var sideOpen by rememberSaveable { mutableStateOf(false) }
    var mainSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var mainEditActions by remember { mutableStateOf<MainEditActions?>(null) }
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingExit by rememberSaveable { mutableStateOf(false) }
    val activity = context.findActivity()

    fun openSection(id: String) {
        val def = BlifeSectionRegistry.byId(id) ?: return
        moreOpen = false
        sideOpen = false
        // Leaving Main closes its settings, so returning to Main
        // does not unexpectedly reopen them (0.70.1 audit).
        if (id != SectionIds.MAIN) mainSettingsOpen = false
        if (id in inPlaceSections) {
            selected = id
        } else {
            onOpenSection(def.route)
        }
    }

    // Back one step at a time: More, side, Main, then Stay/Exit.
    // A single Back never closes the app.
    BackHandler {
        when (shellBackAction(moreOpen, sideOpen, selected == SectionIds.MAIN)) {
            ShellBackAction.CLOSE_MORE -> moreOpen = false
            ShellBackAction.CLOSE_SIDE -> sideOpen = false
            ShellBackAction.GO_TO_MAIN -> selected = SectionIds.MAIN
            ShellBackAction.CONFIRM_EXIT -> confirmingExit = true
        }
    }

    if (confirmingExit) {
        AlertDialog(
            onDismissRequest = { confirmingExit = false },
            title = { Text(stringResource(R.string.exit_title)) },
            text = { Text(stringResource(R.string.exit_body)) },
            confirmButton = {
                TextButton(onClick = { confirmingExit = false }) {
                    Text(stringResource(R.string.nav_close))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        confirmingExit = false
                        activity?.finish()
                    }
                ) {
                    Text(stringResource(R.string.exit_exit))
                }
            }
        )
    }

    if (moreOpen) {
        MoreActionsDialog(
            entryIds = config.visibleMore(),
            onDismiss = { moreOpen = false },
            onOpen = { openSection(it) }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (!wide) {
                    ShellBottomBar(
                        config = config,
                        selected = selected,
                        onOpen = { openSection(it) },
                        onMain = { selected = SectionIds.MAIN },
                        onMore = { moreOpen = true },
                        onEmptySlot = onOpenNavSettings
                    )
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
            ) {
                if (wide && config.sideEnabled) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        val mainDef = BlifeSectionRegistry.main()
                        if (mainDef != null) {
                            NavigationRailItem(
                                selected = selected == SectionIds.MAIN,
                                onClick = { selected = SectionIds.MAIN },
                                icon = {
                                    Icon(sectionIcon(mainDef), contentDescription = null)
                                },
                                label = { Text(stringResource(R.string.nav_main)) }
                            )
                        }
                        config.sideEntries.forEach { id ->
                            val def = BlifeSectionRegistry.byId(id) ?: return@forEach
                            NavigationRailItem(
                                selected = selected == id,
                                onClick = { openSection(id) },
                                icon = { Icon(sectionIcon(def), contentDescription = null) },
                                label = {
                                    Text(
                                        config.labelFor(
                                            id, stringResource(sectionLabelRes(def))
                                        ),
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // The ONE top bar (item 8): avatar/profile,
                    // round search button, gear, sidebar button.
                    // Nothing else crowds the screen in any page.
                    // While Main settings is open its own header is
                    // that one bar — the shell bar steps aside
                    // instead of stacking a second live bar above
                    // it (0.70.1 audit).
                    if (!(selected == SectionIds.MAIN && mainSettingsOpen)) {
                    ShellTopBar(
                        showMenu = config.sideEnabled && !wide,
                        isMain = selected == SectionIds.MAIN,
                        editActions = if (selected == SectionIds.MAIN) {
                            mainEditActions
                        } else {
                            null
                        },
                        onMenu = { sideOpen = true },
                        onProfile = onOpenProfile,
                        onSearch = onOpenSearchWithQuery,
                        onGear = {
                            if (selected == SectionIds.MAIN) {
                                mainSettingsOpen = true
                            } else {
                                onOpenSettings()
                            }
                        }
                    )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        when (selected) {
                            SectionIds.IDEAS -> IdeasTabScreen(
                                onOpenIdea = onOpenIdea, onOpenRelated = onOpenRelated
                            )
                            SectionIds.SHEETS -> SheetsScreen(onOpenSheet = onOpenSheet)
                            SectionIds.NOTES -> NotesTabScreen(onOpenNote = onOpenNote)
                            SectionIds.WORKS -> ProjectsScreen(
                                onBack = null,
                                onOpenProject = onOpenProject,
                                onOpenPeople = onOpenPeople,
                                embedded = true
                            )
                            SectionIds.TASKS -> TodayScreen(
                                onAddTask = onAddTask,
                                onOpenTask = onOpenTask,
                                onOpenSearch = onOpenSearch,
                                onOpenBlocks = onOpenMore,
                                onOpenReview = onOpenReview,
                                onOpenSettings = onOpenSettings,
                                embedded = true
                            )
                            // Main (G6): the workspace pages replace the
                            // old Today fallback; Today stays reachable
                            // as the Tasks section and its own route.
                            else -> MainScreen(
                                settingsOpen = mainSettingsOpen,
                                onSettingsOpenChange = {
                                    mainSettingsOpen = it
                                },
                                onEditingActions = { mainEditActions = it },
                                callbacks = MainCallbacks(
                                    onOpenSectionRoute = { route ->
                                        val def = BlifeSectionRegistry.byRoute(route)
                                        if (def != null) openSection(def.id)
                                        else onOpenSection(route)
                                    },
                                    onOpenItem = { kind, id ->
                                        when (kind) {
                                            "note" -> onOpenNote(id)
                                            "idea" -> onOpenIdea(id)
                                            "sheet" -> onOpenSheet(id)
                                            "project" -> onOpenProject(id)
                                            "task" -> onOpenTask(id)
                                            "person" -> onOpenSection("person/$id")
                                            "roadmap" -> onOpenSection("roadmap/$id")
                                            else -> Unit
                                        }
                                    },
                                    onQuickAction = { action ->
                                        when (action) {
                                            "task" -> onAddTask()
                                            "note" -> onOpenNote(0L)
                                            "idea" -> onOpenIdea(0L)
                                            "sheet" -> onOpenSheet(0L)
                                            else -> Unit
                                        }
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }
        if (config.sideEnabled && !wide) {
            // Restored pre-G2 sidebar: smooth slide from the
            // right over a fading scrim (item 1). Always composed
            // so the exit animation can play.
            SideBar(
                open = sideOpen,
                entries = config.sideEntries
                    .mapNotNull { BlifeSectionRegistry.byId(it) },
                selected = selected,
                labelFor = { id, fallback -> config.labelFor(id, fallback) },
                onClose = { sideOpen = false },
                onOpen = { openSection(it) }
            )
        }
    }
}

@Composable
private fun ShellBottomBar(
    config: com.blife_os.bisto.core.engines.navigation.NavigationConfig,
    selected: String,
    onOpen: (String) -> Unit,
    onMain: () -> Unit,
    onMore: () -> Unit,
    onEmptySlot: () -> Unit
) {
    val slots = config.visibleSlots()
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                // Headroom is part of the bar: the raised house
                // (item 2) is fully inside the layout, never
                // half-hidden under the bar or clipped by it.
                .padding(top = 20.dp, start = 4.dp, end = 4.dp, bottom = 4.dp)
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Slot, slot, MAIN (center, larger, raised), slot, slot/More.
            SlotItem(slots.getOrNull(0), config, selected, onOpen, onEmptySlot, Modifier.weight(1f))
            SlotItem(slots.getOrNull(1), config, selected, onOpen, onEmptySlot, Modifier.weight(1f))
            MainItem(selected == SectionIds.MAIN, onMain, Modifier.weight(1f))
            SlotItem(slots.getOrNull(2), config, selected, onOpen, onEmptySlot, Modifier.weight(1f))
            if (config.mode == NavMode.MAIN_PLUS_3_MORE) {
                Column(
                    modifier = Modifier.weight(1f).clickable(onClick = onMore)
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.nav_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.nav_more),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            } else {
                SlotItem(slots.getOrNull(3), config, selected, onOpen, onEmptySlot, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SlotItem(
    sectionId: String?,
    config: com.blife_os.bisto.core.engines.navigation.NavigationConfig,
    selected: String,
    onOpen: (String) -> Unit,
    onEmptySlot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val def = sectionId?.let { BlifeSectionRegistry.byId(it) }
    if (def == null) {
        // Empty slot with soul: an invitation, not a hole.
        Column(
            modifier = modifier.clickable(onClick = onEmptySlot).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = stringResource(R.string.nav_empty_slot),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Text(
                stringResource(R.string.nav_empty_slot),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1
            )
        }
        return
    }
    val isSelected = selected == def.id
    val tint = if (isSelected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier.clickable { onOpen(def.id) }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent
                )
                .padding(horizontal = 14.dp, vertical = 3.dp)
        ) {
            Icon(sectionIcon(def), contentDescription = null, tint = tint)
        }
        Text(
            config.labelFor(def.id, stringResource(sectionLabelRes(def))),
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Small house silhouette for the Main tab (item 2). */
private val HouseShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.5f, 0f)
    lineTo(w, h * 0.42f)
    lineTo(w, h)
    lineTo(0f, h)
    lineTo(0f, h * 0.42f)
    close()
}

/**
 * Main tab (item 2): a small house, raised above the bar with
 * room reserved for it in the bar's own height so it is never
 * half-hidden, and a raise-then-settle animation on select —
 * it lifts past its resting height and settles down slightly,
 * precisely, instead of jumping.
 */
@Composable
private fun MainItem(selected: Boolean, onMain: () -> Unit, modifier: Modifier = Modifier) {
    // Resting raise; selection animates up then settles back.
    // Values are dp (converted below): as raw pixels the travel
    // was ~5dp at phone density, barely visible (0.70.1 audit).
    // Peak stays inside the bar's 20dp headroom so the house is
    // never clipped or half-hidden.
    val density = LocalDensity.current.density
    val raise = remember { Animatable(if (selected) -10f else -4f) }
    LaunchedEffect(selected) {
        if (selected) {
            raise.animateTo(
                -18f,
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            raise.animateTo(
                -10f,
                spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        } else {
            raise.animateTo(
                -4f,
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    Column(
        modifier = modifier.clickable(onClick = onMain),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationY = raise.value * density }
                .size(width = 52.dp, height = 48.dp)
                .clip(HouseShape)
                .background(
                    if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Home,
                contentDescription = stringResource(R.string.nav_main),
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(26.dp)
                    .offset(y = 5.dp)
            )
        }
        Text(
            stringResource(R.string.nav_main),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.offset(y = (-4).dp)
        )
    }
}

@Composable
private fun MoreActionsDialog(
    entryIds: List<String>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val entries = entryIds.mapNotNull { BlifeSectionRegistry.byId(it) }
        .filter {
            query.isBlank() ||
                it.titleEn.contains(query, ignoreCase = true) ||
                it.titleAr.contains(query)
        }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.nav_more),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.size(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true
                )
                Spacer(Modifier.size(8.dp))
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(entries, key = { it.id }) { def ->
                        SectionRow(def) { onOpen(def.id) }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.nav_close))
                }
            }
        }
    }
}

@Composable
private fun SectionRow(
    def: SectionDef,
    label: String = "",
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            sectionIcon(def),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(14.dp))
        Text(
            label.ifBlank { stringResource(sectionLabelRes(def)) },
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The one top bar for the whole shell (phone-feedback items 4
 * and 8, the red strip in the screenshot): avatar + name, a
 * small round search button that expands into a search field
 * in place (never a permanent search bar), a gear (Main
 * settings on Main, app settings elsewhere) and the sidebar
 * button. While Main Customize is active, Done/Cancel/Add take
 * the search/gear spots — still one bar, nothing over content.
 */
@Composable
private fun ShellTopBar(
    showMenu: Boolean,
    isMain: Boolean,
    editActions: MainEditActions?,
    onMenu: () -> Unit,
    onProfile: () -> Unit,
    onSearch: (String) -> Unit,
    onGear: () -> Unit
) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val profile by preferences.profile.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // Expanding search must land focused with the keyboard up,
    // and Back closes it before anything else (0.70.1 audit:
    // previously a second tap was needed and Back went to
    // Main/exit with the field still open).
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchOpen) {
        if (searchOpen) searchFocus.requestFocus()
    }
    BackHandler(enabled = searchOpen) {
        searchOpen = false
        query = ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f)
                    .focusRequester(searchFocus),
                placeholder = {
                    Text(stringResource(R.string.nav_search_entry))
                },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    IconButton(onClick = {
                        searchOpen = false
                        query = ""
                    }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(
                                R.string.nav_close
                            )
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        searchOpen = false
                        onSearch(query)
                        query = ""
                    }
                )
            )
        } else {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onProfile),
                contentAlignment = Alignment.Center
            ) {
                if (profile.avatarUri != null) {
                    UriImage(
                        uri = profile.avatarUri,
                        contentDescription = stringResource(
                            R.string.profile_photo
                        ),
                        modifier = Modifier.size(42.dp).clip(CircleShape)
                    )
                } else {
                    Text(
                        text = profile.emoji,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            Spacer(Modifier.size(10.dp))
            Column(
                modifier = Modifier.weight(1f).clickable(onClick = onProfile)
            ) {
                Text(
                    text = profile.name.ifBlank {
                        stringResource(R.string.profile_default_name)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (profile.tagline.isNotBlank()) {
                    Text(
                        text = profile.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (editActions != null) {
                IconButton(onClick = editActions.onAddSlot) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(
                            R.string.main_add_slot
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = editActions.onCancel) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = editActions.onDone) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = stringResource(R.string.main_done),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                // Small round search button beside the sidebar
                // button; expands into the field above.
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { searchOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = stringResource(
                            R.string.nav_search_open
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onGear) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = stringResource(
                            if (isMain) {
                                R.string.nav_main_settings
                            } else {
                                R.string.settings_action
                            }
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (showMenu) {
            IconButton(onClick = onMenu) {
                Icon(
                    Icons.Filled.Menu,
                    contentDescription = stringResource(R.string.side_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** The hosting activity, unwrapping any themed/locale context wrappers. */
private fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return context as? Activity
}
