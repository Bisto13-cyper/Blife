package com.blife_os.bisto.core

/**
 * Todo's own default configuration (settings spec §3), kept separate from
 * ordinary page defaults exactly as the spec requires.
 *
 * The rule that makes defaults safe: a newly created to-do list takes a
 * snapshot of the current defaults as its own configuration; changing the
 * defaults afterwards changes only what the *next* list starts from. An
 * existing list changes only through the explicit "apply defaults to this
 * list" action, never silently.
 */
enum class TodoMarker {
    CHECKBOX, SQUARE, CIRCLE, DIAMOND;

    companion object {
        fun fromKey(key: String?): TodoMarker =
            entries.firstOrNull { it.name == key } ?: CHECKBOX
    }
}

/** How a completed task looks: struck through, dimmed, both, or plain. */
enum class TodoCompletedStyle {
    STRIKETHROUGH_DIM, STRIKETHROUGH, DIM, PLAIN;

    val strikethrough: Boolean get() = this == STRIKETHROUGH_DIM || this == STRIKETHROUGH
    val dim: Boolean get() = this == STRIKETHROUGH_DIM || this == DIM

    companion object {
        fun fromKey(key: String?): TodoCompletedStyle =
            entries.firstOrNull { it.name == key } ?: STRIKETHROUGH_DIM
    }
}

/** Task order in the to-do face; storage order itself never changes. */
enum class TodoSort {
    MANUAL, COMPLETED_LAST, COMPLETED_FIRST;

    companion object {
        fun fromKey(key: String?): TodoSort =
            entries.firstOrNull { it.name == key } ?: MANUAL
    }
}

/** When a new to-do list reminds, if reminders are on. */
enum class TodoReminderPreset {
    NONE, TODAY_EVENING, TOMORROW_MORNING, NEXT_WEEK;

    companion object {
        fun fromKey(key: String?): TodoReminderPreset =
            entries.firstOrNull { it.name == key } ?: NONE
    }
}

data class TodoDefaults(
    val marker: TodoMarker = TodoMarker.CHECKBOX,
    /** Default task text colour (#RRGGBB), null for the app's ink. */
    val textColor: String? = null,
    val completedStyle: TodoCompletedStyle = TodoCompletedStyle.STRIKETHROUGH_DIM,
    /** Vertical room per task row, in dp. */
    val taskSpacingDp: Int = 4,
    val sort: TodoSort = TodoSort.MANUAL,
    val remindersEnabled: Boolean = false,
    val reminderPreset: TodoReminderPreset = TodoReminderPreset.NONE
) {
    fun sanitised(): TodoDefaults = copy(
        textColor = BlifeColor.normalize(textColor),
        taskSpacingDp = taskSpacingDp.coerceIn(MIN_SPACING_DP, MAX_SPACING_DP)
    )

    companion object {
        const val MIN_SPACING_DP = 0
        const val MAX_SPACING_DP = 20
    }
}

object TodoDefaultsCodec {

    fun encode(defaults: TodoDefaults): String {
        val clean = defaults.sanitised()
        return MiniJson.write(
            MiniJson.obj(
                "kind" to MiniJson.str("blife.todoDefaults"),
                "version" to MiniJson.num(1),
                "marker" to MiniJson.str(clean.marker.name),
                "textColor" to MiniJson.str(clean.textColor),
                "completedStyle" to MiniJson.str(clean.completedStyle.name),
                "taskSpacingDp" to MiniJson.num(clean.taskSpacingDp),
                "sort" to MiniJson.str(clean.sort.name),
                "remindersEnabled" to MiniJson.bool(clean.remindersEnabled),
                "reminderPreset" to MiniJson.str(clean.reminderPreset.name)
            )
        )
    }

    fun decode(stored: String?): TodoDefaults {
        if (stored.isNullOrBlank()) return TodoDefaults()
        val root = runCatching { MiniJson.parse(stored) }.getOrNull() as? JsonValue.Obj
            ?: return TodoDefaults()
        fun str(key: String): String? = (root.values[key] as? JsonValue.Str)?.value
        return TodoDefaults(
            marker = TodoMarker.fromKey(str("marker")),
            textColor = BlifeColor.normalize(str("textColor")),
            completedStyle = TodoCompletedStyle.fromKey(str("completedStyle")),
            taskSpacingDp = ((root.values["taskSpacingDp"] as? JsonValue.Num)?.value
                ?: TodoDefaults().taskSpacingDp.toDouble()).toInt(),
            sort = TodoSort.fromKey(str("sort")),
            remindersEnabled = (root.values["remindersEnabled"] as? JsonValue.Bool)?.value
                ?: false,
            reminderPreset = TodoReminderPreset.fromKey(str("reminderPreset"))
        ).sanitised()
    }

    /** Per-list configurations, keyed by the idea's stable id. */
    fun encodeLists(lists: Map<String, TodoDefaults>): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.todoLists"),
            "version" to MiniJson.num(1),
            "lists" to MiniJson.obj(
                *lists.entries.sortedBy { it.key }
                    .map { (id, config) -> id to MiniJson.str(encode(config)) }
                    .toTypedArray()
            )
        )
    )

    fun decodeLists(stored: String?): Map<String, TodoDefaults> {
        if (stored.isNullOrBlank()) return emptyMap()
        val root = runCatching { MiniJson.parse(stored) }.getOrNull() as? JsonValue.Obj
            ?: return emptyMap()
        val lists = root.values["lists"] as? JsonValue.Obj ?: return emptyMap()
        return lists.values.mapNotNull { (id, value) ->
            val text = (value as? JsonValue.Str)?.value ?: return@mapNotNull null
            if (id.isBlank()) null else id to decode(text)
        }.toMap()
    }

    /**
     * The reminder moment a new list gets from [defaults], or null. Pure:
     * the caller passes "now" and the zone's offset rules are the caller's
     * calendar; here the presets are plain offsets from local midnight
     * supplied as [startOfTodayMillis]. A preset already past today rolls
     * to tomorrow rather than firing immediately.
     */
    fun reminderAt(
        defaults: TodoDefaults,
        nowMillis: Long,
        startOfTodayMillis: Long
    ): Long? {
        if (!defaults.remindersEnabled) return null
        val day = 24L * 60L * 60L * 1000L
        val hour = 60L * 60L * 1000L
        return when (defaults.reminderPreset) {
            TodoReminderPreset.NONE -> null
            TodoReminderPreset.TODAY_EVENING -> {
                val evening = startOfTodayMillis + 20 * hour
                if (evening > nowMillis) evening else evening + day
            }
            TodoReminderPreset.TOMORROW_MORNING -> startOfTodayMillis + day + 9 * hour
            TodoReminderPreset.NEXT_WEEK -> startOfTodayMillis + 7 * day + 9 * hour
        }
    }

    /**
     * Tasks in display order for [sort]. MANUAL is storage order; the
     * completed sorts are stable, so tasks keep their relative order inside
     * each half and toggling one never shuffles its neighbours.
     */
    fun <T> sorted(tasks: List<T>, sort: TodoSort, done: (T) -> Boolean): List<T> =
        when (sort) {
            TodoSort.MANUAL -> tasks
            TodoSort.COMPLETED_LAST -> tasks.filterNot(done) + tasks.filter(done)
            TodoSort.COMPLETED_FIRST -> tasks.filter(done) + tasks.filterNot(done)
        }
}
