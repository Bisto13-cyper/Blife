package com.blife_os.bisto.core.model

import java.time.DayOfWeek

/**
 * Recurrence rules are stored as plain text columns so the database schema stays readable
 * and the logic layer never has to know about Room.
 */
object RecurrenceCodec {

    private const val STEP_SEPARATOR = "|"
    private const val WEEKDAY_SEPARATOR = ","

    fun encodeWeekdays(days: Set<DayOfWeek>): String =
        days.sortedBy { it.value }.joinToString(WEEKDAY_SEPARATOR) { it.value.toString() }

    fun decodeWeekdays(raw: String): Set<DayOfWeek> =
        raw.split(WEEKDAY_SEPARATOR)
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .map { DayOfWeek.of(it) }
            .toSet()

    fun encodeSteps(steps: List<String>): String =
        steps.map { it.trim().replace(STEP_SEPARATOR, "/") }
            .filter { it.isNotEmpty() }
            .joinToString(STEP_SEPARATOR)

    fun decodeSteps(raw: String): List<String> =
        if (raw.isBlank()) emptyList()
        else raw.split(STEP_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }

    fun encodeType(type: RecurrenceType): String = type.name

    fun decodeType(raw: String): RecurrenceType =
        runCatching { RecurrenceType.valueOf(raw) }.getOrDefault(RecurrenceType.NONE)
}
