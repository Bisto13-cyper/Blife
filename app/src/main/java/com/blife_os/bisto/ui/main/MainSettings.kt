package com.blife_os.bisto.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SettingsFilter
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainLayoutMode
import com.blife_os.bisto.core.engines.main.MainSettings
import com.blife_os.bisto.core.engines.main.MainShape
import com.blife_os.bisto.core.engines.main.MainShapes
import com.blife_os.bisto.core.engines.main.MainWorkspace
import com.blife_os.bisto.core.engines.orbit.OrbitEngine
import com.blife_os.bisto.core.engines.room.CameraPreset
import com.blife_os.bisto.core.engines.room.RoomCamera
import com.blife_os.bisto.core.engines.room.RoomShell
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsCardGroup
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNavRow
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsRow
import com.blife_os.bisto.ui.components.SettingsSearchFilterBarOptions
import com.blife_os.bisto.ui.components.SettingsScaffold
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import java.util.Locale

/**
 * Main settings (phone-feedback items 3, 5, 6, 7): the same
 * unified settings design as the app Settings — Overview →
 * Category → Cards → Rows, Search and Filter kept distinct,
 * scope labelled on every section — instead of the old dialogs
 * and on-screen bars.
 *
 * First thing in the overview is the quick page list (item 7):
 * switching pages happens here, not from chips on the screen.
 * Work/Customize lives here too (item 6), as do all 25 shapes
 * (item 5) and every control that used to crowd the Main screen
 * (zoom, centre, timeline, list twin, room shell/camera/lamp,
 * search, tidy, focus, overflow actions — item 8).
 */
internal data class MainSettingsState(
    val workspaces: List<MainWorkspace>,
    val selected: MainWorkspace,
    val shape: MainShape,
    val layout: MainLayout,
    val editing: Boolean,
    val listTwin: Boolean,
    val appSettings: Map<String, String>,
    val typeSettings: Map<String, String>,
    val groupingAvailable: Boolean
)

internal data class MainSettingsActions(
    val onClose: () -> Unit,
    val onSelectPage: (String) -> Unit,
    val onNewPage: () -> Unit,
    val onApplyShape: (MainShape) -> Unit,
    val onStartEditing: () -> Unit,
    val onFinishEditing: (Boolean) -> Unit,
    val onAddSlot: () -> Unit,
    val onToggleListTwin: () -> Unit,
    val onRefresh: () -> Unit,
    val onBuilder: () -> Unit,
    val onAddAllSections: () -> Unit,
    val onPageSettings: () -> Unit,
    val onDuplicatePage: () -> Unit,
    val onDeletePage: () -> Unit,
    val onAppSettings: (Map<String, String>) -> Unit,
    val onTypeSettings: (Map<String, String>) -> Unit,
    /** Null value removes the key: reset to inherited. */
    val onPageConfig: (String, String?) -> Unit,
    /** House places: rename, move, remove, add — layout edits with a snapshot. */
    val onRenamePlace: (String, String) -> Unit = { _, _ -> },
    val onMovePlace: (String, Int) -> Unit = { _, _ -> },
    val onDeletePlace: (String) -> Unit = {},
    val onAddPlace: () -> Unit = {},
    val onRoomSearch: () -> Unit,
    val onRoomTidy: () -> Unit,
    val onRoomFocus: () -> Unit,
    val onRoomTopDown: () -> Unit,
    val onRoomGrouping: () -> Unit,
    val onResetRoomPositions: () -> Unit,
    val onUndo: () -> Unit,
    val onHistory: () -> Unit,
    val onExport: () -> Unit,
    val onImport: () -> Unit
)

private enum class MainSettingsCategory(
    val titleRes: Int,
    val bodyRes: Int
) {
    SHAPE(R.string.main_settings_shape, R.string.main_settings_shape_body),
    WORK(
        R.string.main_settings_work_customize,
        R.string.main_settings_work_customize_body
    ),
    PAGE(R.string.main_page_settings, R.string.main_settings_page_body),
    DISPLAY(
        R.string.main_settings_display, R.string.main_settings_display_body
    ),
    ORBIT(R.string.main_settings_orbit, R.string.main_settings_orbit_body),
    HOUSE(R.string.main_settings_house, R.string.main_settings_house_body),
    DATA(R.string.main_settings_data, R.string.main_settings_data_body)
}

