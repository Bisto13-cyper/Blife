package com.blife_os.bisto.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.blife_os.bisto.core.Feature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * The only settings store in the app. Every 0.9.0 idea reads its switch from here, and a switch
 * that is off must leave the app exactly as 0.8.0 left it.
 */
class Preferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("blife_settings", Context.MODE_PRIVATE)

    private val _features = MutableStateFlow(readFeatures())
    val features: StateFlow<Map<Feature, Boolean>> = _features.asStateFlow()

    private val _oneThing = MutableStateFlow(readOneThing())
    val oneThing: StateFlow<PinnedTask?> = _oneThing.asStateFlow()

    data class PinnedTask(val taskId: Long, val day: LocalDate)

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

    private fun readFeatures(): Map<Feature, Boolean> =
        Feature.entries.associateWith { prefs.getBoolean(it.key, it.defaultOn) }

    private fun readOneThing(): PinnedTask? {
        val id = prefs.getLong(KEY_ONE_THING_ID, 0L)
        val day = prefs.getLong(KEY_ONE_THING_DAY, 0L)
        if (id == 0L || day == 0L) return null
        return PinnedTask(id, LocalDate.ofEpochDay(day))
    }

    private companion object {
        const val KEY_ONE_THING_ID = "one_thing_task_id"
        const val KEY_ONE_THING_DAY = "one_thing_day"
    }
}
