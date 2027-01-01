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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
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
import com.blife_os.bisto.ui.main.MainScreen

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
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingExit by rememberSaveable { mutableStateOf(false) }
    val activity = context.findActivity()

    fun openSection(id: String) {
        val def = BlifeSectionRegistry.byId(id) ?: return
        moreOpen = false
        sideOpen = false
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
                    ProfileStrip(
                        showMenu = config.sideEnabled && !wide,
                        onMenu = { sideOpen = true },
                        onProfile = onOpenProfile
                    )
                    SearchEntry(onClick = onOpenSearch)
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
                                onOpenPeople = onOpenPeople
                            )
                            SectionIds.TASKS -> TodayScreen(
                                onAddTask = onAddTask,
                                onOpenTask = onOpenTask,
                                onOpenSearch = onOpenSearch,
                                onOpenBlocks = onOpenMore,
                                onOpenReview = onOpenReview,
                                onOpenSettings = onOpenSettings
                            )
                            // Main (G6): the workspace pages replace the
                            // old Today fallback; Today stays reachable
                            // as the Tasks section and its own route.
                            else -> MainScreen(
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
        if (sideOpen && config.sideEnabled && !wide) {
            SideDrawer(
                entryIds = config.sideEntries,
                selected = selected,
                labelFor = { id, fallback -> config.labelFor(id, fallback) },
                onClose = { sideOpen = false },
                onOpen = { openSection(it) }
            )
        }
    }
}

@Composable
private fun SearchEntry(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = stringResource(R.string.nav_search_entry),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                .height(72.dp)
                .padding(horizontal = 4.dp),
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

@Composable
private fun MainItem(selected: Boolean, onMain: () -> Unit, modifier: Modifier = Modifier) {
    val def = BlifeSectionRegistry.main()
    Column(
        modifier = modifier.clickable(onClick = onMain),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .offset(y = (-10).dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            if (def != null) {
                Icon(
                    sectionIcon(def),
                    contentDescription = stringResource(R.string.nav_main),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            stringResource(R.string.nav_main),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.offset(y = (-8).dp)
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
private fun SideDrawer(
    entryIds: List<String>,
    selected: String,
    labelFor: (String, String) -> String,
    onClose: () -> Unit,
    onOpen: (String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(onClick = onClose)
        )
        Surface(
            modifier = Modifier.fillMaxHeight().fillMaxWidth(0.78f),
            color = MaterialTheme.colorScheme.surface
        ) {
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(entryIds.mapNotNull { BlifeSectionRegistry.byId(it) }, key = { it.id }) { def ->
                    SectionRow(
                        def = def,
                        label = labelFor(def.id, stringResource(sectionLabelRes(def))),
                        selected = selected == def.id
                    ) { onOpen(def.id) }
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

@Composable
private fun ProfileStrip(
    showMenu: Boolean,
    onMenu: () -> Unit,
    onProfile: () -> Unit
) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val profile by preferences.profile.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClick = onProfile),
            contentAlignment = Alignment.Center
        ) {
            if (profile.avatarUri != null) {
                UriImage(
                    uri = profile.avatarUri,
                    contentDescription = stringResource(R.string.profile_photo),
                    modifier = Modifier.size(46.dp).clip(CircleShape)
                )
            } else {
                Text(text = profile.emoji, style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f).clickable(onClick = onProfile)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = profile.emoji, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = profile.name.ifBlank { stringResource(R.string.profile_default_name) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
