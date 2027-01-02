package com.blife_os.bisto.ui.settings

import kotlinx.coroutines.launch
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.core.ThemeResolution
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.SettingsCardGroup
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNavRow
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BlifeApplication
    private val prefs = app.preferences

    val features = prefs.features
    val theme = prefs.theme
    val preview = app.themePreview
    val look = prefs.look
    val savedLooks = prefs.savedLooks
    val profileDisplay = prefs.profileDisplay

    fun toggle(feature: Feature, on: Boolean) = prefs.set(feature, on)

    fun setLook(next: com.blife_os.bisto.core.Look) = prefs.setLook(next)

    fun saveLook(next: com.blife_os.bisto.core.Look) = prefs.saveLook(next)

    fun deleteLook(name: String) = prefs.deleteLook(name)

    fun updateProfileDisplay(block: (Preferences.ProfileDisplay) -> Preferences.ProfileDisplay) =
        prefs.updateProfileDisplay(block)

    fun updateTheme(block: (Preferences.ThemeSettings) -> Preferences.ThemeSettings) = prefs.updateTheme(block)

    fun preview(resolution: ThemeResolution) { app.themePreview.value = resolution }

    fun clearPreview() { app.themePreview.value = null }

    // Version history (Phase 8)
    val historySettings = prefs.historySettings

    private val _historyUsage =
        kotlinx.coroutines.flow.MutableStateFlow<com.blife_os.bisto.data.history.HistoryRepository.Usage?>(null)
    val historyUsage: kotlinx.coroutines.flow.StateFlow<com.blife_os.bisto.data.history.HistoryRepository.Usage?> =
        _historyUsage

    fun updateHistorySettings(
        block: (com.blife_os.bisto.core.HistoryCore.Policy) ->
        com.blife_os.bisto.core.HistoryCore.Policy
    ) = prefs.updateHistorySettings(block)

    fun refreshHistoryUsage() {
        viewModelScope.launch {
            _historyUsage.value = runCatching { app.historyRepository.usage() }.getOrNull()
        }
    }

    fun previewHistoryCleanup(
        onPlan: (com.blife_os.bisto.core.HistoryCore.CleanupPlan) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                app.historyRepository.cleanupPreview(prefs.historySettings.value)
            }.getOrNull()?.let(onPlan)
        }
    }

    fun runHistoryCleanup(onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val plan = runCatching {
                app.historyRepository.cleanup(prefs.historySettings.value)
            }.getOrNull()
            refreshHistoryUsage()
            onDone(
                plan?.let {
                    val freed = when {
                        it.freedBytes >= 1024 * 1024 ->
                            app.getString(R.string.history_mb, (it.freedBytes / (1024 * 1024)).toInt().coerceAtLeast(1))
                        it.freedBytes >= 1024 ->
                            app.getString(R.string.history_kb, (it.freedBytes / 1024).toInt().coerceAtLeast(1))
                        else -> app.getString(R.string.history_bytes, it.freedBytes.toInt())
                    }
                    app.getString(
                        R.string.history_cleanup_done, it.deleteVersionIds.size, freed
                    )
                }
            )
        }
    }
}

private data class FeatureCopy(val feature: Feature, val title: Int, val body: Int)

/** Where the settings are, one page at a time instead of everything stacked on one screen. */
private enum class SettingsRoute { HUB, APPEARANCE, THEMES, PEOPLE, FEATURES, HISTORY, SHORTCUTS, CRASH, COLORS, NAVIGATION, PROFILES, DESIGN, SURFACES }

