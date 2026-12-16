package com.blife_os.bisto.core

import java.time.LocalDate

data class DayCount(val date: LocalDate, val total: Int)

data class WeeklySummary(
    val start: LocalDate,
    val end: LocalDate,
    val tasksDone: Int,
    val tasksRolled: Int,
    val minutesTracked: Int,
    val sleepAverageMinutes: Int,
    val spentMinor: Long,
    val achievements: Int,
    val heatmap: List<DayCount>
) {
    val hasAnything: Boolean
        get() = tasksDone > 0 || minutesTracked > 0 || achievements > 0 || spentMinor > 0
}

object WeeklyReviewBuilder {

    /** Monday to Sunday of the week that contains [today]. */
    fun weekOf(today: LocalDate): Pair<LocalDate, LocalDate> {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        return monday to monday.plusDays(6)
    }

    fun build(
        today: LocalDate,
        donePerDay: List<DayCount>,
        rolledCount: Int,
        minutesTracked: Int,
        sleepAverageMinutes: Int,
        spentMinor: Long,
        achievements: Int
    ): WeeklySummary {
        val (start, end) = weekOf(today)
        val inWeek = donePerDay.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
        return WeeklySummary(
            start = start,
            end = end,
            tasksDone = inWeek.sumOf { it.total },
            tasksRolled = rolledCount,
            minutesTracked = minutesTracked,
            sleepAverageMinutes = sleepAverageMinutes,
            spentMinor = spentMinor,
            achievements = achievements,
            heatmap = donePerDay
        )
    }

    /** The last [weeks] weeks as columns of seven days, oldest first, for the heatmap. */
    fun heatmapGrid(donePerDay: List<DayCount>, today: LocalDate, weeks: Int = 12): List<List<DayCount>> {
        val (mondayThisWeek, _) = weekOf(today)
        val firstMonday = mondayThisWeek.minusWeeks((weeks - 1).toLong())
        val byDate = donePerDay.associateBy { it.date }
        return (0 until weeks).map { week ->
            (0 until 7).map { day ->
                val date = firstMonday.plusWeeks(week.toLong()).plusDays(day.toLong())
                byDate[date] ?: DayCount(date, 0)
            }
        }
    }
}
