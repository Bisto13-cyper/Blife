package com.blife_os.bisto.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.blife_os.bisto.core.AccentChoice
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetCorner
import com.blife_os.bisto.core.ThemeMode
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

    private val _pet = MutableStateFlow(readPet())
    val pet: StateFlow<PetChoice> = _pet.asStateFlow()

    private val _petCorner = MutableStateFlow(readPetCorner())
    val petCorner: StateFlow<PetCorner> = _petCorner.asStateFlow()

    data class PinnedTask(val taskId: Long, val day: LocalDate)

    /** The corner of the home screen: a picture, an emoji and one line about him. */
    data class Profile(
        val name: String = "",
        val emoji: String = "\uD83D\uDE3C",
        val tagline: String = "",
        val avatarUri: String? = null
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
            .apply()
        _profile.value = next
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

    private fun readProfile(): Profile = Profile(
        name = prefs.getString(KEY_PROFILE_NAME, "") ?: "",
        emoji = prefs.getString(KEY_PROFILE_EMOJI, null) ?: "\uD83D\uDE3C",
        tagline = prefs.getString(KEY_PROFILE_TAGLINE, "") ?: "",
        avatarUri = prefs.getString(KEY_PROFILE_AVATAR, null)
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
        const val KEY_THEME_SUN = "theme_follow_sun"
        const val KEY_THEME_LATITUDE = "theme_latitude"
        const val KEY_THEME_LONGITUDE = "theme_longitude"
        const val KEY_THEME_DIM = "theme_night_dim"
        const val KEY_PROFILE_NAME = "profile_name"
        const val KEY_PROFILE_EMOJI = "profile_emoji"
        const val KEY_PROFILE_TAGLINE = "profile_tagline"
        const val KEY_PROFILE_AVATAR = "profile_avatar_uri"
        const val KEY_PET = "pet_choice"
        const val KEY_PET_CORNER = "pet_corner"
    }
}
