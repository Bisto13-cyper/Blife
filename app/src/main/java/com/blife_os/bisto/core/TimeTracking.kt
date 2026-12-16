package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.core.model.RecurrenceSpec
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TimeSession(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val projectId: Long? = null,
    val taskId: Long? = null
)

/** Today's cycle day, as the time screen shows it: which step, and whether it comes back. */
data class CycleDay(
    val label: String,
    val stepIndex: Int,
    val totalSteps: Int,
    val isRest: Boolean,
    val repeats: Boolean,
    val nextLabel: String?
)

object TimeAggregator {

    fun elapsedMinutes(session: TimeSession, nowMillis: Long): Int =
        TimeMath.minutesBetween(session.startedAt, session.endedAt ?: nowMillis)

    fun minutesOn(sessions: List<TimeSession>, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Int =
        sessions.sumOf { session ->
            val startDay = Instant.ofEpochMilli(session.startedAt).atZone(zone).toLocalDate()
            val endDay = Instant.ofEpochMilli(session.endedAt ?: session.startedAt).atZone(zone).toLocalDate()
            when {
                startDay == day && endDay == day -> elapsedMinutes(session, session.endedAt ?: session.startedAt)
                else -> {
                    // A session that crosses midnight counts only the part that falls on this day.
                    val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
                    val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val from = maxOf(session.startedAt, dayStart)
                    val to = minOf(session.endedAt ?: session.startedAt, dayEnd)
                    if (to <= from) 0 else TimeMath.minutesBetween(from, to)
                }
            }
        }

    fun perProject(sessions: List<TimeSession>, nowMillis: Long): Map<Long, Int> {
        val totals = linkedMapOf<Long, Int>()
        sessions.filter { it.projectId != null }.forEach { session ->
            val id = session.projectId!!
            totals[id] = (totals[id] ?: 0) + elapsedMinutes(session, nowMillis)
        }
        return totals.entries.sortedByDescending { it.value }.associate { it.key to it.value }
    }

    /** The last [days] days, oldest first, with the minutes recorded on each. */
    fun lastDays(
        sessions: List<TimeSession>,
        today: LocalDate,
        days: Int = 7,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Pair<LocalDate, Int>> =
        (days - 1 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            day to minutesOn(sessions, day, zone)
        }

    fun formatTotal(minutes: Int): String = TimeMath.formatDuration(minutes)
}

object CycleToday {

    fun describe(spec: RecurrenceSpec, state: CycleState, date: LocalDate): CycleDay? {
        if (!spec.isCycle || spec.steps.isEmpty()) return null
        val step = RecurrenceEngine.cycleStepFor(spec, state, date) ?: return null
        val next = RecurrenceEngine.cycleStepFor(spec, state, date.plusDays(1))?.label
        return CycleDay(
            label = step.label,
            stepIndex = step.index,
            totalSteps = spec.steps.size,
            isRest = step.isRest,
            repeats = spec.steps.size > 1,
            nextLabel = next
        )
    }
}