@Composable
internal fun MainSettingsScreen(
    state: MainSettingsState,
    actions: MainSettingsActions
) {
    // One shape everywhere (round 3): a title, the tabs that belong to
    // it, and one organised screen inside each tab — the same header
    // spacing and edges as Themes, Looks, Sheets and the rest.
    var tab by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SettingsFilter.ALL) }
    val arabic = Locale.getDefault().language == "ar"
    val tabs = listOf(
        R.string.main_settings_overview,
        R.string.main_settings_shape,
        R.string.main_settings_work_customize,
        R.string.main_page_settings,
        R.string.main_settings_display,
        R.string.main_settings_orbit,
        R.string.main_settings_house,
        R.string.main_settings_data
    )

    BackHandler { actions.onClose() }

    SettingsScaffold(
        title = stringResource(R.string.main_settings_title),
        subtitle = state.selected.name + " · " +
            if (arabic) state.shape.nameAr else state.shape.nameEn,
        tabs = tabs,
        selectedTab = tab,
        onSelectTab = { tab = it },
        onBack = actions.onClose
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 32.dp)
        ) {
            when (tab) {
                0 -> Overview(
                    state = state,
                    actions = actions,
                    query = query,
                    onQuery = { query = it },
                    filter = filter,
                    onFilter = { filter = it },
                    // The overview still lists the categories: tapping
                    // one opens its tab, and the query is cleared so it
                    // cannot leak into the next screen (0.70.1 audit).
                    onCategory = {
                        tab = it.ordinal + 1
                        query = ""
                    }
                )
                1 -> ShapeCategory(state = state, actions = actions, query = query)
                2 -> WorkCategory(state, actions)
                3 -> PageCategory(state, actions)
                4 -> DisplayCategory(state, actions)
                5 -> OrbitCategory(state, actions)
                6 -> HouseCategory(state, actions)
                else -> DataCategory(actions)
            }
        }
    }
}

