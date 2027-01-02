package com.blife_os.bisto.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.blife_os.bisto.core.AccentChoice
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetCorner
import com.blife_os.bisto.core.ThemeMode
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.EditorToolbarModel
import com.blife_os.bisto.core.PageStyleCodec
import com.blife_os.bisto.core.ThemeSchedule
import com.blife_os.bisto.core.ThemeSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * The only settings store in the app. Every 0.9.0 idea reads its switch from here, and a switch
 * that is off must leave the app exactly as 0.8.0 left it. The theme schedule lives here too:
 * preferences belong in preferences, not in a new table.
 */
class Preferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("blife_settings", Context.MODE_PRIVATE)

    /**
     * Numeric reads that tolerate a wrong-typed stored value. A settings
     * backup file carries plain JSON numbers, so an integral Float (font
     * size 16, line spacing 2.0) can come back stored as Int/Long; reading
     * it with getFloat would throw on every launch. Any Number is accepted
     * and converted, so such an install self-heals instead of crash-looping.
     */
    private fun floatPref(key: String, default: Float): Float =
        (prefs.all[key] as? Number)?.toFloat() ?: default

    private fun intPref(key: String, default: Int): Int =
        (prefs.all[key] as? Number)?.toInt() ?: default

    private val _features = MutableStateFlow(readFeatures())
    val features: StateFlow<Map<Feature, Boolean>> = _features.asStateFlow()

    /**
     * Shell navigation arrangement (G2): slots around Main, More, side.
     * Stored as one encoded string; rides whole-store backup like every
     * other key, and refreshAll re-reads it after a restore.
     */
    private val _navConfig = MutableStateFlow(
        com.blife_os.bisto.core.engines.navigation.NavigationConfig.decode(
            prefs.getString(KEY_NAV_CONFIG, null)
        )
    )
    val navConfig: StateFlow<com.blife_os.bisto.core.engines.navigation.NavigationConfig> =
        _navConfig.asStateFlow()

    /**
     * Settings profiles (G4/G10): named snapshots of app/section-level
     * values. Stored as one encoded string; rides whole-store backup.
     * Applying writes only profile-eligible keys (see SettingsProfiles)
     * and re-reads every flow — page/item overrides are never touched.
     */
    private val _settingsProfiles = MutableStateFlow(
        com.blife_os.bisto.core.engines.settings.SettingsProfile.decodeAll(
            prefs.getString(KEY_SETTINGS_PROFILES, null)
        )
    )
    val settingsProfiles:
        StateFlow<List<com.blife_os.bisto.core.engines.settings.SettingsProfile>> =
        _settingsProfiles.asStateFlow()

    fun saveSettingsProfile(
        profile: com.blife_os.bisto.core.engines.settings.SettingsProfile
    ) {
        val next = _settingsProfiles.value.filter { it.id != profile.id } + profile
        prefs.edit().putString(
            KEY_SETTINGS_PROFILES,
            com.blife_os.bisto.core.engines.settings.SettingsProfile.encodeAll(next)
        ).apply()
        _settingsProfiles.value = next
    }

    fun deleteSettingsProfile(id: String) {
        val next = _settingsProfiles.value.filter { it.id != id }
        prefs.edit().putString(
            KEY_SETTINGS_PROFILES,
            com.blife_os.bisto.core.engines.settings.SettingsProfile.encodeAll(next)
        ).apply()
        _settingsProfiles.value = next
    }

    /**
     * Merges values into the store (null removes a key) and re-reads
     * every flow. Unlike importAll this never clears other keys, so a
     * profile apply cannot lose settings it does not mention.
     */
    fun applySettingsPartial(values: Map<String, Any?>) {
        val editor = prefs.edit()
        values.forEach { (key, value) ->
            when (value) {
                null -> editor.remove(key)
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Double -> editor.putFloat(key, value.toFloat())
                is Set<*> -> editor.putStringSet(
                    key, value.filterIsInstance<String>().toSet()
                )
                else -> Unit
            }
        }
        check(editor.commit()) { "applying settings failed" }
        refreshAll()
    }

    fun setNavConfig(
        config: com.blife_os.bisto.core.engines.navigation.NavigationConfig
    ) {
        prefs.edit().putString(KEY_NAV_CONFIG, config.encode()).apply()
        _navConfig.value = config
    }

    /**
     * Main return state (G5/G6): selected page, scroll, builder flag
     * and app/type-level Main settings. One encoded string, rides
     * whole-store backup, re-read by refreshAll after a restore —
     * same pattern as navConfig.
     */
    private val _mainState = MutableStateFlow(
        com.blife_os.bisto.core.engines.main.MainReturnState.decode(
            prefs.getString(KEY_MAIN_STATE, null)
        )
    )
    val mainState:
        StateFlow<com.blife_os.bisto.core.engines.main.MainReturnState> =
        _mainState.asStateFlow()

    fun setMainState(
        state: com.blife_os.bisto.core.engines.main.MainReturnState
    ) {
        prefs.edit().putString(KEY_MAIN_STATE, state.encode()).apply()
        _mainState.value = state
    }

    private val _oneThing = MutableStateFlow(readOneThing())
    val oneThing: StateFlow<PinnedTask?> = _oneThing.asStateFlow()

    private val _theme = MutableStateFlow(readTheme())
    val theme: StateFlow<ThemeSettings> = _theme.asStateFlow()

    private val _profile = MutableStateFlow(readProfile())
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    private val _profileDisplay = MutableStateFlow(
        ProfileDisplay(
            showDate = prefs.getBoolean(KEY_PROFILE_SHOW_DATE, true),
            showHijri = prefs.getBoolean(KEY_PROFILE_SHOW_HIJRI, true),
            showBirthday = prefs.getBoolean(KEY_PROFILE_SHOW_BIRTHDAY, true)
        )
    )
    val profileDisplay: StateFlow<ProfileDisplay> = _profileDisplay.asStateFlow()

    private val _look = MutableStateFlow(
        com.blife_os.bisto.core.Looks.decode(prefs.getString(KEY_LOOK, null))
    )
    /** The look the app is painted with right now. */
    val look: StateFlow<com.blife_os.bisto.core.Look> = _look.asStateFlow()

    private val _looks = MutableStateFlow(
        com.blife_os.bisto.core.Looks.decodeSaved(prefs.getString(KEY_LOOKS, null))
    )
    /** The looks he saved himself, by name. */
    val savedLooks: StateFlow<List<com.blife_os.bisto.core.Look>> = _looks.asStateFlow()

    /**
     * Clock section settings (G11, SECTION level): defaults for new
     * alarms/timers. Individual keys so the settings inventory,
     * profiles and whole-store backup each see them; per-alarm fields
     * (ITEM level) override and are never rewritten by a default
     * change. Re-read by refreshAll after a restore.
     */
    private val _clockSettings = MutableStateFlow(readClockSettings())
    val clockSettings:
        StateFlow<com.blife_os.bisto.core.engines.clock.ClockSettings> =
        _clockSettings.asStateFlow()

    private fun readClockSettings():
        com.blife_os.bisto.core.engines.clock.ClockSettings {
        val defaults = com.blife_os.bisto.core.engines.clock.ClockSettings()
        return com.blife_os.bisto.core.engines.clock.ClockSettings(
            snoozeMinutes = intPref(KEY_CLOCK_SNOOZE_MINUTES, defaults.snoozeMinutes),
            snoozeMax = intPref(KEY_CLOCK_SNOOZE_MAX, defaults.snoozeMax),
            gentleWake = prefs.getBoolean(KEY_CLOCK_GENTLE_WAKE, defaults.gentleWake),
            gentleRampSeconds = intPref(
                KEY_CLOCK_GENTLE_RAMP, defaults.gentleRampSeconds
            ),
            vibrate = prefs.getBoolean(KEY_CLOCK_VIBRATE, defaults.vibrate),
            defaultTargetKind = prefs.getString(KEY_CLOCK_DEFAULT_TARGET, "")
                .orEmpty(),
            use24Hour = prefs.getBoolean(KEY_CLOCK_24H, defaults.use24Hour),
            showNextAlarm = prefs.getBoolean(
                KEY_CLOCK_SHOW_NEXT, defaults.showNextAlarm
            ),
            alarmSound = prefs.getString(KEY_CLOCK_SOUND, defaults.alarmSound)
                .orEmpty().ifBlank { defaults.alarmSound }
        ).clamped()
    }

    fun setClockSettings(
        settings: com.blife_os.bisto.core.engines.clock.ClockSettings
    ) {
        val fixed = settings.clamped()
        prefs.edit()
            .putInt(KEY_CLOCK_SNOOZE_MINUTES, fixed.snoozeMinutes)
            .putInt(KEY_CLOCK_SNOOZE_MAX, fixed.snoozeMax)
            .putBoolean(KEY_CLOCK_GENTLE_WAKE, fixed.gentleWake)
            .putInt(KEY_CLOCK_GENTLE_RAMP, fixed.gentleRampSeconds)
            .putBoolean(KEY_CLOCK_VIBRATE, fixed.vibrate)
            .putString(KEY_CLOCK_DEFAULT_TARGET, fixed.defaultTargetKind)
            .putBoolean(KEY_CLOCK_24H, fixed.use24Hour)
            .putBoolean(KEY_CLOCK_SHOW_NEXT, fixed.showNextAlarm)
            .putString(KEY_CLOCK_SOUND, fixed.alarmSound)
            .apply()
        _clockSettings.value = fixed
    }

    /**
     * User colour rules (G12): role -> hex, one encoded string.
     * Applied over every theme mode by ui/theme; empty = the shipped
     * palette exactly. Rides whole-store backup; refreshAll re-reads.
     */
    private val _colorRoleRules = MutableStateFlow(
        com.blife_os.bisto.core.engines.design.ColorRoleRules.decode(
            prefs.getString(KEY_COLOR_ROLE_RULES, null)
        )
    )
    val colorRoleRules:
        StateFlow<Map<com.blife_os.bisto.core.engines.design.ColorRole, String>> =
        _colorRoleRules.asStateFlow()

    fun setColorRoleRule(
        role: com.blife_os.bisto.core.engines.design.ColorRole,
        hex: String?
    ) {
        val next = _colorRoleRules.value.toMutableMap()
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        if (clean == null) next.remove(role) else next[role] = clean
        prefs.edit().putString(
            KEY_COLOR_ROLE_RULES,
            com.blife_os.bisto.core.engines.design.ColorRoleRules.encode(next)
        ).apply()
        _colorRoleRules.value = next
    }

    fun clearColorRoleRules() {
        prefs.edit().remove(KEY_COLOR_ROLE_RULES).apply()
        _colorRoleRules.value = emptyMap()
    }

    /**
     * H10 time inside the app (G12): recording switch, summary
     * switch, and the per-day log. Turning recording off stops new
     * sessions; the log stays until cleared here.
     */
    private val _appTimeSettings = MutableStateFlow(readAppTimeSettings())
    val appTimeSettings:
        StateFlow<com.blife_os.bisto.core.engines.design.AppTimeSettings> =
        _appTimeSettings.asStateFlow()

    private fun readAppTimeSettings() =
        com.blife_os.bisto.core.engines.design.AppTimeSettings(
            recordingEnabled = prefs.getBoolean(KEY_APP_TIME_RECORDING, true),
            showInSummary = prefs.getBoolean(KEY_APP_TIME_SUMMARY, true)
        )

    fun setAppTimeSettings(
        settings: com.blife_os.bisto.core.engines.design.AppTimeSettings
    ) {
        prefs.edit()
            .putBoolean(KEY_APP_TIME_RECORDING, settings.recordingEnabled)
            .putBoolean(KEY_APP_TIME_SUMMARY, settings.showInSummary)
            .apply()
        _appTimeSettings.value = settings
    }

    private val _appTimeLog = MutableStateFlow(
        com.blife_os.bisto.core.engines.design.AppTimeLog.decode(
            prefs.getString(KEY_APP_TIME_LOG, null)
        )
    )
    val appTimeLog: StateFlow<Map<LocalDate, Long>> = _appTimeLog.asStateFlow()

    /** One foreground session, measured by MainActivity. No-op when off. */
    fun recordAppTimeSession(day: LocalDate, sessionSeconds: Long) {
        if (!_appTimeSettings.value.recordingEnabled) return
        val next = com.blife_os.bisto.core.engines.design.AppTimeLog.record(
            _appTimeLog.value, day, sessionSeconds
        )
        if (next == _appTimeLog.value) return
        prefs.edit().putString(
            KEY_APP_TIME_LOG,
            com.blife_os.bisto.core.engines.design.AppTimeLog.encode(next)
        ).apply()
        _appTimeLog.value = next
    }

    fun clearAppTimeLog() {
        prefs.edit().remove(KEY_APP_TIME_LOG).apply()
        _appTimeLog.value = emptyMap()
    }

    /**
     * External surfaces (G13): widgets, share target, dynamic
     * shortcuts, lock-screen glance. Each switch really disables its
     * surface (component state / shortcut removal / notification
     * cancel / widget content), it does not just hide a setting.
     */
    private val _surfaceSettings = MutableStateFlow(readSurfaceSettings())
    val surfaceSettings:
        StateFlow<com.blife_os.bisto.core.engines.external.SurfaceSettings> =
        _surfaceSettings.asStateFlow()

    private fun readSurfaceSettings() =
        com.blife_os.bisto.core.engines.external.SurfaceSettings(
            widgetsEnabled = prefs.getBoolean(KEY_SURFACE_WIDGETS, true),
            shareTargetEnabled = prefs.getBoolean(KEY_SURFACE_SHARE, true),
            dynamicShortcutsEnabled =
                prefs.getBoolean(KEY_SURFACE_SHORTCUTS, true),
            lockGlanceEnabled = prefs.getBoolean(KEY_SURFACE_GLANCE, false),
            shortcutSectionIds =
                com.blife_os.bisto.core.engines.external.ShortcutSelection
                    .decode(prefs.getString(KEY_SHORTCUT_SECTIONS, null))
        )

    fun setSurfaceSettings(
        settings: com.blife_os.bisto.core.engines.external.SurfaceSettings
    ) {
        prefs.edit()
            .putBoolean(KEY_SURFACE_WIDGETS, settings.widgetsEnabled)
            .putBoolean(KEY_SURFACE_SHARE, settings.shareTargetEnabled)
            .putBoolean(KEY_SURFACE_SHORTCUTS, settings.dynamicShortcutsEnabled)
            .putBoolean(KEY_SURFACE_GLANCE, settings.lockGlanceEnabled)
            .putString(
                KEY_SHORTCUT_SECTIONS,
                com.blife_os.bisto.core.engines.external.ShortcutSelection
                    .encode(settings.shortcutSectionIds)
            )
            .apply()
        _surfaceSettings.value = settings
    }

    private val _pet = MutableStateFlow(readPet())
    val pet: StateFlow<PetChoice> = _pet.asStateFlow()

    private val _petCorner = MutableStateFlow(readPetCorner())
    val petCorner: StateFlow<PetCorner> = _petCorner.asStateFlow()

    private val _notesBar = MutableStateFlow(
        EditorToolbarModel.decode(prefs.getString(KEY_NOTES_BAR, null), EditorToolbarModel.notesDefault)
    )
    val notesBar: StateFlow<List<EditorAction>> = _notesBar.asStateFlow()

    private val _ideasBar = MutableStateFlow(
        EditorToolbarModel.decode(prefs.getString(KEY_IDEAS_BAR, null), EditorToolbarModel.ideasDefault)
    )
    val ideasBar: StateFlow<List<EditorAction>> = _ideasBar.asStateFlow()

    /** The defaults every new page starts from, plus how the pages turn. */
    // ---------- sheet themes ----------
    //
    // Themes belong to Sheets, not to the app: they are saved here by name, and a new table is
    // built with the default one unless he picks another.

    private val _sheetThemes = MutableStateFlow(
        com.blife_os.bisto.core.SheetThemes.savedThemes(prefs.getString(KEY_SHEET_THEMES, null))
    )
    val sheetThemes: StateFlow<List<com.blife_os.bisto.core.SheetTheme>> = _sheetThemes.asStateFlow()

    private val _sheetTheme = MutableStateFlow(
        com.blife_os.bisto.core.SheetThemes.decode(prefs.getString(KEY_SHEET_THEME, null))
    )
    /** The theme a new table is built with. */
    val sheetTheme: StateFlow<com.blife_os.bisto.core.SheetTheme> = _sheetTheme.asStateFlow()

    fun setSheetTheme(theme: com.blife_os.bisto.core.SheetTheme) {
        prefs.edit().putString(KEY_SHEET_THEME, com.blife_os.bisto.core.SheetThemes.encode(theme)).apply()
        _sheetTheme.value = theme
    }

    fun saveSheetTheme(theme: com.blife_os.bisto.core.SheetTheme) {
        val next = com.blife_os.bisto.core.SheetThemes.withSaved(_sheetThemes.value, theme)
        prefs.edit().putString(KEY_SHEET_THEMES, com.blife_os.bisto.core.SheetThemes.encodeSaved(next)).apply()
        _sheetThemes.value = next
    }

    fun deleteSheetTheme(name: String) {
        val next = com.blife_os.bisto.core.SheetThemes.without(_sheetThemes.value, name)
        prefs.edit().putString(KEY_SHEET_THEMES, com.blife_os.bisto.core.SheetThemes.encodeSaved(next)).apply()
        _sheetThemes.value = next
    }

    // Three levels of page settings (Phase 2): global behaviour (swipe on/off here, direction
    // in pageDefaults.nav), the default page look (pageDefaults), and per-page overrides on
    // note_pages. The old per-tab PageStyle look is folded into the default look once, below.
    init {
        migrateLegacyPageStyle()
        migrateSharedSectionSettings()
    }

    private val _pageSwipeEnabled = MutableStateFlow(prefs.getBoolean(KEY_PAGE_SWIPE, true))

    /**
     * Global Notes/Ideas behaviour: whether swiping turns the page. On by default, which is
     * how the app behaved before the switch existed; direction stays in pageDefaults.nav.
     */
    val pageSwipeEnabled: StateFlow<Boolean> = _pageSwipeEnabled.asStateFlow()

    fun setPageSwipeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAGE_SWIPE, enabled).apply()
        _pageSwipeEnabled.value = enabled
    }

    private val _ideasPageSwipeEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_IDEAS_PAGE_SWIPE, true))
    val ideasPageSwipeEnabled: StateFlow<Boolean> =
        _ideasPageSwipeEnabled.asStateFlow()

    fun setIdeasPageSwipeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IDEAS_PAGE_SWIPE, enabled).apply()
        _ideasPageSwipeEnabled.value = enabled
    }

    // Notes/Ideas-wide editor settings (Step 6 full-screen settings). Defaults are exactly
    // how the editor behaved before these existed: 18dp margin, 1.5 line spacing, the
    // regular toolbar height, page-turn animation on (still scaled by the system animator
    // setting, so animations-off stays instant). Stored values are snapped to the offered
    // choices by core NotesSettings, so a restored backup can never break layout.
    private val _pageMarginDp = MutableStateFlow(
        com.blife_os.bisto.core.NotesSettings.clampMarginDp(
            intPref(KEY_PAGE_MARGIN, com.blife_os.bisto.core.NotesSettings.DEFAULT_MARGIN_DP)
        )
    )
    val pageMarginDp: StateFlow<Int> = _pageMarginDp.asStateFlow()

    fun setPageMarginDp(dp: Int) {
        val fixed = com.blife_os.bisto.core.NotesSettings.clampMarginDp(dp)
        prefs.edit().putInt(KEY_PAGE_MARGIN, fixed).apply()
        _pageMarginDp.value = fixed
    }

    private val _ideasPageMarginDp = MutableStateFlow(
        com.blife_os.bisto.core.NotesSettings.clampMarginDp(
            intPref(
                KEY_IDEAS_PAGE_MARGIN,
                com.blife_os.bisto.core.NotesSettings.DEFAULT_MARGIN_DP
            )
        )
    )
    val ideasPageMarginDp: StateFlow<Int> = _ideasPageMarginDp.asStateFlow()

    fun setIdeasPageMarginDp(dp: Int) {
        val fixed = com.blife_os.bisto.core.NotesSettings.clampMarginDp(dp)
        prefs.edit().putInt(KEY_IDEAS_PAGE_MARGIN, fixed).apply()
        _ideasPageMarginDp.value = fixed
    }

    private val _lineSpacing = MutableStateFlow(
        com.blife_os.bisto.core.NotesSettings.clampLineSpacing(
            floatPref(
                KEY_LINE_SPACING, com.blife_os.bisto.core.NotesSettings.DEFAULT_LINE_SPACING
            )
        )
    )
    val lineSpacing: StateFlow<Float> = _lineSpacing.asStateFlow()

    fun setLineSpacing(spacing: Float) {
        val fixed = com.blife_os.bisto.core.NotesSettings.clampLineSpacing(spacing)
        prefs.edit().putFloat(KEY_LINE_SPACING, fixed).apply()
        _lineSpacing.value = fixed
    }

    private val _ideasLineSpacing = MutableStateFlow(
        com.blife_os.bisto.core.NotesSettings.clampLineSpacing(
            floatPref(
                KEY_IDEAS_LINE_SPACING,
                com.blife_os.bisto.core.NotesSettings.DEFAULT_LINE_SPACING
            )
        )
    )
    val ideasLineSpacing: StateFlow<Float> = _ideasLineSpacing.asStateFlow()

    fun setIdeasLineSpacing(spacing: Float) {
        val fixed = com.blife_os.bisto.core.NotesSettings.clampLineSpacing(spacing)
        prefs.edit().putFloat(KEY_IDEAS_LINE_SPACING, fixed).apply()
        _ideasLineSpacing.value = fixed
    }

    private val _toolbarCompact = MutableStateFlow(prefs.getBoolean(KEY_TOOLBAR_COMPACT, false))
    val toolbarCompact: StateFlow<Boolean> = _toolbarCompact.asStateFlow()

    fun setToolbarCompact(compact: Boolean) {
        prefs.edit().putBoolean(KEY_TOOLBAR_COMPACT, compact).apply()
        _toolbarCompact.value = compact
    }

    private val _ideasToolbarCompact =
        MutableStateFlow(prefs.getBoolean(KEY_IDEAS_TOOLBAR_COMPACT, false))
    val ideasToolbarCompact: StateFlow<Boolean> = _ideasToolbarCompact.asStateFlow()

    fun setIdeasToolbarCompact(compact: Boolean) {
        prefs.edit().putBoolean(KEY_IDEAS_TOOLBAR_COMPACT, compact).apply()
        _ideasToolbarCompact.value = compact
    }

    private val _pageAnimations = MutableStateFlow(prefs.getBoolean(KEY_PAGE_ANIMATIONS, true))
    val pageAnimations: StateFlow<Boolean> = _pageAnimations.asStateFlow()

    fun setPageAnimations(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAGE_ANIMATIONS, enabled).apply()
        _pageAnimations.value = enabled
    }

    private val _ideasPageAnimations =
        MutableStateFlow(prefs.getBoolean(KEY_IDEAS_PAGE_ANIMATIONS, true))
    val ideasPageAnimations: StateFlow<Boolean> = _ideasPageAnimations.asStateFlow()

    fun setIdeasPageAnimations(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IDEAS_PAGE_ANIMATIONS, enabled).apply()
        _ideasPageAnimations.value = enabled
    }

    // Notes settings spec stores. All are plain preferences, so backup v2
    // (exportAll is generic over every key) and restore carry them with no
    // format change, and refreshAll re-reads every flow after a restore.

    /** How pages turn: swipe or buttons, exactly one active (spec §2.3A). */
    private val _pageMovingMode = MutableStateFlow(
        com.blife_os.bisto.core.PageMovingMode.fromKey(prefs.getString(KEY_PAGE_MOVING, null))
    )
    val pageMovingMode: StateFlow<com.blife_os.bisto.core.PageMovingMode> =
        _pageMovingMode.asStateFlow()

    fun setPageMovingMode(mode: com.blife_os.bisto.core.PageMovingMode) {
        prefs.edit().putString(KEY_PAGE_MOVING, mode.name)
            // The legacy swipe switch stays in step for any older reader.
            .putBoolean(KEY_PAGE_SWIPE, mode == com.blife_os.bisto.core.PageMovingMode.SWIPE)
            .apply()
        _pageMovingMode.value = mode
        _pageSwipeEnabled.value = mode == com.blife_os.bisto.core.PageMovingMode.SWIPE
    }

    private val _ideasPageMovingMode = MutableStateFlow(
        com.blife_os.bisto.core.PageMovingMode.fromKey(
            prefs.getString(KEY_IDEAS_PAGE_MOVING, null)
        )
    )
    val ideasPageMovingMode: StateFlow<com.blife_os.bisto.core.PageMovingMode> =
        _ideasPageMovingMode.asStateFlow()

    fun setIdeasPageMovingMode(mode: com.blife_os.bisto.core.PageMovingMode) {
        prefs.edit().putString(KEY_IDEAS_PAGE_MOVING, mode.name)
            .putBoolean(
                KEY_IDEAS_PAGE_SWIPE,
                mode == com.blife_os.bisto.core.PageMovingMode.SWIPE
            )
            .apply()
        _ideasPageMovingMode.value = mode
        _ideasPageSwipeEnabled.value =
            mode == com.blife_os.bisto.core.PageMovingMode.SWIPE
    }

    private val _transitionStyle = MutableStateFlow(
        com.blife_os.bisto.core.TransitionStyle.fromKey(prefs.getString(KEY_TRANSITION_STYLE, null))
    )
    val transitionStyle: StateFlow<com.blife_os.bisto.core.TransitionStyle> =
        _transitionStyle.asStateFlow()

    fun setTransitionStyle(style: com.blife_os.bisto.core.TransitionStyle) {
        prefs.edit().putString(KEY_TRANSITION_STYLE, style.name).apply()
        _transitionStyle.value = style
    }

    private val _ideasTransitionStyle = MutableStateFlow(
        com.blife_os.bisto.core.TransitionStyle.fromKey(
            prefs.getString(KEY_IDEAS_TRANSITION_STYLE, null)
        )
    )
    val ideasTransitionStyle: StateFlow<com.blife_os.bisto.core.TransitionStyle> =
        _ideasTransitionStyle.asStateFlow()

    fun setIdeasTransitionStyle(style: com.blife_os.bisto.core.TransitionStyle) {
        prefs.edit().putString(KEY_IDEAS_TRANSITION_STYLE, style.name).apply()
        _ideasTransitionStyle.value = style
    }

    private val _transitionSpeed = MutableStateFlow(
        com.blife_os.bisto.core.TransitionSpeed.fromKey(prefs.getString(KEY_TRANSITION_SPEED, null))
    )
    val transitionSpeed: StateFlow<com.blife_os.bisto.core.TransitionSpeed> =
        _transitionSpeed.asStateFlow()

    fun setTransitionSpeed(speed: com.blife_os.bisto.core.TransitionSpeed) {
        prefs.edit().putString(KEY_TRANSITION_SPEED, speed.name).apply()
        _transitionSpeed.value = speed
    }

    private val _ideasTransitionSpeed = MutableStateFlow(
        com.blife_os.bisto.core.TransitionSpeed.fromKey(
            prefs.getString(KEY_IDEAS_TRANSITION_SPEED, null)
        )
    )
    val ideasTransitionSpeed: StateFlow<com.blife_os.bisto.core.TransitionSpeed> =
        _ideasTransitionSpeed.asStateFlow()

    fun setIdeasTransitionSpeed(speed: com.blife_os.bisto.core.TransitionSpeed) {
        prefs.edit().putString(KEY_IDEAS_TRANSITION_SPEED, speed.name).apply()
        _ideasTransitionSpeed.value = speed
    }

    /** External Notes/workspace colour (Look), independent of page/margin. */
    private val _notesExternalColor = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.normalize(prefs.getString(KEY_NOTES_EXTERNAL_COLOR, null))
    )
    val notesExternalColor: StateFlow<String?> = _notesExternalColor.asStateFlow()

    fun setNotesExternalColor(hex: String?) {
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        prefs.edit().putString(KEY_NOTES_EXTERNAL_COLOR, clean.orEmpty()).apply()
        _notesExternalColor.value = clean
    }

    /** Ideas' own external colour; Notes changes never reach it. */
    private val _ideasExternalColor = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.normalize(
            prefs.getString(KEY_IDEAS_EXTERNAL_COLOR, null)
        )
    )
    val ideasExternalColor: StateFlow<String?> = _ideasExternalColor.asStateFlow()

    fun setIdeasExternalColor(hex: String?) {
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        prefs.edit().putString(KEY_IDEAS_EXTERNAL_COLOR, clean.orEmpty()).apply()
        _ideasExternalColor.value = clean
    }

    /** External Notes background image (an `images/…` copy), independent of the page image. */
    private val _notesExternalImage = MutableStateFlow(
        prefs.getString(KEY_NOTES_EXTERNAL_IMAGE, null)?.takeIf { it.isNotBlank() }
    )
    val notesExternalImage: StateFlow<String?> = _notesExternalImage.asStateFlow()

    fun setNotesExternalImage(path: String?) {
        prefs.edit().putString(KEY_NOTES_EXTERNAL_IMAGE, path.orEmpty()).apply()
        _notesExternalImage.value = path?.takeIf { it.isNotBlank() }
    }

    private val _ideasExternalImage = MutableStateFlow(
        prefs.getString(KEY_IDEAS_EXTERNAL_IMAGE, null)?.takeIf { it.isNotBlank() }
    )
    val ideasExternalImage: StateFlow<String?> = _ideasExternalImage.asStateFlow()

    fun setIdeasExternalImage(path: String?) {
        prefs.edit().putString(KEY_IDEAS_EXTERNAL_IMAGE, path.orEmpty()).apply()
        _ideasExternalImage.value = path?.takeIf { it.isNotBlank() }
    }

    /** Top toolbar (back + gear bar) background colour, separate from the bottom bar. */
    private val _topToolbarColor = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.normalize(prefs.getString(KEY_TOP_TOOLBAR_COLOR, null))
    )
    val topToolbarColor: StateFlow<String?> = _topToolbarColor.asStateFlow()

    fun setTopToolbarColor(hex: String?) {
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        prefs.edit().putString(KEY_TOP_TOOLBAR_COLOR, clean.orEmpty()).apply()
        _topToolbarColor.value = clean
    }

    /** Ideas' own top-toolbar colour, separate from Notes'. */
    private val _ideasTopToolbarColor = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.normalize(
            prefs.getString(KEY_IDEAS_TOP_TOOLBAR_COLOR, null)
        )
    )
    val ideasTopToolbarColor: StateFlow<String?> =
        _ideasTopToolbarColor.asStateFlow()

    fun setIdeasTopToolbarColor(hex: String?) {
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        prefs.edit().putString(KEY_IDEAS_TOP_TOOLBAR_COLOR, clean.orEmpty()).apply()
        _ideasTopToolbarColor.value = clean
    }

    /** Bottom editing-toolbar background colour, independent of every other colour. */
    private val _toolbarColor = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.normalize(prefs.getString(KEY_TOOLBAR_COLOR, null))
    )
    val toolbarColor: StateFlow<String?> = _toolbarColor.asStateFlow()

    fun setToolbarColor(hex: String?) {
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        prefs.edit().putString(KEY_TOOLBAR_COLOR, clean.orEmpty()).apply()
        _toolbarColor.value = clean
    }

    /** Ideas' own bottom-toolbar colour, separate from Notes'. */
    private val _ideasToolbarColor = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.normalize(
            prefs.getString(KEY_IDEAS_TOOLBAR_COLOR, null)
        )
    )
    val ideasToolbarColor: StateFlow<String?> = _ideasToolbarColor.asStateFlow()

    fun setIdeasToolbarColor(hex: String?) {
        val clean = com.blife_os.bisto.core.BlifeColor.normalize(hex)
        prefs.edit().putString(KEY_IDEAS_TOOLBAR_COLOR, clean.orEmpty()).apply()
        _ideasToolbarColor.value = clean
    }

    private val _toolbarIconSize = MutableStateFlow(
        com.blife_os.bisto.core.ToolbarIconSize.fromKey(prefs.getString(KEY_TOOLBAR_ICON_SIZE, null))
    )
    val toolbarIconSize: StateFlow<com.blife_os.bisto.core.ToolbarIconSize> =
        _toolbarIconSize.asStateFlow()

    fun setToolbarIconSize(size: com.blife_os.bisto.core.ToolbarIconSize) {
        prefs.edit().putString(KEY_TOOLBAR_ICON_SIZE, size.name).apply()
        _toolbarIconSize.value = size
    }

    private val _ideasToolbarIconSize = MutableStateFlow(
        com.blife_os.bisto.core.ToolbarIconSize.fromKey(
            prefs.getString(KEY_IDEAS_TOOLBAR_ICON_SIZE, null)
        )
    )
    val ideasToolbarIconSize: StateFlow<com.blife_os.bisto.core.ToolbarIconSize> =
        _ideasToolbarIconSize.asStateFlow()

    fun setIdeasToolbarIconSize(size: com.blife_os.bisto.core.ToolbarIconSize) {
        prefs.edit().putString(KEY_IDEAS_TOOLBAR_ICON_SIZE, size.name).apply()
        _ideasToolbarIconSize.value = size
    }

    /** Confirm before deleting pages/documents (General). On, as before. */
    private val _confirmDelete = MutableStateFlow(prefs.getBoolean(KEY_CONFIRM_DELETE, true))
    val confirmDelete: StateFlow<Boolean> = _confirmDelete.asStateFlow()

    fun setConfirmDelete(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONFIRM_DELETE, enabled).apply()
        _confirmDelete.value = enabled
    }

    private val _ideasConfirmDelete =
        MutableStateFlow(prefs.getBoolean(KEY_IDEAS_CONFIRM_DELETE, true))
    val ideasConfirmDelete: StateFlow<Boolean> = _ideasConfirmDelete.asStateFlow()

    fun setIdeasConfirmDelete(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IDEAS_CONFIRM_DELETE, enabled).apply()
        _ideasConfirmDelete.value = enabled
    }

    /** Template new pages start from (spec §2.1K). */
    private val _pageTemplate = MutableStateFlow(
        com.blife_os.bisto.core.PageTemplate.fromKey(prefs.getString(KEY_PAGE_TEMPLATE, null))
    )
    val pageTemplate: StateFlow<com.blife_os.bisto.core.PageTemplate> =
        _pageTemplate.asStateFlow()

    fun setPageTemplate(template: com.blife_os.bisto.core.PageTemplate) {
        prefs.edit().putString(KEY_PAGE_TEMPLATE, template.key).apply()
        _pageTemplate.value = template
    }

    private val _ideasPageTemplate = MutableStateFlow(
        com.blife_os.bisto.core.PageTemplate.fromKey(
            prefs.getString(KEY_IDEAS_PAGE_TEMPLATE, null)
        )
    )
    val ideasPageTemplate: StateFlow<com.blife_os.bisto.core.PageTemplate> =
        _ideasPageTemplate.asStateFlow()

    fun setIdeasPageTemplate(template: com.blife_os.bisto.core.PageTemplate) {
        prefs.edit().putString(KEY_IDEAS_PAGE_TEMPLATE, template.key).apply()
        _ideasPageTemplate.value = template
    }

    /**
     * Default icon/cover a newly created document in this section starts
     * with. Empty/null is the historic blank start. Changing the default
     * never rewrites existing documents; the cover is an app copy under
     * images/…, so whole-app backup carries it with the other images.
     */
    private val _defaultIcon = MutableStateFlow(
        prefs.getString(KEY_DEFAULT_ICON, null).orEmpty()
    )
    val defaultIcon: StateFlow<String> = _defaultIcon.asStateFlow()

    fun setDefaultIcon(icon: String) {
        val clean = icon.trim().take(8)
        prefs.edit().putString(KEY_DEFAULT_ICON, clean).apply()
        _defaultIcon.value = clean
    }

    private val _ideasDefaultIcon = MutableStateFlow(
        prefs.getString(KEY_IDEAS_DEFAULT_ICON, null).orEmpty()
    )
    val ideasDefaultIcon: StateFlow<String> = _ideasDefaultIcon.asStateFlow()

    fun setIdeasDefaultIcon(icon: String) {
        val clean = icon.trim().take(8)
        prefs.edit().putString(KEY_IDEAS_DEFAULT_ICON, clean).apply()
        _ideasDefaultIcon.value = clean
    }

    private val _defaultCover = MutableStateFlow(
        prefs.getString(KEY_DEFAULT_COVER, null)?.takeIf { it.isNotBlank() }
    )
    val defaultCover: StateFlow<String?> = _defaultCover.asStateFlow()

    fun setDefaultCover(path: String?) {
        val clean = path?.takeIf { it.isNotBlank() }
        prefs.edit().putString(KEY_DEFAULT_COVER, clean.orEmpty()).apply()
        _defaultCover.value = clean
    }

    private val _ideasDefaultCover = MutableStateFlow(
        prefs.getString(KEY_IDEAS_DEFAULT_COVER, null)?.takeIf { it.isNotBlank() }
    )
    val ideasDefaultCover: StateFlow<String?> = _ideasDefaultCover.asStateFlow()

    fun setIdeasDefaultCover(path: String?) {
        val clean = path?.takeIf { it.isNotBlank() }
        prefs.edit().putString(KEY_IDEAS_DEFAULT_COVER, clean.orEmpty()).apply()
        _ideasDefaultCover.value = clean
    }

    // Shared Color Picker collections (spec §5.2G): recent and saved are
    // separate stores, both persisted, both in backup via exportAll.
    private val _colorRecent = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.decodeRecent(prefs.getString(KEY_COLOR_RECENT, null))
    )
    val colorRecent: StateFlow<List<String>> = _colorRecent.asStateFlow()

    /** Records a colour that was actually applied (Done), never a preview/cancel. */
    fun recordColorApplied(hex: String?) {
        val next = com.blife_os.bisto.core.BlifeColor.withRecent(_colorRecent.value, hex)
        prefs.edit()
            .putString(KEY_COLOR_RECENT, com.blife_os.bisto.core.BlifeColor.encodeRecent(next))
            .apply()
        _colorRecent.value = next
    }

    private val _colorSaved = MutableStateFlow(
        com.blife_os.bisto.core.BlifeColor.decodeSaved(prefs.getString(KEY_COLOR_SAVED, null))
    )
    val colorSaved: StateFlow<List<com.blife_os.bisto.core.BlifeColor.SavedColor>> =
        _colorSaved.asStateFlow()

    fun setColorSaved(saved: List<com.blife_os.bisto.core.BlifeColor.SavedColor>) {
        prefs.edit()
            .putString(KEY_COLOR_SAVED, com.blife_os.bisto.core.BlifeColor.encodeSaved(saved))
            .apply()
        _colorSaved.value = saved
    }

    // Phase 3 Smart Colors: palettes + switches + table styles. Palettes and
    // saved table styles are user content (like saved colours/themes): they
    // ride the whole-store backup (exportAll is generic) and the scoped
    // Notes-settings reset never touches them. The switches, default palette
    // and default table style are settings, so their keys are in
    // NOTES_SETTINGS_KEYS and reset/restore with the other settings.
    private val _colorPalettes = MutableStateFlow(
        com.blife_os.bisto.core.Palettes.decode(prefs.getString(KEY_COLOR_PALETTES, null))
    )
    val colorPalettes: StateFlow<List<com.blife_os.bisto.core.Palettes.Palette>> =
        _colorPalettes.asStateFlow()

    fun setColorPalettes(palettes: List<com.blife_os.bisto.core.Palettes.Palette>) {
        val clean = palettes.map { it.sanitised() }
            .take(com.blife_os.bisto.core.Palettes.MAX_PALETTES)
        prefs.edit()
            .putString(KEY_COLOR_PALETTES, com.blife_os.bisto.core.Palettes.encode(clean))
            .apply()
        _colorPalettes.value = clean
    }

    private fun readSmartColors() = com.blife_os.bisto.core.SmartColorSettings(
        suggestionsEnabled = prefs.getBoolean(KEY_SMART_SUGGESTIONS, true),
        contrastWarningsEnabled = prefs.getBoolean(KEY_SMART_CONTRAST_WARNINGS, true),
        defaultPaletteId = prefs.getString(KEY_SMART_DEFAULT_PALETTE, null)
            ?.takeIf { it.isNotBlank() }
    )

    private val _smartColors = MutableStateFlow(readSmartColors())
    val smartColors: StateFlow<com.blife_os.bisto.core.SmartColorSettings> =
        _smartColors.asStateFlow()

    fun setSmartColors(next: com.blife_os.bisto.core.SmartColorSettings) {
        prefs.edit()
            .putBoolean(KEY_SMART_SUGGESTIONS, next.suggestionsEnabled)
            .putBoolean(KEY_SMART_CONTRAST_WARNINGS, next.contrastWarningsEnabled)
            .putString(KEY_SMART_DEFAULT_PALETTE, next.defaultPaletteId.orEmpty())
            .apply()
        _smartColors.value = next
    }

    private val _tableDefaultStyle = MutableStateFlow(
        com.blife_os.bisto.core.Tables.decodeTableStyle(
            prefs.getString(KEY_TABLE_DEFAULT_STYLE, null)
        )
    )
    /** Style applied to a table that has no colours of its own yet. */
    val tableDefaultStyle: StateFlow<com.blife_os.bisto.core.Tables.TableColors> =
        _tableDefaultStyle.asStateFlow()

    fun setTableDefaultStyle(colors: com.blife_os.bisto.core.Tables.TableColors) {
        val clean = colors.sanitised()
        prefs.edit()
            .putString(
                KEY_TABLE_DEFAULT_STYLE,
                com.blife_os.bisto.core.Tables.encodeTableStyle(clean)
            )
            .apply()
        _tableDefaultStyle.value = clean
    }

    private val _savedTableStyles = MutableStateFlow(
        com.blife_os.bisto.core.Tables.decodeTableStyles(
            prefs.getString(KEY_TABLE_SAVED_STYLES, null)
        )
    )
    val savedTableStyles:
        StateFlow<List<com.blife_os.bisto.core.Tables.SavedTableStyle>> =
        _savedTableStyles.asStateFlow()

    fun setSavedTableStyles(
        styles: List<com.blife_os.bisto.core.Tables.SavedTableStyle>
    ) {
        val clean = styles.take(com.blife_os.bisto.core.Tables.MAX_SAVED_TABLE_STYLES)
        prefs.edit()
            .putString(
                KEY_TABLE_SAVED_STYLES,
                com.blife_os.bisto.core.Tables.encodeTableStyles(clean)
            )
            .apply()
        _savedTableStyles.value = clean
    }

    /**
     * Saved Notes section themes; global themes are the app Looks, kept
     * apart. Each theme carries a stable id for @-mentions inside the
     * same preference value, so backup (generic over preferences)
     * carries identity with the theme and no schema change is needed.
     * Themes saved before identity existed are minted ids on first read
     * and written back, so the id is stable from then on.
     */
    private val _notesThemes = MutableStateFlow(readNotesThemes())
    val notesThemes: StateFlow<List<com.blife_os.bisto.core.NotesTheme>> =
        _notesThemes.asStateFlow()

    private fun readNotesThemes(): List<com.blife_os.bisto.core.NotesTheme> {
        val stored = com.blife_os.bisto.core.NotesThemes
            .decodeSaved(prefs.getString(KEY_NOTES_THEMES, null))
        val ensured = com.blife_os.bisto.core.NotesThemes.ensureIds(stored)
        if (ensured != stored) {
            prefs.edit()
                .putString(
                    KEY_NOTES_THEMES,
                    com.blife_os.bisto.core.NotesThemes.encodeSaved(ensured)
                )
                .apply()
        }
        return ensured
    }

    fun setNotesThemes(themes: List<com.blife_os.bisto.core.NotesTheme>) {
        val ensured = com.blife_os.bisto.core.NotesThemes.ensureIds(themes)
        prefs.edit()
            .putString(KEY_NOTES_THEMES, com.blife_os.bisto.core.NotesThemes.encodeSaved(ensured))
            .apply()
        _notesThemes.value = ensured
    }

    /**
     * User categories for the global saved themes. Organisational only;
     * backup carries them with every preference (exportAll is generic),
     * and the settings reset never touches themes or their categories.
     */
    private val _themeCategories = MutableStateFlow(
        com.blife_os.bisto.core.NotesThemes.decodeStoredCategories(
            prefs.getString(KEY_THEME_CATEGORIES, null)
        )
    )
    val themeCategories: StateFlow<List<String>> = _themeCategories.asStateFlow()

    fun setThemeCategories(categories: List<String>) {
        val clean = categories.fold(emptyList<String>()) { acc, name ->
            com.blife_os.bisto.core.NotesThemes.withCategory(acc, name)
        }
        prefs.edit()
            .putString(
                KEY_THEME_CATEGORIES,
                com.blife_os.bisto.core.NotesThemes.encodeCategories(clean)
            )
            .apply()
        _themeCategories.value = clean
    }

    /** Todo's own defaults (spec §3), separate from page defaults. */
    private val _todoDefaults = MutableStateFlow(
        com.blife_os.bisto.core.TodoDefaultsCodec.decode(prefs.getString(KEY_TODO_DEFAULTS, null))
    )
    val todoDefaults: StateFlow<com.blife_os.bisto.core.TodoDefaults> =
        _todoDefaults.asStateFlow()

    fun setTodoDefaults(defaults: com.blife_os.bisto.core.TodoDefaults) {
        val clean = defaults.sanitised()
        prefs.edit()
            .putString(KEY_TODO_DEFAULTS, com.blife_os.bisto.core.TodoDefaultsCodec.encode(clean))
            .apply()
        _todoDefaults.value = clean
    }

    /**
     * Each to-do list's own configuration snapshot, by stable id. A new
     * list is seeded from the defaults at creation; later default changes
     * never rewrite these.
     */
    private val _todoLists = MutableStateFlow(
        com.blife_os.bisto.core.TodoDefaultsCodec.decodeLists(prefs.getString(KEY_TODO_LISTS, null))
    )
    val todoLists: StateFlow<Map<String, com.blife_os.bisto.core.TodoDefaults>> =
        _todoLists.asStateFlow()

    fun setTodoListConfig(stableId: String, config: com.blife_os.bisto.core.TodoDefaults) {
        if (stableId.isBlank()) return
        val next = _todoLists.value + (stableId to config.sanitised())
        prefs.edit()
            .putString(KEY_TODO_LISTS, com.blife_os.bisto.core.TodoDefaultsCodec.encodeLists(next))
            .apply()
        _todoLists.value = next
    }

    fun removeTodoListConfig(stableId: String) {
        if (stableId !in _todoLists.value) return
        val next = _todoLists.value - stableId
        prefs.edit()
            .putString(KEY_TODO_LISTS, com.blife_os.bisto.core.TodoDefaultsCodec.encodeLists(next))
            .apply()
        _todoLists.value = next
    }

    /**
     * The Notes-settings keys, for settings backup/restore and the scoped
     * resets (spec §2.6, §9.7). Content, themes and saved colours are not
     * settings and are never reset or overwritten by these paths.
     */
    fun notesSettingsSnapshot(): Map<String, Any?> =
        exportAll().filterKeys { it in NOTES_SETTINGS_KEYS }

    fun restoreNotesSettings(values: Map<String, Any?>) {
        val editor = prefs.edit()
        NOTES_SETTINGS_KEYS.forEach { key ->
            when (val value = values[key]) {
                null -> editor.remove(key)
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                // The backup file holds plain JSON numbers, so the parsed
                // type is unreliable (integral Floats arrive as Int/Long).
                // Coerce to the type each key is actually read as, or the
                // next getFloat/getInt throws — on every launch.
                is Number -> when {
                    key in FLOAT_SETTINGS_KEYS ->
                        editor.putFloat(key, value.toFloat())
                    key in INT_SETTINGS_KEYS ->
                        editor.putInt(key, value.toInt())
                    value is Int -> editor.putInt(key, value)
                    value is Long -> editor.putLong(key, value)
                    else -> editor.putFloat(key, value.toFloat())
                }
                else -> Unit
            }
        }
        editor.apply()
        // An old settings backup knows only the shared (now Notes) keys:
        // fold them into Ideas too, as the split migration would have.
        // "Old" means none of the Ideas section keys is present (an old
        // file may still carry ideas_bar, which is not a section key) and
        // the file predates the version marker new exports write — a new
        // backup whose Ideas side was all-default must not fold.
        if (values.isNotEmpty() &&
            SETTINGS_BACKUP_SPLIT_MARKER !in values &&
            SHARED_TO_IDEAS_KEYS.none { it.second in values }
        ) {
            val fold = prefs.edit()
            copySharedSectionToIdeas(fold, overwrite = true)
            fold.apply()
        }
        refreshAll()
    }

    /** Reset all Notes settings to defaults. Content/themes/colours untouched. */
    fun resetNotesSettings() = restoreNotesSettings(emptyMap())

    /** How the Ideas shelf lays its cards out: list, grid, or status board (Phase 3). */
    enum class IdeasView { LIST, GRID, BOARD }

    private val _ideasView = MutableStateFlow(
        runCatching { IdeasView.valueOf(prefs.getString(KEY_IDEAS_VIEW, IdeasView.LIST.name)!!) }
            .getOrDefault(IdeasView.LIST)
    )
    val ideasView: StateFlow<IdeasView> = _ideasView.asStateFlow()

    fun setIdeasView(view: IdeasView) {
        prefs.edit().putString(KEY_IDEAS_VIEW, view.name).apply()
        _ideasView.value = view
    }

    // Version history (Phase 8): on by default with conservative caps; the
    // policy values mirror HistoryCore.Policy so capture/cleanup read one shape.
    private val _historySettings = MutableStateFlow(readHistorySettings())
    val historySettings: StateFlow<com.blife_os.bisto.core.HistoryCore.Policy> =
        _historySettings.asStateFlow()

    private fun readHistorySettings(): com.blife_os.bisto.core.HistoryCore.Policy {
        val defaults = com.blife_os.bisto.core.HistoryCore.Policy()
        return com.blife_os.bisto.core.HistoryCore.Policy(
            enabled = prefs.getBoolean(KEY_HISTORY_ENABLED, defaults.enabled),
            intervalMinutes = prefs.getInt(KEY_HISTORY_INTERVAL, defaults.intervalMinutes),
            maxVersionsPerDocument = prefs.getInt(
                KEY_HISTORY_MAX_VERSIONS, defaults.maxVersionsPerDocument
            ),
            maxTotalBytes = prefs.getLong(KEY_HISTORY_MAX_BYTES, defaults.maxTotalBytes),
            retentionDays = prefs.getInt(KEY_HISTORY_RETENTION_DAYS, defaults.retentionDays)
        )
    }

    fun updateHistorySettings(
        block: (com.blife_os.bisto.core.HistoryCore.Policy) ->
        com.blife_os.bisto.core.HistoryCore.Policy
    ) {
        val next = block(_historySettings.value)
        prefs.edit()
            .putBoolean(KEY_HISTORY_ENABLED, next.enabled)
            .putInt(KEY_HISTORY_INTERVAL, next.intervalMinutes)
            .putInt(KEY_HISTORY_MAX_VERSIONS, next.maxVersionsPerDocument)
            .putLong(KEY_HISTORY_MAX_BYTES, next.maxTotalBytes)
            .putInt(KEY_HISTORY_RETENTION_DAYS, next.retentionDays)
            .apply()
        _historySettings.value = next
    }

    /** Notes' section defaults (the original shared keys, now Notes-only). */
    private val _pageDefaults = MutableStateFlow(readPageDefaults(ideas = false))
    val pageDefaults: StateFlow<com.blife_os.bisto.core.PageDefaults.Document> =
        _pageDefaults.asStateFlow()

    /** Ideas' own section defaults; Notes changes never reach them. */
    private val _ideasPageDefaults = MutableStateFlow(readPageDefaults(ideas = true))
    val ideasPageDefaults: StateFlow<com.blife_os.bisto.core.PageDefaults.Document> =
        _ideasPageDefaults.asStateFlow()

    fun updatePageDefaults(
        block: (com.blife_os.bisto.core.PageDefaults.Document) ->
        com.blife_os.bisto.core.PageDefaults.Document
    ) {
        val next = block(_pageDefaults.value)
        writePageDefaults(ideas = false, next)
        _pageDefaults.value = next
    }

    fun updateIdeasPageDefaults(
        block: (com.blife_os.bisto.core.PageDefaults.Document) ->
        com.blife_os.bisto.core.PageDefaults.Document
    ) {
        val next = block(_ideasPageDefaults.value)
        writePageDefaults(ideas = true, next)
        _ideasPageDefaults.value = next
    }

    private fun writePageDefaults(
        ideas: Boolean,
        next: com.blife_os.bisto.core.PageDefaults.Document
    ) {
        prefs.edit()
            .putString(
                if (ideas) KEY_IDEAS_PAGE_PAPER else KEY_PAGE_PAPER, next.look.paper
            )
            .putString(
                if (ideas) KEY_IDEAS_PAGE_BACKGROUND else KEY_PAGE_BACKGROUND,
                next.look.background.orEmpty()
            )
            .putString(if (ideas) KEY_IDEAS_PAGE_INK else KEY_PAGE_INK, next.look.ink)
            .putFloat(if (ideas) KEY_IDEAS_PAGE_SIZE else KEY_PAGE_SIZE, next.look.fontSp)
            .putString(if (ideas) KEY_IDEAS_PAGE_FONT else KEY_PAGE_FONT, next.look.font)
            .putString(
                if (ideas) KEY_IDEAS_PAGE_MARGIN_COLOR else KEY_PAGE_MARGIN_COLOR,
                next.look.marginColor.orEmpty()
            )
            .putString(
                if (ideas) KEY_IDEAS_PAGE_BG_IMAGE else KEY_PAGE_BG_IMAGE,
                next.look.backgroundImage.orEmpty()
            )
            .putString(
                if (ideas) KEY_IDEAS_PAGE_ALIGNMENT else KEY_PAGE_ALIGNMENT,
                next.look.alignment
            )
            .putFloat(
                if (ideas) KEY_IDEAS_PAGE_HEADING_SCALE else KEY_PAGE_HEADING_SCALE,
                com.blife_os.bisto.core.NotesSettings
                    .clampHeadingScale(next.look.headingScale)
            )
            .putString(
                if (ideas) KEY_IDEAS_PAGE_ACCENT else KEY_PAGE_ACCENT,
                next.look.accentColor.orEmpty()
            )
            .putString(if (ideas) KEY_IDEAS_PAGE_NAV else KEY_PAGE_NAV, next.nav.name)
            .putString(
                if (ideas) KEY_IDEAS_PAGE_SEPARATOR else KEY_PAGE_SEPARATOR,
                next.separator.name
            )
            .apply()
    }

    private fun readPageDefaults(
        ideas: Boolean
    ): com.blife_os.bisto.core.PageDefaults.Document {
        val look = com.blife_os.bisto.core.PageLook(
            paper = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_PAPER else KEY_PAGE_PAPER, null
            ) ?: com.blife_os.bisto.core.PaperStyle.RULED.key,
            background = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_BACKGROUND else KEY_PAGE_BACKGROUND, null
            )?.takeIf { it.isNotBlank() },
            ink = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_INK else KEY_PAGE_INK, null
            ) ?: "auto",
            fontSp = floatPref(
                if (ideas) KEY_IDEAS_PAGE_SIZE else KEY_PAGE_SIZE, 16f
            ).takeIf { it.isFinite() && it > 0f } ?: 16f,
            font = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_FONT else KEY_PAGE_FONT, null
            ) ?: "sans",
            marginColor = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_MARGIN_COLOR else KEY_PAGE_MARGIN_COLOR, null
            )?.let { com.blife_os.bisto.core.BlifeColor.normalize(it) },
            backgroundImage = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_BG_IMAGE else KEY_PAGE_BG_IMAGE, null
            )?.takeIf { it.isNotBlank() },
            alignment = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_ALIGNMENT else KEY_PAGE_ALIGNMENT, null
            )?.takeIf { a ->
                com.blife_os.bisto.core.BlockAlign.entries.any { it.name == a }
            } ?: com.blife_os.bisto.core.BlockAlign.START.name,
            headingScale = com.blife_os.bisto.core.NotesSettings
                .clampHeadingScale(
                    floatPref(
                        if (ideas) KEY_IDEAS_PAGE_HEADING_SCALE
                        else KEY_PAGE_HEADING_SCALE,
                        com.blife_os.bisto.core.NotesSettings
                            .DEFAULT_HEADING_SCALE
                    )
                ),
            accentColor = prefs.getString(
                if (ideas) KEY_IDEAS_PAGE_ACCENT else KEY_PAGE_ACCENT, null
            )?.let { com.blife_os.bisto.core.BlifeColor.normalize(it) }
        )
        val nav = runCatching {
            com.blife_os.bisto.core.PageNav.valueOf(
                prefs.getString(
                    if (ideas) KEY_IDEAS_PAGE_NAV else KEY_PAGE_NAV,
                    com.blife_os.bisto.core.PageNav.HORIZONTAL.name
                )!!
            )
        }.getOrDefault(com.blife_os.bisto.core.PageNav.HORIZONTAL)
        val separator = runCatching {
            com.blife_os.bisto.core.PageSeparator.valueOf(
                prefs.getString(
                    if (ideas) KEY_IDEAS_PAGE_SEPARATOR else KEY_PAGE_SEPARATOR,
                    com.blife_os.bisto.core.PageSeparator.VERTICAL.name
                )!!
            )
        }.getOrDefault(com.blife_os.bisto.core.PageSeparator.VERTICAL)
        return com.blife_os.bisto.core.PageDefaults.Document(
            look = look, nav = nav, separator = separator
        )
    }

    // Slash commands / @-mentions (Advanced Editor Upgrade Phase 2): one
    // encoded setting per section, like every other section store, so
    // Notes and Ideas can differ and neither leaks into the other.
    private val _notesEditorAssist = MutableStateFlow(
        com.blife_os.bisto.core.EditorAssistSettings.decode(
            prefs.getString(KEY_NOTES_EDITOR_ASSIST, null)
        )
    )
    val notesEditorAssist: StateFlow<com.blife_os.bisto.core.EditorAssistSettings> =
        _notesEditorAssist.asStateFlow()

    fun setNotesEditorAssist(settings: com.blife_os.bisto.core.EditorAssistSettings) {
        prefs.edit().putString(KEY_NOTES_EDITOR_ASSIST, settings.encode()).apply()
        _notesEditorAssist.value = settings
    }

    private val _ideasEditorAssist = MutableStateFlow(
        com.blife_os.bisto.core.EditorAssistSettings.decode(
            prefs.getString(KEY_IDEAS_EDITOR_ASSIST, null)
        )
    )
    val ideasEditorAssist: StateFlow<com.blife_os.bisto.core.EditorAssistSettings> =
        _ideasEditorAssist.asStateFlow()

    fun setIdeasEditorAssist(settings: com.blife_os.bisto.core.EditorAssistSettings) {
        prefs.edit().putString(KEY_IDEAS_EDITOR_ASSIST, settings.encode()).apply()
        _ideasEditorAssist.value = settings
    }

    fun editorAssistFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.EditorAssistSettings> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasEditorAssist
        } else {
            notesEditorAssist
        }

    fun setEditorAssistFor(
        section: com.blife_os.bisto.core.DocumentSection,
        settings: com.blife_os.bisto.core.EditorAssistSettings
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasEditorAssist(settings)
        } else {
            setNotesEditorAssist(settings)
        }
    }

    // Contextual object editing (Phase 4): one encoded Interactions
    // setting per section, like EditorAssist above. Both keys are in
    // NOTES_SETTINGS_KEYS, so settings backup/restore and the scoped
    // reset carry them; whole-store backup is generic over every key.
    private val _notesInteractions = MutableStateFlow(
        com.blife_os.bisto.core.InteractionSettings.decode(
            prefs.getString(KEY_NOTES_INTERACTIONS, null)
        )
    )
    val notesInteractions: StateFlow<com.blife_os.bisto.core.InteractionSettings> =
        _notesInteractions.asStateFlow()

    fun setNotesInteractions(
        settings: com.blife_os.bisto.core.InteractionSettings
    ) {
        prefs.edit().putString(KEY_NOTES_INTERACTIONS, settings.encode()).apply()
        _notesInteractions.value = settings
    }

    private val _ideasInteractions = MutableStateFlow(
        com.blife_os.bisto.core.InteractionSettings.decode(
            prefs.getString(KEY_IDEAS_INTERACTIONS, null)
        )
    )
    val ideasInteractions: StateFlow<com.blife_os.bisto.core.InteractionSettings> =
        _ideasInteractions.asStateFlow()

    fun setIdeasInteractions(
        settings: com.blife_os.bisto.core.InteractionSettings
    ) {
        prefs.edit().putString(KEY_IDEAS_INTERACTIONS, settings.encode()).apply()
        _ideasInteractions.value = settings
    }

    fun interactionsFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.InteractionSettings> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasInteractions
        } else {
            notesInteractions
        }

    fun setInteractionsFor(
        section: com.blife_os.bisto.core.DocumentSection,
        settings: com.blife_os.bisto.core.InteractionSettings
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasInteractions(settings)
        } else {
            setNotesInteractions(settings)
        }
    }

    // Reading Mood (Phase 5): one encoded setting per section, like
    // EditorAssist/Interactions above. Both keys are in
    // NOTES_SETTINGS_KEYS, so settings backup/restore and the scoped
    // reset carry them; whole-store backup is generic over every key.
    // Temporary highlights themselves are session state and are never
    // stored here or anywhere else.
    private val _notesReadingMood = MutableStateFlow(
        com.blife_os.bisto.core.ReadingMoodSettings.decode(
            prefs.getString(KEY_NOTES_READING_MOOD, null)
        )
    )
    val notesReadingMood:
        StateFlow<com.blife_os.bisto.core.ReadingMoodSettings> =
        _notesReadingMood.asStateFlow()

    fun setNotesReadingMood(
        settings: com.blife_os.bisto.core.ReadingMoodSettings
    ) {
        prefs.edit().putString(KEY_NOTES_READING_MOOD, settings.encode())
            .apply()
        _notesReadingMood.value = settings
    }

    private val _ideasReadingMood = MutableStateFlow(
        com.blife_os.bisto.core.ReadingMoodSettings.decode(
            prefs.getString(KEY_IDEAS_READING_MOOD, null)
        )
    )
    val ideasReadingMood:
        StateFlow<com.blife_os.bisto.core.ReadingMoodSettings> =
        _ideasReadingMood.asStateFlow()

    fun setIdeasReadingMood(
        settings: com.blife_os.bisto.core.ReadingMoodSettings
    ) {
        prefs.edit().putString(KEY_IDEAS_READING_MOOD, settings.encode())
            .apply()
        _ideasReadingMood.value = settings
    }

    fun readingMoodFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.ReadingMoodSettings> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasReadingMood
        } else {
            notesReadingMood
        }

    fun setReadingMoodFor(
        section: com.blife_os.bisto.core.DocumentSection,
        settings: com.blife_os.bisto.core.ReadingMoodSettings
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasReadingMood(settings)
        } else {
            setNotesReadingMood(settings)
        }
    }

    // ---------- section accessors ----------
    //
    // The editor is parameterised by section; these pick that section's
    // own store so Notes and Ideas settings can never be merged by a
    // caller forgetting which one it is.

    fun pageDefaultsFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.PageDefaults.Document> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasPageDefaults
        } else {
            pageDefaults
        }

    fun updatePageDefaultsFor(
        section: com.blife_os.bisto.core.DocumentSection,
        block: (com.blife_os.bisto.core.PageDefaults.Document) ->
        com.blife_os.bisto.core.PageDefaults.Document
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            updateIdeasPageDefaults(block)
        } else {
            updatePageDefaults(block)
        }
    }

    fun externalColorFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<String?> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasExternalColor
        } else {
            notesExternalColor
        }

    fun setExternalColorFor(
        section: com.blife_os.bisto.core.DocumentSection, hex: String?
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasExternalColor(hex)
        } else {
            setNotesExternalColor(hex)
        }
    }

    fun externalImageFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<String?> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasExternalImage
        } else {
            notesExternalImage
        }

    fun setExternalImageFor(
        section: com.blife_os.bisto.core.DocumentSection, path: String?
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasExternalImage(path)
        } else {
            setNotesExternalImage(path)
        }
    }

    fun topToolbarColorFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<String?> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasTopToolbarColor
        } else {
            topToolbarColor
        }

    fun setTopToolbarColorFor(
        section: com.blife_os.bisto.core.DocumentSection, hex: String?
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasTopToolbarColor(hex)
        } else {
            setTopToolbarColor(hex)
        }
    }

    fun toolbarColorFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<String?> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasToolbarColor
        } else {
            toolbarColor
        }

    fun setToolbarColorFor(
        section: com.blife_os.bisto.core.DocumentSection, hex: String?
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasToolbarColor(hex)
        } else {
            setToolbarColor(hex)
        }
    }

    fun lineSpacingFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<Float> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasLineSpacing
        } else {
            lineSpacing
        }

    fun setLineSpacingFor(
        section: com.blife_os.bisto.core.DocumentSection, spacing: Float
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasLineSpacing(spacing)
        } else {
            setLineSpacing(spacing)
        }
    }

    fun pageMarginDpFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<Int> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasPageMarginDp
        } else {
            pageMarginDp
        }

    fun setPageMarginDpFor(
        section: com.blife_os.bisto.core.DocumentSection, dp: Int
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasPageMarginDp(dp)
        } else {
            setPageMarginDp(dp)
        }
    }

    fun toolbarCompactFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<Boolean> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasToolbarCompact
        } else {
            toolbarCompact
        }

    fun setToolbarCompactFor(
        section: com.blife_os.bisto.core.DocumentSection, compact: Boolean
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasToolbarCompact(compact)
        } else {
            setToolbarCompact(compact)
        }
    }

    fun toolbarIconSizeFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.ToolbarIconSize> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasToolbarIconSize
        } else {
            toolbarIconSize
        }

    fun setToolbarIconSizeFor(
        section: com.blife_os.bisto.core.DocumentSection,
        size: com.blife_os.bisto.core.ToolbarIconSize
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasToolbarIconSize(size)
        } else {
            setToolbarIconSize(size)
        }
    }

    fun pageMovingModeFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.PageMovingMode> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasPageMovingMode
        } else {
            pageMovingMode
        }

    fun setPageMovingModeFor(
        section: com.blife_os.bisto.core.DocumentSection,
        mode: com.blife_os.bisto.core.PageMovingMode
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasPageMovingMode(mode)
        } else {
            setPageMovingMode(mode)
        }
    }

    fun transitionStyleFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.TransitionStyle> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasTransitionStyle
        } else {
            transitionStyle
        }

    fun setTransitionStyleFor(
        section: com.blife_os.bisto.core.DocumentSection,
        style: com.blife_os.bisto.core.TransitionStyle
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasTransitionStyle(style)
        } else {
            setTransitionStyle(style)
        }
    }

    fun transitionSpeedFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.TransitionSpeed> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasTransitionSpeed
        } else {
            transitionSpeed
        }

    fun setTransitionSpeedFor(
        section: com.blife_os.bisto.core.DocumentSection,
        speed: com.blife_os.bisto.core.TransitionSpeed
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasTransitionSpeed(speed)
        } else {
            setTransitionSpeed(speed)
        }
    }

    fun pageAnimationsFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<Boolean> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasPageAnimations
        } else {
            pageAnimations
        }

    fun setPageAnimationsFor(
        section: com.blife_os.bisto.core.DocumentSection, enabled: Boolean
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasPageAnimations(enabled)
        } else {
            setPageAnimations(enabled)
        }
    }

    fun confirmDeleteFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<Boolean> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasConfirmDelete
        } else {
            confirmDelete
        }

    fun setConfirmDeleteFor(
        section: com.blife_os.bisto.core.DocumentSection, enabled: Boolean
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasConfirmDelete(enabled)
        } else {
            setConfirmDelete(enabled)
        }
    }

    fun pageTemplateFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<com.blife_os.bisto.core.PageTemplate> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasPageTemplate
        } else {
            pageTemplate
        }

    fun setPageTemplateFor(
        section: com.blife_os.bisto.core.DocumentSection,
        template: com.blife_os.bisto.core.PageTemplate
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasPageTemplate(template)
        } else {
            setPageTemplate(template)
        }
    }

    fun defaultIconFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<String> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasDefaultIcon
        } else {
            defaultIcon
        }

    fun setDefaultIconFor(
        section: com.blife_os.bisto.core.DocumentSection, icon: String
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasDefaultIcon(icon)
        } else {
            setDefaultIcon(icon)
        }
    }

    fun defaultCoverFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<String?> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasDefaultCover
        } else {
            defaultCover
        }

    fun setDefaultCoverFor(
        section: com.blife_os.bisto.core.DocumentSection, path: String?
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasDefaultCover(path)
        } else {
            setDefaultCover(path)
        }
    }

    fun pageSwipeEnabledFor(
        section: com.blife_os.bisto.core.DocumentSection
    ): StateFlow<Boolean> =
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            ideasPageSwipeEnabled
        } else {
            pageSwipeEnabled
        }

    fun setPageSwipeEnabledFor(
        section: com.blife_os.bisto.core.DocumentSection, enabled: Boolean
    ) {
        if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
            setIdeasPageSwipeEnabled(enabled)
        } else {
            setPageSwipeEnabled(enabled)
        }
    }

    private val _notesPage = MutableStateFlow(readPage(KEY_NOTES_PAGE, PageStyle()))
    val notesPage: StateFlow<PageStyle> = _notesPage.asStateFlow()

    private val _ideasPage = MutableStateFlow(readPage(KEY_IDEAS_PAGE, PageStyle()))
    val ideasPage: StateFlow<PageStyle> = _ideasPage.asStateFlow()

    data class PinnedTask(val taskId: Long, val day: LocalDate)

    data class PageStyle(
        val ink: String = "auto",
        val fontSp: Float = 16f,
        val palette: List<String> = listOf("r", "g", "b", "y", "p", "o", "k", "t", "w"),
        /** What the page is printed on: blank, ruled, grid or dots. */
        val paper: String = "blank",
        /** The lettering: sans, serif or mono. */
        val font: String = "sans"
    )

    /** The corner of the home screen: a picture, an emoji and one line about him. */
    data class Profile(
        val name: String = "",
        val emoji: String = "\uD83D\uDE3C",
        val tagline: String = "",
        val avatarUri: String? = null,
        /** The nickname shown beside the name on his own profile (اللقب). */
        val nickname: String = "",
        /** Birthday as an ISO day (yyyy-MM-dd), empty when he has not set one. */
        val birthday: String = "",
        /** The emoji clouds above his picture, comma-separated. */
        val clouds: String = "",
        /** Numbers, emails and links, in the same `label|value` form the people book uses. */
        val phones: String = "",
        val emails: String = "",
        val links: String = ""
    )

    /** Which of the three lines his own profile shows at the top. Each is separate. */
    data class ProfileDisplay(
        val showDate: Boolean = true,
        val showHijri: Boolean = true,
        val showBirthday: Boolean = true
    )

    data class ThemeSettings(
        val scheduleEnabled: Boolean = false,
        val slots: List<ThemeSlot> = ThemeSchedule.defaultSlots(),
        val pinnedMode: ThemeMode = ThemeMode.DARK,
        val pinnedAccent: AccentChoice = AccentChoice.BLUE,
        val followSun: Boolean = false,
        val latitude: Double = 30.04,
        val longitude: Double = 31.24,
        val nightDim: Boolean = false
    )

    fun isOn(feature: Feature): Boolean = _features.value[feature] ?: feature.defaultOn

    fun set(feature: Feature, on: Boolean) {
        prefs.edit().putBoolean(feature.key, on).apply()
        _features.value = readFeatures()
    }

    /** Pin survives restarts but not midnight: a focus picked yesterday means nothing today. */
    fun pinOneThing(taskId: Long, day: LocalDate) {
        prefs.edit().putLong(KEY_ONE_THING_ID, taskId).putLong(KEY_ONE_THING_DAY, day.toEpochDay()).apply()
        _oneThing.value = PinnedTask(taskId, day)
    }

    fun clearOneThing() {
        prefs.edit().remove(KEY_ONE_THING_ID).remove(KEY_ONE_THING_DAY).apply()
        _oneThing.value = null
    }

    fun setPet(pet: PetChoice) {
        prefs.edit().putString(KEY_PET, pet.name).apply()
        _pet.value = pet
    }

    fun setNotesBar(actions: List<EditorAction>) {
        val fixed = EditorToolbarModel.ordered(actions)
        prefs.edit().putString(KEY_NOTES_BAR, EditorToolbarModel.encode(fixed)).apply()
        _notesBar.value = fixed
    }

    fun setIdeasBar(actions: List<EditorAction>) {
        val fixed = EditorToolbarModel.ordered(actions)
        prefs.edit().putString(KEY_IDEAS_BAR, EditorToolbarModel.encode(fixed)).apply()
        _ideasBar.value = fixed
    }

    fun updateNotesPage(block: (PageStyle) -> PageStyle) {
        writePage(KEY_NOTES_PAGE, block(_notesPage.value))
        _notesPage.value = readPage(KEY_NOTES_PAGE, PageStyle())
    }

    fun updateIdeasPage(block: (PageStyle) -> PageStyle) {
        writePage(KEY_IDEAS_PAGE, block(_ideasPage.value))
        _ideasPage.value = readPage(KEY_IDEAS_PAGE, PageStyle())
    }

    private fun writePage(key: String, style: PageStyle) {
        prefs.edit()
            .putString("${key}_ink", style.ink)
            .putFloat("${key}_size", style.fontSp)
            .putString("${key}_palette", style.palette.joinToString(","))
            .putString("${key}_paper", style.paper)
            .putString("${key}_lettering", style.font)
            .apply()
    }

    private fun readPage(key: String, fallback: PageStyle): PageStyle =
        PageStyleCodec.decode(prefs.all, key, fallback)

    /**
     * One-time fold of the legacy per-tab page look (`notes_page_*` / `ideas_page_*`) into the
     * shared default page look (`page_default_*`), so the three settings levels have one look
     * to edit instead of two competing ones.
     *
     * Runs on first read, before pageDefaults is read. If a default look is already stored it
     * wins untouched; otherwise the legacy values are copied across exactly as they were
     * (notes first, ideas when only ideas ever set one) and the old keys are left in place but
     * ignored for the look from then on. The palette is not part of the default look, so it
     * stays where it was, in notesPage/ideasPage. The migrated flag makes this run once;
     * restoring an old backup (importAll) clears it with everything else, so a restored legacy
     * look is folded in again on that import.
     */
    private fun migrateLegacyPageStyle() {
        if (prefs.getBoolean(KEY_PAGE_STYLE_MIGRATED, false)) return
        val editor = prefs.edit().putBoolean(KEY_PAGE_STYLE_MIGRATED, true)
        val defaultsAlreadySet = listOf(
            KEY_PAGE_PAPER, KEY_PAGE_BACKGROUND, KEY_PAGE_INK, KEY_PAGE_SIZE, KEY_PAGE_FONT
        ).any { prefs.contains(it) }
        if (!defaultsAlreadySet) {
            val legacyKey = when {
                hasLegacyPage(KEY_NOTES_PAGE) -> KEY_NOTES_PAGE
                hasLegacyPage(KEY_IDEAS_PAGE) -> KEY_IDEAS_PAGE
                else -> null
            }
            if (legacyKey != null) {
                val legacy = readPage(legacyKey, PageStyle())
                editor
                    .putString(KEY_PAGE_PAPER, legacy.paper)
                    .putString(KEY_PAGE_BACKGROUND, "")
                    .putString(KEY_PAGE_INK, legacy.ink)
                    .putFloat(KEY_PAGE_SIZE, legacy.fontSp)
                    .putString(KEY_PAGE_FONT, legacy.font)
            }
        }
        editor.apply()
    }

    private fun hasLegacyPage(key: String): Boolean =
        listOf("ink", "size", "paper", "lettering").any { prefs.contains("${key}_$it") }

    /**
     * One-time split of the formerly shared section appearance/settings
     * into separate Notes and Ideas stores. Notes keeps the original
     * keys; every stored shared value is copied to the Ideas key (only
     * where Ideas has none of its own), so both sections start from
     * exactly what the user had and nothing is lost. From then on the
     * two stores diverge independently. Restoring an old backup (which
     * has only the shared keys and no migrated flag) runs this again on
     * import, folding the shared values into both sections.
     */
    private fun migrateSharedSectionSettings() {
        if (prefs.getBoolean(KEY_SECTION_SPLIT_MIGRATED, false)) return
        val editor = prefs.edit().putBoolean(KEY_SECTION_SPLIT_MIGRATED, true)
        copySharedSectionToIdeas(editor, overwrite = false)
        editor.apply()
    }

    private fun copySharedSectionToIdeas(
        editor: SharedPreferences.Editor,
        overwrite: Boolean
    ) {
        SHARED_TO_IDEAS_KEYS.forEach { (shared, ideas) ->
            if (!prefs.contains(shared)) return@forEach
            if (!overwrite && prefs.contains(ideas)) return@forEach
            when (val value = prefs.all[shared]) {
                is String -> editor.putString(ideas, value)
                is Boolean -> editor.putBoolean(ideas, value)
                is Int -> editor.putInt(ideas, value)
                is Long -> editor.putLong(ideas, value)
                is Float -> editor.putFloat(ideas, value)
                else -> Unit
            }
        }
    }

    // ---------- whole-store snapshot, for backup ----------

    /**
     * Every stored setting as typed values (String, Boolean, Int, Long, Float or Set<String>),
     * ready for the backup file. Nothing is filtered out: a setting this build does not know
     * still round-trips through a backup.
     */
    /**
     * App-file paths (`images/…`, `attachments/…`) that settings still point
     * at: the Notes/Ideas default covers (shared by path with every document
     * created from them), external section backgrounds, page-default
     * background images, saved-theme backgrounds, and any future key of the
     * same kind. File deletion must never take one of these, even when the
     * last document using it is deleted.
     *
     * Scans every stored string value rather than naming keys, so nested
     * values (a theme's background inside its JSON) and keys added later are
     * covered without updating this list. A path merely mentioned in a
     * setting is kept — a leaked file, never a broken default.
     */
    fun protectedFilePaths(): Set<String> {
        val found = mutableSetOf<String>()
        fun collect(text: String) {
            // A value that IS a path (default cover, background) is kept
            // whole, spaces and all; extraction covers paths nested inside
            // a larger value (a saved theme's JSON).
            val trimmed = text.trim()
            if (com.blife_os.bisto.core.FileReferences.isAppFile(trimmed)) {
                found += trimmed
            }
            found += com.blife_os.bisto.core.FileReferences.extract(text)
        }
        prefs.all.values.forEach { value ->
            when (value) {
                is String -> collect(value)
                is Set<*> -> value.filterIsInstance<String>().forEach { collect(it) }
                else -> Unit
            }
        }
        return found
    }

    fun exportAll(): Map<String, Any?> =
        prefs.all.entries.mapNotNull { (key, value) ->
            when (value) {
                is String, is Boolean, is Int, is Long, is Float -> key to value
                is Set<*> -> key to value.filterIsInstance<String>().toSet()
                else -> null
            }
        }.toMap()

    /**
     * Replaces the whole store with a backup's settings and re-reads every StateFlow, so the
     * app paints with the restored values immediately. Replace, not merge: a key absent from
     * the backup was absent when the backup was made. Values of unsupported types are skipped,
     * a null value removes its key. A restored legacy page look is folded into the default
     * look exactly as on first read.
     */
    fun importAll(values: Map<String, Any?>) {
        val editor = prefs.edit().clear()
        values.forEach { (key, value) ->
            when (value) {
                null -> Unit
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                else -> Unit
            }
        }
        check(editor.commit()) { "restoring preferences failed" }
        migrateLegacyPageStyle()
        migrateSharedSectionSettings()
        refreshAll()
    }

    /** Re-reads every exposed StateFlow from the store, after an import replaced it. */
    private fun refreshAll() {
        _features.value = readFeatures()
        _oneThing.value = readOneThing()
        _theme.value = readTheme()
        _profile.value = readProfile()
        _profileDisplay.value = ProfileDisplay(
            showDate = prefs.getBoolean(KEY_PROFILE_SHOW_DATE, true),
            showHijri = prefs.getBoolean(KEY_PROFILE_SHOW_HIJRI, true),
            showBirthday = prefs.getBoolean(KEY_PROFILE_SHOW_BIRTHDAY, true)
        )
        _look.value = com.blife_os.bisto.core.Looks.decode(prefs.getString(KEY_LOOK, null))
        _looks.value = com.blife_os.bisto.core.Looks.decodeSaved(prefs.getString(KEY_LOOKS, null))
        _pet.value = readPet()
        _petCorner.value = readPetCorner()
        _notesBar.value = EditorToolbarModel.decode(
            prefs.getString(KEY_NOTES_BAR, null), EditorToolbarModel.notesDefault
        )
        _ideasBar.value = EditorToolbarModel.decode(
            prefs.getString(KEY_IDEAS_BAR, null), EditorToolbarModel.ideasDefault
        )
        _sheetThemes.value =
            com.blife_os.bisto.core.SheetThemes.savedThemes(prefs.getString(KEY_SHEET_THEMES, null))
        _sheetTheme.value =
            com.blife_os.bisto.core.SheetThemes.decode(prefs.getString(KEY_SHEET_THEME, null))
        _pageSwipeEnabled.value = prefs.getBoolean(KEY_PAGE_SWIPE, true)
        _pageMarginDp.value = com.blife_os.bisto.core.NotesSettings.clampMarginDp(
            intPref(KEY_PAGE_MARGIN, com.blife_os.bisto.core.NotesSettings.DEFAULT_MARGIN_DP)
        )
        _lineSpacing.value = com.blife_os.bisto.core.NotesSettings.clampLineSpacing(
            floatPref(
                KEY_LINE_SPACING, com.blife_os.bisto.core.NotesSettings.DEFAULT_LINE_SPACING
            )
        )
        _toolbarCompact.value = prefs.getBoolean(KEY_TOOLBAR_COMPACT, false)
        _pageAnimations.value = prefs.getBoolean(KEY_PAGE_ANIMATIONS, true)
        _ideasView.value = runCatching {
            IdeasView.valueOf(prefs.getString(KEY_IDEAS_VIEW, IdeasView.LIST.name)!!)
        }.getOrDefault(IdeasView.LIST)
        _pageDefaults.value = readPageDefaults(ideas = false)
        _ideasPageDefaults.value = readPageDefaults(ideas = true)
        _historySettings.value = readHistorySettings()
        _notesPage.value = readPage(KEY_NOTES_PAGE, PageStyle())
        _ideasPage.value = readPage(KEY_IDEAS_PAGE, PageStyle())
        _ideaFullOverrides.value =
            prefs.getStringSet(KEY_IDEA_FULL_OVERRIDES, emptySet())?.toSet() ?: emptySet()
        _pageMovingMode.value =
            com.blife_os.bisto.core.PageMovingMode.fromKey(prefs.getString(KEY_PAGE_MOVING, null))
        _transitionStyle.value =
            com.blife_os.bisto.core.TransitionStyle.fromKey(prefs.getString(KEY_TRANSITION_STYLE, null))
        _transitionSpeed.value =
            com.blife_os.bisto.core.TransitionSpeed.fromKey(prefs.getString(KEY_TRANSITION_SPEED, null))
        _notesExternalColor.value =
            com.blife_os.bisto.core.BlifeColor.normalize(prefs.getString(KEY_NOTES_EXTERNAL_COLOR, null))
        _notesExternalImage.value =
            prefs.getString(KEY_NOTES_EXTERNAL_IMAGE, null)?.takeIf { it.isNotBlank() }
        _topToolbarColor.value =
            com.blife_os.bisto.core.BlifeColor.normalize(prefs.getString(KEY_TOP_TOOLBAR_COLOR, null))
        _toolbarColor.value =
            com.blife_os.bisto.core.BlifeColor.normalize(prefs.getString(KEY_TOOLBAR_COLOR, null))
        _toolbarIconSize.value =
            com.blife_os.bisto.core.ToolbarIconSize.fromKey(prefs.getString(KEY_TOOLBAR_ICON_SIZE, null))
        _confirmDelete.value = prefs.getBoolean(KEY_CONFIRM_DELETE, true)
        _pageTemplate.value =
            com.blife_os.bisto.core.PageTemplate.fromKey(prefs.getString(KEY_PAGE_TEMPLATE, null))
        _defaultIcon.value = prefs.getString(KEY_DEFAULT_ICON, null).orEmpty()
        _defaultCover.value =
            prefs.getString(KEY_DEFAULT_COVER, null)?.takeIf { it.isNotBlank() }
        _colorRecent.value =
            com.blife_os.bisto.core.BlifeColor.decodeRecent(prefs.getString(KEY_COLOR_RECENT, null))
        _colorSaved.value =
            com.blife_os.bisto.core.BlifeColor.decodeSaved(prefs.getString(KEY_COLOR_SAVED, null))
        _colorPalettes.value =
            com.blife_os.bisto.core.Palettes.decode(prefs.getString(KEY_COLOR_PALETTES, null))
        _smartColors.value = readSmartColors()
        _tableDefaultStyle.value = com.blife_os.bisto.core.Tables.decodeTableStyle(
            prefs.getString(KEY_TABLE_DEFAULT_STYLE, null)
        )
        _savedTableStyles.value = com.blife_os.bisto.core.Tables.decodeTableStyles(
            prefs.getString(KEY_TABLE_SAVED_STYLES, null)
        )
        _notesThemes.value = readNotesThemes()
        _todoDefaults.value =
            com.blife_os.bisto.core.TodoDefaultsCodec.decode(prefs.getString(KEY_TODO_DEFAULTS, null))
        _todoLists.value =
            com.blife_os.bisto.core.TodoDefaultsCodec.decodeLists(prefs.getString(KEY_TODO_LISTS, null))
        _themeCategories.value =
            com.blife_os.bisto.core.NotesThemes.decodeStoredCategories(
                prefs.getString(KEY_THEME_CATEGORIES, null)
            )
        _ideasPageSwipeEnabled.value = prefs.getBoolean(KEY_IDEAS_PAGE_SWIPE, true)
        _ideasPageMarginDp.value =
            com.blife_os.bisto.core.NotesSettings.clampMarginDp(
                intPref(
                    KEY_IDEAS_PAGE_MARGIN,
                    com.blife_os.bisto.core.NotesSettings.DEFAULT_MARGIN_DP
                )
            )
        _ideasLineSpacing.value =
            com.blife_os.bisto.core.NotesSettings.clampLineSpacing(
                floatPref(
                    KEY_IDEAS_LINE_SPACING,
                    com.blife_os.bisto.core.NotesSettings.DEFAULT_LINE_SPACING
                )
            )
        _ideasToolbarCompact.value =
            prefs.getBoolean(KEY_IDEAS_TOOLBAR_COMPACT, false)
        _ideasPageAnimations.value =
            prefs.getBoolean(KEY_IDEAS_PAGE_ANIMATIONS, true)
        _ideasPageMovingMode.value =
            com.blife_os.bisto.core.PageMovingMode.fromKey(
                prefs.getString(KEY_IDEAS_PAGE_MOVING, null)
            )
        _ideasTransitionStyle.value =
            com.blife_os.bisto.core.TransitionStyle.fromKey(
                prefs.getString(KEY_IDEAS_TRANSITION_STYLE, null)
            )
        _ideasTransitionSpeed.value =
            com.blife_os.bisto.core.TransitionSpeed.fromKey(
                prefs.getString(KEY_IDEAS_TRANSITION_SPEED, null)
            )
        _ideasExternalColor.value =
            com.blife_os.bisto.core.BlifeColor.normalize(
                prefs.getString(KEY_IDEAS_EXTERNAL_COLOR, null)
            )
        _ideasExternalImage.value =
            prefs.getString(KEY_IDEAS_EXTERNAL_IMAGE, null)
                ?.takeIf { it.isNotBlank() }
        _ideasTopToolbarColor.value =
            com.blife_os.bisto.core.BlifeColor.normalize(
                prefs.getString(KEY_IDEAS_TOP_TOOLBAR_COLOR, null)
            )
        _ideasToolbarColor.value =
            com.blife_os.bisto.core.BlifeColor.normalize(
                prefs.getString(KEY_IDEAS_TOOLBAR_COLOR, null)
            )
        _ideasToolbarIconSize.value =
            com.blife_os.bisto.core.ToolbarIconSize.fromKey(
                prefs.getString(KEY_IDEAS_TOOLBAR_ICON_SIZE, null)
            )
        _ideasConfirmDelete.value =
            prefs.getBoolean(KEY_IDEAS_CONFIRM_DELETE, true)
        _ideasPageTemplate.value =
            com.blife_os.bisto.core.PageTemplate.fromKey(
                prefs.getString(KEY_IDEAS_PAGE_TEMPLATE, null)
            )
        _ideasDefaultIcon.value =
            prefs.getString(KEY_IDEAS_DEFAULT_ICON, null).orEmpty()
        _ideasDefaultCover.value =
            prefs.getString(KEY_IDEAS_DEFAULT_COVER, null)
                ?.takeIf { it.isNotBlank() }
        _notesEditorAssist.value =
            com.blife_os.bisto.core.EditorAssistSettings.decode(
                prefs.getString(KEY_NOTES_EDITOR_ASSIST, null)
            )
        _ideasEditorAssist.value =
            com.blife_os.bisto.core.EditorAssistSettings.decode(
                prefs.getString(KEY_IDEAS_EDITOR_ASSIST, null)
            )
        _notesInteractions.value =
            com.blife_os.bisto.core.InteractionSettings.decode(
                prefs.getString(KEY_NOTES_INTERACTIONS, null)
            )
        _ideasInteractions.value =
            com.blife_os.bisto.core.InteractionSettings.decode(
                prefs.getString(KEY_IDEAS_INTERACTIONS, null)
            )
        _notesReadingMood.value =
            com.blife_os.bisto.core.ReadingMoodSettings.decode(
                prefs.getString(KEY_NOTES_READING_MOOD, null)
            )
        _ideasReadingMood.value =
            com.blife_os.bisto.core.ReadingMoodSettings.decode(
                prefs.getString(KEY_IDEAS_READING_MOOD, null)
            )
        _navConfig.value =
            com.blife_os.bisto.core.engines.navigation.NavigationConfig.decode(
                prefs.getString(KEY_NAV_CONFIG, null)
            )
        _settingsProfiles.value =
            com.blife_os.bisto.core.engines.settings.SettingsProfile.decodeAll(
                prefs.getString(KEY_SETTINGS_PROFILES, null)
            )
        _mainState.value =
            com.blife_os.bisto.core.engines.main.MainReturnState.decode(
                prefs.getString(KEY_MAIN_STATE, null)
            )
        _clockSettings.value = readClockSettings()
        _colorRoleRules.value =
            com.blife_os.bisto.core.engines.design.ColorRoleRules.decode(
                prefs.getString(KEY_COLOR_ROLE_RULES, null)
            )
        _appTimeSettings.value = readAppTimeSettings()
        _appTimeLog.value =
            com.blife_os.bisto.core.engines.design.AppTimeLog.decode(
                prefs.getString(KEY_APP_TIME_LOG, null)
            )
        _surfaceSettings.value = readSurfaceSettings()
    }

    fun setPetCorner(corner: PetCorner) {
        prefs.edit().putString(KEY_PET_CORNER, corner.name).apply()
        _petCorner.value = corner
    }

    private fun readPet(): PetChoice = runCatching {
        PetChoice.valueOf(prefs.getString(KEY_PET, PetChoice.NONE.name)!!)
    }.getOrDefault(PetChoice.NONE)

    private fun readPetCorner(): PetCorner = runCatching {
        PetCorner.valueOf(prefs.getString(KEY_PET_CORNER, PetCorner.BOTTOM_END.name)!!)
    }.getOrDefault(PetCorner.BOTTOM_END)

    fun updateProfile(next: Profile) {
        prefs.edit()
            .putString(KEY_PROFILE_NAME, next.name)
            .putString(KEY_PROFILE_EMOJI, next.emoji)
            .putString(KEY_PROFILE_TAGLINE, next.tagline)
            .putString(KEY_PROFILE_AVATAR, next.avatarUri)
            .putString(KEY_PROFILE_NICKNAME, next.nickname)
            .putString(KEY_PROFILE_BIRTHDAY, next.birthday)
            .putString(KEY_PROFILE_CLOUDS, next.clouds)
            .putString(KEY_PROFILE_PHONES, next.phones)
            .putString(KEY_PROFILE_EMAILS, next.emails)
            .putString(KEY_PROFILE_LINKS, next.links)
            .apply()
        _profile.value = next
    }

    /** The three switches on his own profile. Each one leaves the other two alone. */
    fun updateProfileDisplay(block: (ProfileDisplay) -> ProfileDisplay) {
        val next = block(_profileDisplay.value)
        prefs.edit()
            .putBoolean(KEY_PROFILE_SHOW_DATE, next.showDate)
            .putBoolean(KEY_PROFILE_SHOW_HIJRI, next.showHijri)
            .putBoolean(KEY_PROFILE_SHOW_BIRTHDAY, next.showBirthday)
            .apply()
        _profileDisplay.value = next
    }

    // ---------- looks ----------
    //
    // A look is every colour plus the corners, the shadows and the speed of the small movements.
    // The app is painted with the current one; the saved ones are his own, kept by name.

    fun setLook(look: com.blife_os.bisto.core.Look) {
        prefs.edit().putString(KEY_LOOK, com.blife_os.bisto.core.Looks.encode(look)).apply()
        _look.value = look
    }

    fun saveLook(look: com.blife_os.bisto.core.Look) {
        val next = com.blife_os.bisto.core.Looks.withSaved(_looks.value, look)
        prefs.edit().putString(KEY_LOOKS, com.blife_os.bisto.core.Looks.encodeSaved(next)).apply()
        _looks.value = next
        setLook(look)
    }

    fun deleteLook(name: String) {
        val next = com.blife_os.bisto.core.Looks.without(_looks.value, name)
        prefs.edit().putString(KEY_LOOKS, com.blife_os.bisto.core.Looks.encodeSaved(next)).apply()
        _looks.value = next
        if (_look.value.name.equals(name, ignoreCase = true)) setLook(com.blife_os.bisto.core.Look.DEFAULT)
    }

    fun updateTheme(block: (ThemeSettings) -> ThemeSettings) {
        val next = block(_theme.value)
        prefs.edit()
            .putBoolean(KEY_THEME_SCHEDULE, next.scheduleEnabled)
            .putString(KEY_THEME_SLOTS, ThemeSchedule.encode(next.slots))
            .putString(KEY_THEME_PINNED_MODE, next.pinnedMode.name)
            .putString(KEY_THEME_PINNED_ACCENT, next.pinnedAccent.name)
            .putBoolean(KEY_THEME_SUN, next.followSun)
            .putFloat(KEY_THEME_LATITUDE, next.latitude.toFloat())
            .putFloat(KEY_THEME_LONGITUDE, next.longitude.toFloat())
            .putBoolean(KEY_THEME_DIM, next.nightDim)
            .apply()
        _theme.value = next
    }

    /**
     * Ideas promoted from a legacy checklist-only to-do list to a full idea,
     * by stable id. Their kind column already says FULL — the same value the
     * old to-do creation wrote — so this marker is what stops the legacy
     * to-do guess (core/IdeaInterfaces) from reopening them as to-do lists.
     * Backup carries it with every other preference (exportAll is generic),
     * and refreshAll re-reads it after a restore, so a promoted idea stays
     * a full idea across backup → wipe → restore.
     */
    private val _ideaFullOverrides = MutableStateFlow(
        prefs.getStringSet(KEY_IDEA_FULL_OVERRIDES, emptySet())?.toSet() ?: emptySet()
    )
    val ideaFullOverrides: StateFlow<Set<String>> = _ideaFullOverrides.asStateFlow()

    fun setIdeaFullOverride(stableId: String, on: Boolean) {
        if (stableId.isBlank()) return
        val next = if (on) _ideaFullOverrides.value + stableId
        else _ideaFullOverrides.value - stableId
        prefs.edit().putStringSet(KEY_IDEA_FULL_OVERRIDES, next).apply()
        _ideaFullOverrides.value = next
    }

    private fun readProfile(): Profile = Profile(
        name = prefs.getString(KEY_PROFILE_NAME, "") ?: "",
        emoji = prefs.getString(KEY_PROFILE_EMOJI, null) ?: "\uD83D\uDE3C",
        tagline = prefs.getString(KEY_PROFILE_TAGLINE, "") ?: "",
        avatarUri = prefs.getString(KEY_PROFILE_AVATAR, null),
        nickname = prefs.getString(KEY_PROFILE_NICKNAME, "") ?: "",
        birthday = prefs.getString(KEY_PROFILE_BIRTHDAY, "") ?: "",
        clouds = prefs.getString(KEY_PROFILE_CLOUDS, "") ?: "",
        phones = prefs.getString(KEY_PROFILE_PHONES, "") ?: "",
        emails = prefs.getString(KEY_PROFILE_EMAILS, "") ?: "",
        links = prefs.getString(KEY_PROFILE_LINKS, "") ?: ""
    )

    private fun readFeatures(): Map<Feature, Boolean> =
        Feature.entries.associateWith { prefs.getBoolean(it.key, it.defaultOn) }

    private fun readOneThing(): PinnedTask? {
        val id = prefs.getLong(KEY_ONE_THING_ID, 0L)
        val day = prefs.getLong(KEY_ONE_THING_DAY, 0L)
        if (id == 0L || day == 0L) return null
        return PinnedTask(id, LocalDate.ofEpochDay(day))
    }

    private fun readTheme(): ThemeSettings {
        val slots = ThemeSchedule.decode(prefs.getString(KEY_THEME_SLOTS, "") ?: "")
        return ThemeSettings(
            scheduleEnabled = prefs.getBoolean(KEY_THEME_SCHEDULE, false),
            slots = slots.ifEmpty { ThemeSchedule.defaultSlots() },
            pinnedMode = runCatching {
                ThemeMode.valueOf(prefs.getString(KEY_THEME_PINNED_MODE, ThemeMode.DARK.name)!!)
            }.getOrDefault(ThemeMode.DARK),
            pinnedAccent = runCatching {
                AccentChoice.valueOf(prefs.getString(KEY_THEME_PINNED_ACCENT, AccentChoice.BLUE.name)!!)
            }.getOrDefault(AccentChoice.SILVER),
            followSun = prefs.getBoolean(KEY_THEME_SUN, false),
            latitude = prefs.getFloat(KEY_THEME_LATITUDE, 30.04f).toDouble(),
            longitude = prefs.getFloat(KEY_THEME_LONGITUDE, 31.24f).toDouble(),
            nightDim = prefs.getBoolean(KEY_THEME_DIM, false)
        )
    }

    private companion object {
        /**
         * Marker a settings-backup file carries once Notes/Ideas stores are
         * separate (written as the file's version by the exporter, surfaced
         * under this key by the parser). Its absence marks a pre-split file
         * whose shared keys fold into Ideas on restore.
         */
        const val SETTINGS_BACKUP_SPLIT_MARKER = "_section_split"

        /** Settings keys read as Float / Int, for restore type coercion. */
        val FLOAT_SETTINGS_KEYS: Set<String> = setOf(
            "page_default_size", "ideas_page_default_size",
            "notes_line_spacing", "ideas_line_spacing",
            "page_default_heading_scale", "ideas_page_default_heading_scale"
        )
        val INT_SETTINGS_KEYS: Set<String> = setOf(
            "notes_page_margin_dp", "ideas_page_margin_dp"
        )

        /** Keys the Notes-settings backup/reset paths may touch (spec §9.7). */
        val NOTES_SETTINGS_KEYS: Set<String> = setOf(
            "page_default_paper", "page_default_background", "page_default_ink",
            "page_default_size", "page_default_font", "page_default_margin_color",
            "page_default_bg_image", "page_default_alignment",
            "page_default_heading_scale", "page_default_accent_color",
            "page_nav", "page_separator", "page_swipe_enabled",
            "notes_page_margin_dp", "notes_line_spacing", "notes_toolbar_compact",
            "notes_page_animations", "notes_page_moving", "notes_transition_style",
            "notes_transition_speed", "notes_external_color", "notes_external_image",
            "notes_toolbar_color", "notes_top_toolbar_color", "notes_toolbar_icon_size", "notes_confirm_delete",
            "notes_page_template", "notes_bar", "ideas_bar", "todo_defaults",
            "notes_default_icon", "notes_default_cover",
            "ideas_default_icon", "ideas_default_cover",
            "notes_editor_assist", "ideas_editor_assist",
            "notes_interactions", "ideas_interactions",
            "notes_reading_mood", "ideas_reading_mood",
            "ideas_page_default_paper", "ideas_page_default_background",
            "ideas_page_default_ink", "ideas_page_default_size",
            "ideas_page_default_font", "ideas_page_default_margin_color",
            "ideas_page_default_bg_image", "ideas_page_default_alignment",
            "ideas_page_default_heading_scale", "ideas_page_default_accent_color",
            "ideas_page_nav", "ideas_page_separator", "ideas_page_swipe_enabled",
            "ideas_page_margin_dp", "ideas_line_spacing",
            "ideas_toolbar_compact", "ideas_page_animations",
            "ideas_page_moving", "ideas_transition_style",
            "ideas_transition_speed", "ideas_external_color",
            "ideas_external_image", "ideas_toolbar_color",
            "ideas_top_toolbar_color", "ideas_toolbar_icon_size",
            "ideas_confirm_delete", "ideas_page_template",
            "smart_color_suggestions", "smart_color_contrast_warnings",
            "smart_color_default_palette", "table_default_style"
        )

        /** Formerly shared key -> its Ideas counterpart, for the split. */
        val SHARED_TO_IDEAS_KEYS: List<Pair<String, String>> = listOf(
            "page_default_paper" to "ideas_page_default_paper",
            "page_default_background" to "ideas_page_default_background",
            "page_default_ink" to "ideas_page_default_ink",
            "page_default_size" to "ideas_page_default_size",
            "page_default_font" to "ideas_page_default_font",
            "page_default_margin_color" to "ideas_page_default_margin_color",
            "page_default_bg_image" to "ideas_page_default_bg_image",
            "page_default_alignment" to "ideas_page_default_alignment",
            "page_default_heading_scale" to "ideas_page_default_heading_scale",
            "page_default_accent_color" to "ideas_page_default_accent_color",
            "page_nav" to "ideas_page_nav",
            "page_separator" to "ideas_page_separator",
            "page_swipe_enabled" to "ideas_page_swipe_enabled",
            "notes_page_margin_dp" to "ideas_page_margin_dp",
            "notes_line_spacing" to "ideas_line_spacing",
            "notes_toolbar_compact" to "ideas_toolbar_compact",
            "notes_page_animations" to "ideas_page_animations",
            "notes_page_moving" to "ideas_page_moving",
            "notes_transition_style" to "ideas_transition_style",
            "notes_transition_speed" to "ideas_transition_speed",
            "notes_external_color" to "ideas_external_color",
            "notes_external_image" to "ideas_external_image",
            "notes_toolbar_color" to "ideas_toolbar_color",
            "notes_top_toolbar_color" to "ideas_top_toolbar_color",
            "notes_toolbar_icon_size" to "ideas_toolbar_icon_size",
            "notes_confirm_delete" to "ideas_confirm_delete",
            "notes_page_template" to "ideas_page_template",
            "notes_default_icon" to "ideas_default_icon",
            "notes_default_cover" to "ideas_default_cover",
            "notes_editor_assist" to "ideas_editor_assist",
            "notes_interactions" to "ideas_interactions",
            "notes_reading_mood" to "ideas_reading_mood"
        )
        const val KEY_ONE_THING_ID = "one_thing_task_id"
        const val KEY_ONE_THING_DAY = "one_thing_day"
        const val KEY_THEME_SCHEDULE = "theme_schedule_enabled"
        const val KEY_THEME_SLOTS = "theme_slots"
        const val KEY_THEME_PINNED_MODE = "theme_pinned_mode"
        const val KEY_THEME_PINNED_ACCENT = "theme_pinned_accent"
        const val KEY_PAGE_PAPER = "page_default_paper"
        const val KEY_PAGE_BACKGROUND = "page_default_background"
        const val KEY_PAGE_INK = "page_default_ink"
        const val KEY_PAGE_SIZE = "page_default_size"
        const val KEY_PAGE_FONT = "page_default_font"
        const val KEY_PAGE_NAV = "page_nav"
        const val KEY_PAGE_SEPARATOR = "page_separator"
        const val KEY_PAGE_SWIPE = "page_swipe_enabled"
        const val KEY_PAGE_MARGIN = "notes_page_margin_dp"
        const val KEY_LINE_SPACING = "notes_line_spacing"
        const val KEY_TOOLBAR_COMPACT = "notes_toolbar_compact"
        const val KEY_PAGE_ANIMATIONS = "notes_page_animations"
        const val KEY_IDEAS_VIEW = "ideas_view_mode"
        const val KEY_HISTORY_ENABLED = "history_enabled"
        const val KEY_HISTORY_INTERVAL = "history_interval_minutes"
        const val KEY_HISTORY_MAX_VERSIONS = "history_max_versions"
        const val KEY_HISTORY_MAX_BYTES = "history_max_bytes"
        const val KEY_HISTORY_RETENTION_DAYS = "history_retention_days"
        const val KEY_PAGE_STYLE_MIGRATED = "page_style_migrated_v1"
        const val KEY_NOTES_BAR = "notes_bar"
        const val KEY_IDEAS_BAR = "ideas_bar"
        const val KEY_NOTES_PAGE = "notes_page"
        const val KEY_IDEAS_PAGE = "ideas_page"
        const val KEY_THEME_SUN = "theme_follow_sun"
        const val KEY_THEME_LATITUDE = "theme_latitude"
        const val KEY_THEME_LONGITUDE = "theme_longitude"
        const val KEY_THEME_DIM = "theme_night_dim"
        const val KEY_PROFILE_NAME = "profile_name"
        const val KEY_NAV_CONFIG = "nav_config"
        const val KEY_SETTINGS_PROFILES = "settings_profiles"
        const val KEY_MAIN_STATE = "main_state"
        const val KEY_CLOCK_SNOOZE_MINUTES = "clock_snooze_minutes"
        const val KEY_CLOCK_SNOOZE_MAX = "clock_snooze_max"
        const val KEY_CLOCK_GENTLE_WAKE = "clock_gentle_wake"
        const val KEY_CLOCK_GENTLE_RAMP = "clock_gentle_ramp_seconds"
        const val KEY_CLOCK_VIBRATE = "clock_vibrate"
        const val KEY_CLOCK_DEFAULT_TARGET = "clock_default_target"
        const val KEY_CLOCK_24H = "clock_use_24h"
        const val KEY_CLOCK_SHOW_NEXT = "clock_show_next_alarm"
        const val KEY_CLOCK_SOUND = "clock_alarm_sound"
        const val KEY_PROFILE_EMOJI = "profile_emoji"
        const val KEY_PROFILE_TAGLINE = "profile_tagline"
        const val KEY_PROFILE_AVATAR = "profile_avatar_uri"
        const val KEY_PROFILE_NICKNAME = "profile_nickname"
        const val KEY_PROFILE_BIRTHDAY = "profile_birthday"
        const val KEY_PROFILE_CLOUDS = "profile_clouds"
        const val KEY_PROFILE_PHONES = "profile_phones"
        const val KEY_PROFILE_EMAILS = "profile_emails"
        const val KEY_PROFILE_LINKS = "profile_links"
        const val KEY_PROFILE_SHOW_DATE = "profile_show_date"
        const val KEY_PROFILE_SHOW_HIJRI = "profile_show_hijri"
        const val KEY_PROFILE_SHOW_BIRTHDAY = "profile_show_birthday"
        const val KEY_LOOK = "look_current"
        const val KEY_LOOKS = "look_saved"
        const val KEY_PET = "pet_choice"
        const val KEY_PET_CORNER = "pet_corner"
        const val KEY_IDEA_FULL_OVERRIDES = "idea_full_overrides"
    private const val KEY_PAGE_MARGIN_COLOR = "page_default_margin_color"
    private const val KEY_PAGE_BG_IMAGE = "page_default_bg_image"
    private const val KEY_PAGE_ALIGNMENT = "page_default_alignment"
    private const val KEY_PAGE_HEADING_SCALE = "page_default_heading_scale"
    private const val KEY_PAGE_ACCENT = "page_default_accent_color"
    private const val KEY_PAGE_MOVING = "notes_page_moving"
    private const val KEY_TRANSITION_STYLE = "notes_transition_style"
    private const val KEY_TRANSITION_SPEED = "notes_transition_speed"
    private const val KEY_NOTES_EXTERNAL_COLOR = "notes_external_color"
    private const val KEY_NOTES_EXTERNAL_IMAGE = "notes_external_image"
    private const val KEY_TOOLBAR_COLOR = "notes_toolbar_color"
        const val KEY_TOP_TOOLBAR_COLOR = "notes_top_toolbar_color"
    private const val KEY_TOOLBAR_ICON_SIZE = "notes_toolbar_icon_size"
    private const val KEY_CONFIRM_DELETE = "notes_confirm_delete"
    private const val KEY_PAGE_TEMPLATE = "notes_page_template"
    private const val KEY_DEFAULT_ICON = "notes_default_icon"
    private const val KEY_DEFAULT_COVER = "notes_default_cover"
    private const val KEY_COLOR_RECENT = "color_recent"
    private const val KEY_COLOR_SAVED = "color_saved"
    private const val KEY_COLOR_PALETTES = "color_palettes"
    private const val KEY_SMART_SUGGESTIONS = "smart_color_suggestions"
    private const val KEY_SMART_CONTRAST_WARNINGS = "smart_color_contrast_warnings"
    private const val KEY_SMART_DEFAULT_PALETTE = "smart_color_default_palette"
    private const val KEY_TABLE_DEFAULT_STYLE = "table_default_style"
    private const val KEY_TABLE_SAVED_STYLES = "table_saved_styles"
    private const val KEY_NOTES_THEMES = "notes_themes_saved"
    private const val KEY_TODO_DEFAULTS = "todo_defaults"
    private const val KEY_TODO_LISTS = "todo_list_configs"
    private const val KEY_SHEET_THEMES = "sheet_themes"
    private const val KEY_SHEET_THEME = "sheet_theme_default"
    private const val KEY_THEME_CATEGORIES = "notes_theme_categories"
    private const val KEY_SECTION_SPLIT_MIGRATED = "section_split_migrated_v1"
    private const val KEY_IDEAS_PAGE_PAPER = "ideas_page_default_paper"
    private const val KEY_IDEAS_PAGE_BACKGROUND = "ideas_page_default_background"
    private const val KEY_IDEAS_PAGE_INK = "ideas_page_default_ink"
    private const val KEY_IDEAS_PAGE_SIZE = "ideas_page_default_size"
    private const val KEY_IDEAS_PAGE_FONT = "ideas_page_default_font"
    private const val KEY_IDEAS_PAGE_MARGIN_COLOR =
        "ideas_page_default_margin_color"
    private const val KEY_IDEAS_PAGE_BG_IMAGE = "ideas_page_default_bg_image"
    private const val KEY_IDEAS_PAGE_ALIGNMENT = "ideas_page_default_alignment"
    private const val KEY_IDEAS_PAGE_HEADING_SCALE =
        "ideas_page_default_heading_scale"
    private const val KEY_IDEAS_PAGE_ACCENT = "ideas_page_default_accent_color"
    private const val KEY_IDEAS_PAGE_NAV = "ideas_page_nav"
    private const val KEY_IDEAS_PAGE_SEPARATOR = "ideas_page_separator"
    private const val KEY_IDEAS_PAGE_SWIPE = "ideas_page_swipe_enabled"
    private const val KEY_IDEAS_PAGE_MARGIN = "ideas_page_margin_dp"
    private const val KEY_IDEAS_LINE_SPACING = "ideas_line_spacing"
    private const val KEY_IDEAS_TOOLBAR_COMPACT = "ideas_toolbar_compact"
    private const val KEY_IDEAS_PAGE_ANIMATIONS = "ideas_page_animations"
    private const val KEY_IDEAS_PAGE_MOVING = "ideas_page_moving"
    private const val KEY_IDEAS_TRANSITION_STYLE = "ideas_transition_style"
    private const val KEY_IDEAS_TRANSITION_SPEED = "ideas_transition_speed"
    private const val KEY_IDEAS_EXTERNAL_COLOR = "ideas_external_color"
    private const val KEY_IDEAS_EXTERNAL_IMAGE = "ideas_external_image"
    private const val KEY_IDEAS_TOOLBAR_COLOR = "ideas_toolbar_color"
    private const val KEY_IDEAS_TOP_TOOLBAR_COLOR = "ideas_top_toolbar_color"
    private const val KEY_IDEAS_TOOLBAR_ICON_SIZE = "ideas_toolbar_icon_size"
    private const val KEY_IDEAS_CONFIRM_DELETE = "ideas_confirm_delete"
    private const val KEY_IDEAS_PAGE_TEMPLATE = "ideas_page_template"
    private const val KEY_IDEAS_DEFAULT_ICON = "ideas_default_icon"
    private const val KEY_IDEAS_DEFAULT_COVER = "ideas_default_cover"
    private const val KEY_NOTES_EDITOR_ASSIST = "notes_editor_assist"
    private const val KEY_IDEAS_EDITOR_ASSIST = "ideas_editor_assist"
    private const val KEY_NOTES_INTERACTIONS = "notes_interactions"
    private const val KEY_IDEAS_INTERACTIONS = "ideas_interactions"
    private const val KEY_NOTES_READING_MOOD = "notes_reading_mood"
    private const val KEY_IDEAS_READING_MOOD = "ideas_reading_mood"
    private const val KEY_COLOR_ROLE_RULES = "color_role_rules"
    private const val KEY_APP_TIME_RECORDING = "app_time_recording_enabled"
    private const val KEY_APP_TIME_SUMMARY = "app_time_show_in_summary"
    private const val KEY_APP_TIME_LOG = "app_time_log"
    private const val KEY_SURFACE_WIDGETS = "surface_widgets_enabled"
    private const val KEY_SURFACE_SHARE = "surface_share_target_enabled"
    private const val KEY_SURFACE_SHORTCUTS = "surface_dynamic_shortcuts_enabled"
    private const val KEY_SURFACE_GLANCE = "surface_lock_glance_enabled"
    private const val KEY_SHORTCUT_SECTIONS = "shortcut_section_ids"
    }
}
