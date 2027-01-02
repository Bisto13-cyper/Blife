package com.blife_os.bisto.core

/** The three grounds the app can sit on. */
enum class ThemeMode { DARK, LIGHT, AMOLED }

/** A small, fixed set of accents. Silver is the one the app is built around. */
enum class AccentChoice { SILVER, BLUE, GREEN, AMBER, RED, NAVY, CRIMSON, EMERALD, ROSE }

/**
 * A slot of the day. It starts at [startMinute] and owns everything until the next slot starts,
 * so the last slot of the day runs through midnight into the first one. Because slots are defined
 * by their start only, the day is always covered: there is no gap and no overlap to get wrong.
 */
data class ThemeSlot(
    val id: Int,
    val startMinute: Int,
    val mode: ThemeMode = ThemeMode.DARK,
    val accent: AccentChoice = AccentChoice.SILVER,
    val label: String = ""
) {
    val hour: Int get() = ThemeSchedule.normalizeStart(startMinute) / 60
    val minute: Int get() = ThemeSchedule.normalizeStart(startMinute) % 60
}

data class ThemeResolution(
    val mode: ThemeMode,
    val accent: AccentChoice,
    val slotId: Int? = null,
    val slotLabel: String? = null,
    val slotStartMinute: Int? = null
)

object ThemeSchedule {

    const val MINUTES_PER_DAY = 1440

    fun normalizeStart(minute: Int): Int = ((minute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY

    fun sorted(slots: List<ThemeSlot>): List<ThemeSlot> =
        slots.sortedWith(compareBy({ normalizeStart(it.startMinute) }, { it.id }))

    /** The slot in force at a minute of the day. Null only when there are no slots at all. */
    fun resolve(slots: List<ThemeSlot>, minuteOfDay: Int): ThemeSlot? {
        if (slots.isEmpty()) return null
        val ordered = sorted(slots)
        val minute = normalizeStart(minuteOfDay)
        var current = ordered.last()          // the last slot wraps over midnight
        for (slot in ordered) {
            if (normalizeStart(slot.startMinute) <= minute) current = slot else break
        }
        return current
    }

    fun resolution(slots: List<ThemeSlot>, minuteOfDay: Int): ThemeResolution? {
        val slot = resolve(slots, minuteOfDay) ?: return null
        return ThemeResolution(
            mode = slot.mode,
            accent = slot.accent,
            slotId = slot.id,
            slotLabel = slot.label,
            slotStartMinute = normalizeStart(slot.startMinute)
        )
    }

    /** Minutes until the next slot starts, for scheduling the next recompute. */
    fun minutesUntilNextBoundary(slots: List<ThemeSlot>, minuteOfDay: Int): Int? {
        if (slots.isEmpty()) return null
        val minute = normalizeStart(minuteOfDay)
        val starts = slots.map { normalizeStart(it.startMinute) }.distinct()
        val ahead = starts.map { start -> (start - minute + MINUTES_PER_DAY) % MINUTES_PER_DAY }
            .filter { it > 0 }
        return ahead.minOrNull() ?: MINUTES_PER_DAY
    }

    /**
     * Follow-the-sun: the slot nearest 06:00 starts at sunrise and the slot nearest 18:00 starts at
     * sunset, everything else stays where he put it. Deterministic for any set of slots, so the
     * feature does not depend on slot names.
     */
    fun withSunAnchors(slots: List<ThemeSlot>, sunriseMinute: Int, sunsetMinute: Int): List<ThemeSlot> {
        if (slots.isEmpty()) return slots
        val morningId = slots.minByOrNull { kotlin.math.abs(normalizeStart(it.startMinute) - 6 * 60) }?.id
        val eveningId = slots.minByOrNull { kotlin.math.abs(normalizeStart(it.startMinute) - 18 * 60) }?.id
        return slots.map { slot ->
            when (slot.id) {
                morningId -> slot.copy(startMinute = normalizeStart(sunriseMinute))
                eveningId -> slot.copy(startMinute = normalizeStart(sunsetMinute))
                else -> slot
            }
        }
    }

    /** What is wrong with a set of slots, in the words the settings screen shows. Empty is good. */
    fun issues(slots: List<ThemeSlot>): List<String> {
        if (slots.isEmpty()) return listOf("empty")
        val problems = mutableListOf<String>()
        val starts = slots.map { normalizeStart(it.startMinute) }
        if (starts.distinct().size != starts.size) problems += "duplicate"
        if (slots.size == 1) problems += "single"
        return problems
    }

    /** Default day: night until morning, morning until afternoon, afternoon until evening, evening until night. */
    fun defaultSlots(): List<ThemeSlot> = listOf(
        ThemeSlot(id = 1, startMinute = 6 * 60, mode = ThemeMode.DARK, accent = AccentChoice.SILVER, label = "morning"),
        ThemeSlot(id = 2, startMinute = 13 * 60, mode = ThemeMode.LIGHT, accent = AccentChoice.BLUE, label = "afternoon"),
        ThemeSlot(id = 3, startMinute = 18 * 60, mode = ThemeMode.DARK, accent = AccentChoice.AMBER, label = "evening"),
        ThemeSlot(id = 4, startMinute = 22 * 60, mode = ThemeMode.AMOLED, accent = AccentChoice.SILVER, label = "night")
    )

    fun encode(slots: List<ThemeSlot>): String = sorted(slots).joinToString(";") { slot ->
        listOf(
            slot.id.toString(),
            normalizeStart(slot.startMinute).toString(),
            slot.mode.name,
            slot.accent.name,
            slot.label.replace(";", " ").replace("|", " ")
        ).joinToString("|")
    }

    fun decode(raw: String): List<ThemeSlot> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { part ->
            val bits = part.split("|")
            if (bits.size < 4) return@mapNotNull null
            val id = bits[0].toIntOrNull() ?: return@mapNotNull null
            val start = bits[1].toIntOrNull() ?: return@mapNotNull null
            val mode = runCatching { ThemeMode.valueOf(bits[2]) }.getOrNull() ?: ThemeMode.DARK
            val accent = runCatching { AccentChoice.valueOf(bits[3]) }.getOrNull() ?: AccentChoice.SILVER
            ThemeSlot(id, start, mode, accent, bits.getOrElse(4) { "" })
        }
    }
}