@Composable
private fun Overview(
    state: MainSettingsState,
    actions: MainSettingsActions,
    query: String,
    onQuery: (String) -> Unit,
    filter: SettingsFilter,
    onFilter: (SettingsFilter) -> Unit,
    onCategory: (MainSettingsCategory) -> Unit
) {
    val arabic = Locale.getDefault().language == "ar"
    // Item 7: page switching is the first thing in settings.
    SettingsSection(
        title = stringResource(R.string.main_settings_quick_pages),
        subtitle = stringResource(R.string.main_settings_scope_app)
    ) {
        state.workspaces.forEachIndexed { index, page ->
            if (index > 0) SettingsDivider()
            val pageShape = MainShapes.resolve(page)
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (page.id == state.selected.id) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                    .clickable(role = Role.RadioButton) {
                        actions.onSelectPage(page.id)
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        page.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        (if (arabic) pageShape.nameAr else pageShape.nameEn) +
                            " · " + stringResource(modeLabelRes(page.mode)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (page.id == state.selected.id) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = stringResource(
                            R.string.main_settings_current
                        ),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_new_page),
            onClick = actions.onNewPage
        )
    }

    Spacer(Modifier.size(16.dp))
    // Search matches text; Filter narrows by kind. Distinct, as
    // everywhere in settings.
    SettingsSearchFilterBarOptions(
        query = query,
        onQueryChange = onQuery,
        filter = filter,
        onFilterChange = onFilter,
        options = listOf(
            SettingsFilter.ALL to R.string.main_settings_filter_all,
            SettingsFilter.BEHAVIOUR to R.string.settings_filter_behaviour,
            SettingsFilter.COLORS to R.string.settings_filter_colors,
            SettingsFilter.CHANGED to R.string.settings_filter_changed
        ),
        allValue = SettingsFilter.ALL
    )

    val categories = MainSettingsCategory.values().filter { candidate ->
        val title = stringResource(candidate.titleRes)
        val body = stringResource(candidate.bodyRes)
        val q = query.trim()
        val matchesQuery = q.isBlank() ||
            title.contains(q, ignoreCase = true) ||
            body.contains(q, ignoreCase = true) ||
            MainShapes.ALL.any {
                it.nameEn.contains(q, ignoreCase = true) ||
                    it.nameAr.contains(q)
            } && candidate == MainSettingsCategory.SHAPE
        val matchesFilter = when (filter) {
            SettingsFilter.ALL -> true
            SettingsFilter.BEHAVIOUR -> candidate in listOf(
                MainSettingsCategory.WORK, MainSettingsCategory.ORBIT,
                MainSettingsCategory.HOUSE, MainSettingsCategory.PAGE
            )
            SettingsFilter.COLORS -> candidate in listOf(
                MainSettingsCategory.SHAPE, MainSettingsCategory.DISPLAY,
                MainSettingsCategory.HOUSE
            )
            SettingsFilter.CHANGED -> candidate in listOf(
                MainSettingsCategory.SHAPE, MainSettingsCategory.DATA
            )
        }
        matchesQuery && matchesFilter
    }
    if (categories.isEmpty()) {
        SettingsNote(stringResource(R.string.main_settings_no_results))
    }
    SettingsSection(
        title = stringResource(R.string.main_settings_title),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        categories.forEachIndexed { index, candidate ->
            if (index > 0) SettingsDivider()
            SettingsNavRow(
                title = stringResource(candidate.titleRes),
                body = stringResource(candidate.bodyRes),
                onClick = { onCategory(candidate) }
            )
        }
    }
}

internal fun modeLabelRes(mode: MainLayoutMode): Int = when (mode) {
    MainLayoutMode.DASHBOARD -> R.string.main_mode_dashboard
    MainLayoutMode.ORBIT -> R.string.main_mode_orbit
    MainLayoutMode.HOUSE -> R.string.main_mode_house
}

@Composable
private fun ShapeCategory(
    state: MainSettingsState,
    actions: MainSettingsActions,
    query: String
) {
    val arabic = Locale.getDefault().language == "ar"
    SettingsNote(stringResource(R.string.main_settings_shape_body))
    MainLayoutMode.values().forEach { mode ->
        val shapes = MainShapes.forMode(mode).filter { shape ->
            query.isBlank() ||
                shape.nameEn.contains(query, ignoreCase = true) ||
                shape.nameAr.contains(query) ||
                shape.descEn.contains(query, ignoreCase = true) ||
                shape.descAr.contains(query)
        }
        if (shapes.isEmpty()) return@forEach
        SettingsSection(
            title = stringResource(modeLabelRes(mode)),
            subtitle = stringResource(R.string.main_settings_scope_page)
        ) {
            shapes.forEachIndexed { index, shape ->
                if (index > 0) SettingsDivider()
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.RadioButton) {
                            actions.onApplyShape(shape)
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = shape.id == state.shape.id,
                        onClick = { actions.onApplyShape(shape) }
                    )
                    Spacer(Modifier.size(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (arabic) {
                                "${shape.nameAr} · ${shape.nameEn}"
                            } else {
                                shape.nameEn
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            if (arabic) shape.descAr else shape.descEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (shape.id == state.shape.id) {
                        Text(
                            stringResource(R.string.main_settings_current),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkCategory(
    state: MainSettingsState,
    actions: MainSettingsActions
) {
    SettingsSection(
        title = stringResource(R.string.main_settings_work_customize),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.main_customize),
            body = stringResource(R.string.main_edit_hint),
            checked = state.editing,
            onCheckedChange = { on ->
                if (on) actions.onStartEditing()
                else actions.onFinishEditing(true)
            }
        )
        if (state.editing) {
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.main_done),
                onClick = { actions.onFinishEditing(true) }
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.cancel),
                onClick = { actions.onFinishEditing(false) }
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.main_add_slot),
                onClick = actions.onAddSlot
            )
        }
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.main_list_twin),
            checked = state.listTwin,
            onCheckedChange = { actions.onToggleListTwin() }
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_settings_add_all_sections),
            body = stringResource(R.string.main_settings_add_all_body),
            onClick = actions.onAddAllSections
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_refresh),
            onClick = actions.onRefresh
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_builder_again),
            onClick = actions.onBuilder
        )
    }
    SettingsNote(stringResource(R.string.main_work_hint))
}

@Composable
private fun PageCategory(
    state: MainSettingsState,
    actions: MainSettingsActions
) {
    SettingsSection(
        title = state.selected.name,
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        SettingsActionRow(
            title = stringResource(R.string.main_page_settings),
            body = stringResource(R.string.main_time_rule_body),
            onClick = actions.onPageSettings
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_duplicate_page),
            onClick = actions.onDuplicatePage
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_delete_page),
            body = stringResource(R.string.main_delete_page_body),
            destructive = true,
            onClick = actions.onDeletePage
        )
    }
}

