package com.blife_os.bisto.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class SleepNight(
    val date: LocalDate,
    val sleepAt: Long,
    val wakeAt: Long?
) {
    val minutes: Int
        get() = if (wakeAt == null) 0 else TimeMath.minutesBetween(sleepAt, wakeAt)
}

object SleepStats {

    /**
     * A night belongs to the day you woke up on, which is how people talk about it: "last night" is
     * the sleep that ended this morning, even though it started yesterday evening.
     */
    fun nightFor(sleepAt: Long, wakeAt: Long?, zone: ZoneId = ZoneId.systemDefault()): SleepNight {
        val end = wakeAt ?: sleepAt
        val wakeDay = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        return SleepNight(date = wakeDay, sleepAt = sleepAt, wakeAt = wakeAt)
    }

    fun averageMinutes(nights: List<SleepNight>): Int {
        val finished = nights.filter { it.wakeAt != null && it.minutes > 0 }
        if (finished.isEmpty()) return 0
        return finished.sumOf { it.minutes } / finished.size
    }

    fun lastDays(
        nights: List<SleepNight>,
        today: LocalDate,
        days: Int = 7
    ): List<Pair<LocalDate, Int>> =
        (days - 1 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            day to (nights.firstOrNull { it.date == day }?.minutes ?: 0)
        }

    /** Duration of an open night so far, so a screen can show it while the person is still asleep. */
    fun runningMinutes(sleepAt: Long, nowMillis: Long): Int =
        TimeMath.minutesBetween(sleepAt, nowMillis)

    fun formatDuration(minutes: Int): String = TimeMath.formatDuration(minutes)

    fun hoursLabel(minutes: Int): String {
        if (minutes <= 0) return "0h"
        val hours = minutes / 60
        val rest = minutes % 60
        return if (rest == 0) "${hours}h" else "$hours.${(rest * 10 / 60)}h"
    }

    fun overnightSpan(sleepAt: Long, wakeAt: Long, zone: ZoneId = ZoneId.systemDefault()): Duration =
        Duration.ofMinutes(TimeMath.minutesBetween(sleepAt, wakeAt).toLong()).also {
            Instant.ofEpochMilli(sleepAt).atZone(zone)
        }
}
