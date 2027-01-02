package com.blife_os.bisto.core

import java.time.Instant
import java.time.ZoneId

/** Time tracking arithmetic, kept out of the UI so it can be tested directly. */
object TimeMath {

    fun minutesBetween(startMillis: Long, endMillis: Long): Int {
        if (endMillis <= startMillis) return 0
        return ((endMillis - startMillis) / 60_000L).toInt()
    }

    fun formatDuration(minutes: Int): String {
        if (minutes <= 0) return "0m"
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours == 0 -> "${rest}m"
            rest == 0 -> "${hours}h"
            else -> "${hours}h ${rest}m"
        }
    }

    fun totalMinutes(entries: List<Pair<Long, Long>>): Int =
        entries.sumOf { minutesBetween(it.first, it.second) }

    fun overlapMinutes(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Int {
        val start = maxOf(aStart, bStart)
        val end = minOf(aEnd, bEnd)
        return if (end <= start) 0 else minutesBetween(start, end)
    }

    /** Split a session that crosses midnight into per-day minutes, keyed by that day's start millis. */
    fun splitByDay(startMillis: Long, endMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Map<Long, Int> {
        if (endMillis <= startMillis) return emptyMap()
        val result = linkedMapOf<Long, Int>()
        var cursor = startMillis
        while (cursor < endMillis) {
            val dayStart = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val nextDay = dayStart + 86_400_000L
            val sliceEnd = minOf(nextDay, endMillis)
            result[dayStart] = (result[dayStart] ?: 0) + minutesBetween(cursor, sliceEnd)
            cursor = sliceEnd
        }
        return result
    }
}