private val displayKeys = listOf(
    MainSettings.SHOW_LABELS to R.string.main_show_labels,
    MainSettings.SHOW_BADGES to R.string.main_show_badges,
    MainSettings.BADGE_DOT to R.string.main_badge_dot,
    MainSettings.SHAPE_ONLY to R.string.main_shape_only,
    MainSettings.CLOCK_24H to R.string.main_clock_24h,
    MainSettings.PREVIEW_ON_TAP to R.string.main_preview_on_tap
)

@Composable
private fun LevelSwitches(
    values: Map<String, String>,
    keys: List<Pair<String, Int>>,
    onChange: (Map<String, String>) -> Unit
) {
    keys.forEachIndexed { index, (key, label) ->
        if (index > 0) SettingsDivider()
        val resolved = values[key] ?: MainSettings.DEFAULTS[key]
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                SettingsSwitchRow(
                    title = stringResource(label),
                    checked = resolved == "1",
                    onCheckedChange = { on ->
                        onChange(values + (key to if (on) "1" else "0"))
                    }
                )
            }
            if (key in values) {
                Text(
                    stringResource(R.string.main_reset_inherited),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onChange(values - key) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun DisplayCategory(
    state: MainSettingsState,
    actions: MainSettingsActions
) {
    SettingsSection(
        title = stringResource(R.string.main_app_settings),
        subtitle = stringResource(R.string.main_settings_scope_app)
    ) {
        LevelSwitches(state.appSettings, displayKeys, actions.onAppSettings)
    }
    SettingsSection(
        title = stringResource(R.string.main_type_settings),
        subtitle = stringResource(R.string.main_settings_scope_type)
    ) {
        LevelSwitches(state.typeSettings, displayKeys, actions.onTypeSettings)
    }
    SettingsSection(
        title = stringResource(R.string.main_page_level),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        LevelSwitches(
            values = state.selected.config,
            keys = displayKeys.take(3),
            onChange = { changed ->
                displayKeys.take(3).forEach { (key, _) ->
                    if (changed[key] != state.selected.config[key]) {
                        actions.onPageConfig(key, changed[key])
                    }
                }
            }
        )
    }
}

@Composable
private fun OrbitCategory(
    state: MainSettingsState,
    actions: MainSettingsActions
) {
    val config = state.selected.config
    val zoom = OrbitEngine.clampZoom(
        config[MainSettings.ORBIT_ZOOM]?.toDoubleOrNull() ?: 1.0
    )
    SettingsSection(
        title = stringResource(R.string.main_settings_orbit),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        SettingsRow(
            title = stringResource(R.string.main_settings_zoom),
            body = "${(zoom * 100).toInt()}%"
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    actions.onPageConfig(
                        MainSettings.ORBIT_ZOOM,
                        OrbitEngine.stepZoom(zoom, -1).toString()
                    )
                }) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(
                            R.string.main_orbit_zoom_out
                        )
                    )
                }
                IconButton(onClick = {
                    actions.onPageConfig(
                        MainSettings.ORBIT_ZOOM,
                        OrbitEngine.stepZoom(zoom, 1).toString()
                    )
                }) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(
                            R.string.main_orbit_zoom_in
                        )
                    )
                }
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_orbit_reset),
            onClick = {
                actions.onPageConfig(MainSettings.ORBIT_ZOOM, "1")
            }
        )
        SettingsDivider()
        LevelSwitches(
            values = config,
            keys = listOf(
                MainSettings.ORBIT_AUTO_ROTATE to
                    R.string.main_orbit_auto_rotate,
                MainSettings.ORBIT_MOONS to R.string.main_orbit_moons,
                MainSettings.ORBIT_TIMELINE to R.string.main_orbit_timeline,
                MainSettings.ORBIT_CALM to R.string.main_orbit_calm
            ),
            onChange = { changed ->
                listOf(
                    MainSettings.ORBIT_AUTO_ROTATE, MainSettings.ORBIT_MOONS,
                    MainSettings.ORBIT_TIMELINE, MainSettings.ORBIT_CALM
                ).forEach { key ->
                    if (changed[key] != config[key]) {
                        actions.onPageConfig(key, changed[key])
                    }
                }
            }
        )
    }
    SettingsSection(
        title = stringResource(R.string.main_orbit_center),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        val centerId = config[MainSettings.ORBIT_CENTER]
        state.layout.topLevel().forEachIndexed { index, placement ->
            if (index > 0) SettingsDivider()
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.RadioButton) {
                        actions.onPageConfig(
                            MainSettings.ORBIT_CENTER, placement.id
                        )
                    }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(slotIcon(placement), contentDescription = null)
                Spacer(Modifier.size(10.dp))
                Text(
                    rememberSlotTitle(placement, state.layout),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RadioButton(
                    selected = placement.id == centerId,
                    onClick = {
                        actions.onPageConfig(
                            MainSettings.ORBIT_CENTER, placement.id
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun HouseCategory(
    state: MainSettingsState,
    actions: MainSettingsActions
) {
    val config = state.selected.config
    val shape = MainShapes.resolve(state.selected)
    val places = housePlaces(state.layout, shape, emptyMap())
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    SettingsSection(
        title = stringResource(R.string.main_house_dwelling),
        subtitle = stringResource(R.string.main_house_dwelling_body)
    ) {
        Column(Modifier.fillMaxWidth()) {
            MainShapes.ALL.filter { it.mode == MainLayoutMode.HOUSE }
                .chunked(2)
                .forEach { rowShapes ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowShapes.forEach { candidate ->
                            FilterChip(
                                selected = candidate.id == shape.id,
                                onClick = { actions.onApplyShape(candidate) },
                                label = {
                                    Text(
                                        if (Locale.getDefault().language == "ar") {
                                            candidate.nameAr
                                        } else {
                                            candidate.nameEn
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
        }
    }

    SettingsSection(
        title = stringResource(R.string.main_house_places),
        subtitle = stringResource(
            R.string.main_house_places_body,
            places.size,
            com.blife_os.bisto.core.engines.main.HouseCells.capacity(shape.id)
        )
    ) {
        places.forEachIndexed { index, place ->
            if (index > 0) SettingsDivider()
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    Modifier.weight(1f).clickable {
                        renaming = place.key
                        renameText = place.name
                    }
                ) {
                    Text(
                        place.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (place.cell >= 0) {
                            stringResource(R.string.main_house_place_in_shape)
                        } else {
                            stringResource(R.string.main_house_below_fold)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { actions.onMovePlace(place.key, -1) }) {
                    Icon(
                        Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.main_house_move_up)
                    )
                }
                IconButton(onClick = { actions.onMovePlace(place.key, 1) }) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.main_house_move_down)
                    )
                }
                IconButton(onClick = { actions.onDeletePlace(place.key) }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.main_house_remove)
                    )
                }
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_house_add_place),
            onClick = actions.onAddPlace
        )
    }

    SettingsSection(
        title = stringResource(R.string.main_house_look),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.main_house_shell),
            body = stringResource(R.string.main_house_shell_hint),
            checked = config[MainSettings.HOUSE_SHELL] != "0",
            onCheckedChange = { on ->
                actions.onPageConfig(
                    MainSettings.HOUSE_SHELL, if (on) "1" else "0"
                )
            }
        )
        SettingsDivider()
        SettingsLabelledContent(
            title = stringResource(R.string.main_room_lamp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "auto" to R.string.main_room_auto,
                    "on" to R.string.main_room_on,
                    "off" to R.string.main_room_off
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = (config[MainSettings.ROOM_LAMP]
                            ?: "auto") == value,
                        onClick = {
                            actions.onPageConfig(MainSettings.ROOM_LAMP, value)
                        },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_room_search),
            onClick = actions.onRoomSearch
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_room_tidy),
            onClick = actions.onRoomTidy
        )
        if (state.groupingAvailable) {
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.main_settings_room_grouping),
                body = stringResource(R.string.main_room_grouping_hint, 12),
                onClick = actions.onRoomGrouping
            )
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_settings_reset_positions),
            body = stringResource(R.string.main_settings_reset_positions_body),
            onClick = actions.onResetRoomPositions
        )
    }

    if (renaming != null) {
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.main_house_rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val key = renaming
                    val name = renameText.trim()
                    renaming = null
                    if (key != null && name.isNotEmpty()) {
                        actions.onRenamePlace(key, name)
                    }
                }) { Text(stringResource(R.string.main_house_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun DataCategory(actions: MainSettingsActions) {
    SettingsSection(
        title = stringResource(R.string.main_settings_data),
        subtitle = stringResource(R.string.main_settings_scope_page)
    ) {
        SettingsActionRow(
            title = stringResource(R.string.main_undo_layout),
            onClick = actions.onUndo
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_history),
            onClick = actions.onHistory
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_export_layout),
            onClick = actions.onExport
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.main_import_layout),
            onClick = actions.onImport
        )
    }
    SettingsCardGroup {
        SettingsNote(stringResource(R.string.main_settings_data_body))
    }
}
