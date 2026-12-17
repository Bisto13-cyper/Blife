package com.blife_os.bisto.core

/**
 * Every idea added in 0.9.0 lives behind one of these. Turning a flag off must leave the app
 * behaving exactly as 0.8.0 did, so nothing here may change an existing screen's defaults.
 */
enum class Feature(val defaultOn: Boolean, val key: String) {
    QUICK_CAPTURE(defaultOn = true, key = "feature_quick_capture"),
    ONE_THING(defaultOn = true, key = "feature_one_thing"),
    SMART_SEARCH(defaultOn = true, key = "feature_smart_search"),
    DAY_COPY(defaultOn = true, key = "feature_day_copy");

    companion object {
        fun fromKey(key: String): Feature? = entries.firstOrNull { it.key == key }
    }
}
