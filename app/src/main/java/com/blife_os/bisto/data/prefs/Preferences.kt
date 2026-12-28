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

    private val _features = MutableStateFlow(readFeatures())
    val features: StateFlow<Map<Feature, Boolean>> = _features.asStateFlow()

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

    // Notes/Ideas-wide editor settings (Step 6 full-screen settings). Defaults are exactly
    // how the editor behaved before these existed: 18dp margin, 1.5 line spacing, the
    // regular toolbar height, page-turn animation on (still scaled by the system animator
    // setting, so animations-off stays instant). Stored values are snapped to the offered
    // choices by core NotesSettings, so a restored backup can never break layout.
    private val _pageMarginDp = MutableStateFlow(
        com.blife_os.bisto.core.NotesSettings.clampMarginDp(
            prefs.getInt(KEY_PAGE_MARGIN, com.blife_os.bisto.core.NotesSettings.DEFAULT_MARGIN_DP)
        )
    )
    val pageMarginDp: StateFlow<Int> = _pageMarginDp.asStateFlow()

    fun setPageMarginDp(dp: Int) {
        val fixed = com.blife_os.bisto.core.NotesSettings.clampMarginDp(dp)
        prefs.edit().putInt(KEY_PAGE_MARGIN, fixed).apply()
        _pageMarginDp.value = fixed
    }

    private val _lineSpacing = MutableStateFlow(
        com.blife_os.bisto.core.NotesSettings.clampLineSpacing(
            prefs.getFloat(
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

    private val _toolbarCompact = MutableStateFlow(prefs.getBoolean(KEY_TOOLBAR_COMPACT, false))
    val toolbarCompact: StateFlow<Boolean> = _toolbarCompact.asStateFlow()

    fun setToolbarCompact(compact: Boolean) {
        prefs.edit().putBoolean(KEY_TOOLBAR_COMPACT, compact).apply()
        _toolbarCompact.value = compact
    }

    private val _pageAnimations = MutableStateFlow(prefs.getBoolean(KEY_PAGE_ANIMATIONS, true))
    val pageAnimations: StateFlow<Boolean> = _pageAnimations.asStateFlow()

    fun setPageAnimations(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAGE_ANIMATIONS, enabled).apply()
        _pageAnimations.value = enabled
    }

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

    private val _pageDefaults = MutableStateFlow(readPageDefaults())
    val pageDefaults: StateFlow<com.blife_os.bisto.core.PageDefaults.Document> = _pageDefaults.asStateFlow()

    fun updatePageDefaults(block: (com.blife_os.bisto.core.PageDefaults.Document) -> com.blife_os.bisto.core.PageDefaults.Document) {
        val next = block(_pageDefaults.value)
        prefs.edit()
            .putString(KEY_PAGE_PAPER, next.look.paper)
            .putString(KEY_PAGE_BACKGROUND, next.look.background.orEmpty())
            .putString(KEY_PAGE_INK, next.look.ink)
            .putFloat(KEY_PAGE_SIZE, next.look.fontSp)
            .putString(KEY_PAGE_FONT, next.look.font)
            .putString(KEY_PAGE_NAV, next.nav.name)
            .putString(KEY_PAGE_SEPARATOR, next.separator.name)
            .apply()
        _pageDefaults.value = next
    }

    private fun readPageDefaults(): com.blife_os.bisto.core.PageDefaults.Document {
        val look = com.blife_os.bisto.core.PageLook(
            paper = prefs.getString(KEY_PAGE_PAPER, null) ?: com.blife_os.bisto.core.PaperStyle.RULED.key,
            background = prefs.getString(KEY_PAGE_BACKGROUND, null)?.takeIf { it.isNotBlank() },
            ink = prefs.getString(KEY_PAGE_INK, null) ?: "auto",
            fontSp = prefs.getFloat(KEY_PAGE_SIZE, 16f).takeIf { it.isFinite() && it > 0f } ?: 16f,
            font = prefs.getString(KEY_PAGE_FONT, null) ?: "sans"
        )
        val nav = runCatching {
            com.blife_os.bisto.core.PageNav.valueOf(
                prefs.getString(KEY_PAGE_NAV, com.blife_os.bisto.core.PageNav.HORIZONTAL.name)!!
            )
        }.getOrDefault(com.blife_os.bisto.core.PageNav.HORIZONTAL)
        val separator = runCatching {
            com.blife_os.bisto.core.PageSeparator.valueOf(
                prefs.getString(KEY_PAGE_SEPARATOR, com.blife_os.bisto.core.PageSeparator.VERTICAL.name)!!
            )
        }.getOrDefault(com.blife_os.bisto.core.PageSeparator.VERTICAL)
        return com.blife_os.bisto.core.PageDefaults.Document(look = look, nav = nav, separator = separator)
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

    // ---------- whole-store snapshot, for backup ----------

    /**
     * Every stored setting as typed values (String, Boolean, Int, Long, Float or Set<String>),
     * ready for the backup file. Nothing is filtered out: a setting this build does not know
     * still round-trips through a backup.
     */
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
            prefs.getInt(KEY_PAGE_MARGIN, com.blife_os.bisto.core.NotesSettings.DEFAULT_MARGIN_DP)
        )
        _lineSpacing.value = com.blife_os.bisto.core.NotesSettings.clampLineSpacing(
            prefs.getFloat(
                KEY_LINE_SPACING, com.blife_os.bisto.core.NotesSettings.DEFAULT_LINE_SPACING
            )
        )
        _toolbarCompact.value = prefs.getBoolean(KEY_TOOLBAR_COMPACT, false)
        _pageAnimations.value = prefs.getBoolean(KEY_PAGE_ANIMATIONS, true)
        _ideasView.value = runCatching {
            IdeasView.valueOf(prefs.getString(KEY_IDEAS_VIEW, IdeasView.LIST.name)!!)
        }.getOrDefault(IdeasView.LIST)
        _pageDefaults.value = readPageDefaults()
        _historySettings.value = readHistorySettings()
        _notesPage.value = readPage(KEY_NOTES_PAGE, PageStyle())
        _ideasPage.value = readPage(KEY_IDEAS_PAGE, PageStyle())
        _ideaFullOverrides.value =
            prefs.getStringSet(KEY_IDEA_FULL_OVERRIDES, emptySet())?.toSet() ?: emptySet()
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
        if (_look.value.name.equals(name, ignoreCase = true)) setLook(com.blife_os.bisto.core.Look.BLIFE)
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
    private const val KEY_SHEET_THEMES = "sheet_themes"
    private const val KEY_SHEET_THEME = "sheet_theme_default"
    }
}