/**
 * Settings is a list of sections, and each section opens on its own page. Nothing here is a pile
 * of unrelated switches: appearance is appearance, features are features, and the page's own
 * colours and buttons are not here at all - they live behind the gear inside the Notes and Ideas
 * tabs, where he writes.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    startAtNavigation: Boolean = false,
    viewModel: SettingsViewModel = viewModel()
) {
    var route by remember {
        mutableStateOf(if (startAtNavigation) SettingsRoute.NAVIGATION else SettingsRoute.HUB)
    }
    val backToHub = { route = SettingsRoute.HUB }

    when (route) {
        SettingsRoute.HUB -> SettingsHub(
            onBack = onBack,
            onAppearance = { route = SettingsRoute.APPEARANCE },
            onThemes = { route = SettingsRoute.THEMES },
            onPeople = { route = SettingsRoute.PEOPLE },
            onFeatures = { route = SettingsRoute.FEATURES },
            onHistory = { route = SettingsRoute.HISTORY },
            onShortcuts = { route = SettingsRoute.SHORTCUTS },
            onCrash = { route = SettingsRoute.CRASH },
            onColors = { route = SettingsRoute.COLORS },
            onNavigation = { route = SettingsRoute.NAVIGATION },
            onProfiles = { route = SettingsRoute.PROFILES },
            onDesign = { route = SettingsRoute.DESIGN },
            onSurfaces = { route = SettingsRoute.SURFACES }
        )
        // Looks is its own full screen now, opened from settings: the saved looks first, then the
        // editor for the one he is working on.
        SettingsRoute.APPEARANCE -> com.blife_os.bisto.ui.theme.LooksScreen(
            viewModel = viewModel,
            onBack = backToHub
        )
        SettingsRoute.PEOPLE -> SectionScreen(
            title = R.string.settings_hub_people_title,
            body = R.string.settings_hub_people_body,
            onBack = backToHub
        ) {
            PeopleSection(viewModel = viewModel)
        }
        // Themes as the design draws it: identity cards, Customize, and the schedule he already
        // had as Periods.
        SettingsRoute.THEMES -> {
            val themeSettings by viewModel.theme.collectAsStateWithLifecycle()
            val previewing by viewModel.preview.collectAsStateWithLifecycle()
            com.blife_os.bisto.ui.theme.ThemesIdentityScreen(
                viewModel = viewModel,
                onBack = backToHub,
                periodsContent = {
                    ThemeSettingsSection(
                        settings = themeSettings,
                        previewing = previewing,
                        onUpdate = { block -> viewModel.updateTheme(block) },
                        onPreview = { resolution -> viewModel.preview(resolution) },
                        onClearPreview = { viewModel.clearPreview() }
                    )
                }
            )
        }
        SettingsRoute.FEATURES -> FeaturesScreen(viewModel = viewModel, onBack = backToHub)
        SettingsRoute.HISTORY -> SectionScreen(
            title = R.string.history_settings_title,
            body = R.string.history_settings_sub,
            onBack = backToHub
        ) {
            VersionHistorySection(viewModel = viewModel)
        }
        SettingsRoute.SHORTCUTS -> ShortcutsScreen(onBack = backToHub)
        SettingsRoute.CRASH -> CrashScreen(onBack = backToHub)
        SettingsRoute.NAVIGATION -> SectionScreen(
            title = R.string.nav_settings_title,
            body = R.string.nav_settings_body,
            onBack = backToHub
        ) {
            com.blife_os.bisto.ui.shell.NavigationSettingsSection()
        }
        SettingsRoute.PROFILES -> SectionScreen(
            title = R.string.profiles_title,
            body = R.string.profiles_body,
            onBack = backToHub
        ) {
            ProfilesSection()
        }
        SettingsRoute.COLORS -> SectionScreen(
            title = R.string.smart_colors_title,
            body = R.string.smart_colors_body,
            onBack = backToHub
        ) {
            SmartColorsSection()
        }
        SettingsRoute.DESIGN -> SectionScreen(
            title = R.string.design_title,
            body = R.string.design_body,
            onBack = backToHub
        ) {
            DesignSection()
        }
        SettingsRoute.SURFACES -> SectionScreen(
            title = R.string.surfaces_title,
            body = R.string.surfaces_body,
            onBack = backToHub
        ) {
            SurfacesSection()
        }
    }
}

@Composable
private fun SettingsHub(
    onBack: () -> Unit,
    onAppearance: () -> Unit,
    onThemes: () -> Unit,
    onPeople: () -> Unit,
    onFeatures: () -> Unit,
    onHistory: () -> Unit,
    onShortcuts: () -> Unit,
    onCrash: () -> Unit,
    onColors: () -> Unit,
    onNavigation: () -> Unit,
    onProfiles: () -> Unit,
    onDesign: () -> Unit,
    onSurfaces: () -> Unit
) {
    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp
            )
        ) {
            item {
                Spacer(Modifier.size(8.dp))
                SettingsNote(stringResource(R.string.settings_scope_app_wide))
                Spacer(Modifier.size(8.dp))
                SettingsCardGroup {
                    SettingsNavRow(
                        title = stringResource(R.string.settings_hub_look_title),
                        body = stringResource(R.string.settings_hub_look_body),
                        onClick = onAppearance
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.settings_hub_themes_title),
                        body = stringResource(R.string.settings_hub_themes_body),
                        onClick = onThemes
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.settings_hub_people_title),
                        body = stringResource(R.string.settings_hub_people_body),
                        onClick = onPeople
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.settings_hub_features_title),
                        body = stringResource(R.string.settings_hub_features_body),
                        onClick = onFeatures
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.history_settings_title),
                        body = stringResource(R.string.history_settings_sub),
                        onClick = onHistory
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.settings_hub_shortcuts_title),
                        body = stringResource(R.string.settings_hub_shortcuts_body),
                        onClick = onShortcuts
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.smart_colors_title),
                        body = stringResource(R.string.smart_colors_body),
                        onClick = onColors
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.nav_settings_title),
                        body = stringResource(R.string.nav_settings_body),
                        onClick = onNavigation
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.profiles_title),
                        body = stringResource(R.string.profiles_body),
                        onClick = onProfiles
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.design_title),
                        body = stringResource(R.string.design_body),
                        onClick = onDesign
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.surfaces_title),
                        body = stringResource(R.string.surfaces_body),
                        onClick = onSurfaces
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = stringResource(R.string.settings_hub_crash_title),
                        body = stringResource(R.string.settings_hub_crash_body),
                        onClick = onCrash
                    )
                }
                SettingsNote(stringResource(R.string.settings_where_tabs))
            }
        }
    }
}


@Composable
private fun SectionScreen(
    title: Int,
    body: Int,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(title),
                subtitle = stringResource(body),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)
        ) { content() }
    }
}

@Composable
private fun FeaturesScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.features.collectAsStateWithLifecycle()
    val rows = listOf(
        FeatureCopy(Feature.QUICK_CAPTURE, R.string.feature_quick_capture_title, R.string.feature_quick_capture_body),
        FeatureCopy(Feature.ONE_THING, R.string.feature_one_thing_title, R.string.feature_one_thing_body),
        FeatureCopy(Feature.SMART_SEARCH, R.string.feature_smart_search_title, R.string.feature_smart_search_body),
        FeatureCopy(Feature.DAY_COPY, R.string.feature_day_copy_title, R.string.feature_day_copy_body),
        FeatureCopy(Feature.SHEET_EXAM_AVERAGE, R.string.feature_sheet_exam_average_title, R.string.feature_sheet_exam_average_body),
        FeatureCopy(Feature.SHEET_BER_TOP, R.string.feature_sheet_ber_top_title, R.string.feature_sheet_ber_top_body)
    )
    SectionScreen(
        title = R.string.settings_hub_features_title,
        body = R.string.settings_hub_features_body,
        onBack = onBack
    ) {
        SettingsNote(stringResource(R.string.settings_note))
        SettingsSection(title = stringResource(R.string.settings_hub_features_title)) {
            rows.forEachIndexed { index, row ->
                if (index > 0) SettingsDivider()
                SettingsSwitchRow(
                    title = stringResource(row.title),
                    body = stringResource(row.body),
                    checked = state[row.feature] ?: row.feature.defaultOn,
                    onCheckedChange = { viewModel.toggle(row.feature, it) }
                )
            }
        }
    }
}

@Composable
private fun ShortcutsScreen(onBack: () -> Unit) {
    SectionScreen(
        title = R.string.settings_hub_shortcuts_title,
        body = R.string.settings_hub_shortcuts_body,
        onBack = onBack
    ) {
        SettingsSection(title = stringResource(R.string.settings_hub_shortcuts_title)) {
        ShortcutRow("1.  ", stringResource(R.string.shortcut_number))
        ShortcutRow("3.  ", stringResource(R.string.shortcut_number_start))
        ShortcutRow("I.  ", stringResource(R.string.shortcut_roman))
        ShortcutRow("\u2022  ", stringResource(R.string.shortcut_dot))
        ShortcutRow("\u00B0  ", stringResource(R.string.shortcut_ring))
        ShortcutRow("\u066D  ", stringResource(R.string.shortcut_star))
        ShortcutRow(stringResource(R.string.shortcut_enter_key), stringResource(R.string.shortcut_enter))
        ShortcutRow(stringResource(R.string.shortcut_enter_twice_key), stringResource(R.string.shortcut_enter_twice))
        ShortcutRow("---", stringResource(R.string.shortcut_divider))
        }
        SettingsNote(stringResource(R.string.settings_where_tabs))
    }
}

@Composable
private fun CrashScreen(onBack: () -> Unit) {
    SectionScreen(
        title = R.string.settings_hub_crash_title,
        body = R.string.settings_hub_crash_body,
        onBack = onBack
    ) {
        SettingsSection(title = stringResource(R.string.crash_title)) {
            CrashLogCard()
        }
    }
}


@Composable
private fun ShortcutRow(key: String, meaning: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(70.dp)
        )
        Text(
            text = meaning,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * The last crash, if there was one: what it was, which build, and a button that hands it over so it
 * can be read instead of guessed at.
 */
@Composable
private fun CrashLogCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var log by remember { mutableStateOf(com.blife_os.bisto.core.CrashLog.read(context)) }
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            text = stringResource(R.string.crash_title),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = if (log == null) stringResource(R.string.crash_none) else stringResource(R.string.crash_found),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
        if (log != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.crash_hide else R.string.crash_show))
                }
                TextButton(onClick = {
                    val text = log ?: return@TextButton
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "Blife crash log")
                        putExtra(android.content.Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(android.content.Intent.createChooser(send, null))
                }) { Text(stringResource(R.string.crash_send)) }
                TextButton(onClick = {
                    com.blife_os.bisto.core.CrashLog.clear(context)
                    log = null
                    expanded = false
                }) { Text(stringResource(R.string.crash_clear), color = MaterialTheme.colorScheme.error) }
            }
            if (expanded) {
                Text(
                    text = log.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}
