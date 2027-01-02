package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.RecurrenceSpec
import java.time.LocalDate

data class StreakResult(
    val current: Int,
    val best: Int,
    val completed: Int,
    val scheduled: Int
) {
    val adherencePercent: Int get() = if (scheduled == 0) 0 else (completed * 100 / scheduled)
}

/**
 * Streaks are derived from the habit's own history, never stored as a running number that could
 * drift. A day that is scheduled and not done breaks the streak; a day that is not scheduled is
 * skipped entirely, so a Tue/Thu habit does not lose its streak on Monday.
 */
object HabitStreak {

    fun compute(
        completedDates: Set<LocalDate>,
        spec: RecurrenceSpec,
        today: LocalDate,
        windowDays: Int = 30
    ): StreakResult {
        val window = (0 until windowDays).map { today.minusDays(it.toLong()) }
        val scheduledDays = window.filter { RecurrenceEngine.occursOn(spec, it) }
        val completedInWindow = scheduledDays.count { completedDates.contains(it) }

        var cursor = today
        if (RecurrenceEngine.occursOn(spec, today) && !completedDates.contains(today)) {
            // Today is still open: it does not break the streak until the day is over.
            cursor = today.minusDays(1)
        }

        var current = 0
        var guard = 0
        while (guard < 3650) {
            guard++
            if (!RecurrenceEngine.occursOn(spec, cursor)) {
                cursor = cursor.minusDays(1)
                continue
            }
            if (completedDates.contains(cursor)) {
                current++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }

        var best = current
        if (completedDates.isNotEmpty()) {
            var run = 0
            var day = completedDates.min()
            val end = maxOf(today, completedDates.max())
            while (!day.isAfter(end)) {
                if (RecurrenceEngine.occursOn(spec, day)) {
                    if (completedDates.contains(day)) {
                        run++
                        if (run > best) best = run
                    } else {
                        run = 0
                    }
                }
                day = day.plusDays(1)
            }
        }

        return StreakResult(
            current = current,
            best = best,
            completed = completedInWindow,
            scheduled = scheduledDays.size
        )
    }
}
