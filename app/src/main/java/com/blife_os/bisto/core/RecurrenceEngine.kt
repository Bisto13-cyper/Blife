package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.core.model.CycleStep
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * When does a rule produce a task, and which cycle step is a given day.
 * Pure Kotlin: no Android, no database, no UI. Every branch here is unit tested.
 */
object RecurrenceEngine {

    private val REST_LABELS = setOf("rest", "off", "راحة", "راحه")

    fun isRestLabel(label: String): Boolean {
        val normalized = label.trim().lowercase()
        return normalized in REST_LABELS || normalized.startsWith("rest")
    }

    fun occursOn(spec: RecurrenceSpec, date: LocalDate): Boolean = when (spec.type) {
        RecurrenceType.NONE -> false
        RecurrenceType.DAILY -> true
        RecurrenceType.WEEKLY -> spec.weekdays.contains(date.dayOfWeek)
        RecurrenceType.CYCLE, RecurrenceType.ROTATING_TEMPLATE -> spec.steps.isNotEmpty()
    }

    /** The first day strictly after [from] that the rule produces, or null if it never does. */
    fun nextOccurrence(spec: RecurrenceSpec, from: LocalDate, maxLookaheadDays: Int = 400): LocalDate? {
        if (spec.type == RecurrenceType.NONE) return null
        var cursor = from.plusDays(1)
        var checked = 0
        while (checked < maxLookaheadDays) {
            if (occursOn(spec, cursor)) return cursor
            cursor = cursor.plusDays(1)
            checked++
        }
        return null
    }

    /**
     * The cycle step for [date]. A cycle walks one step per day from its anchor, wrapping around,
     * so "3 workout days then a rest day" needs no extra bookkeeping.
     */
    fun cycleStepFor(spec: RecurrenceSpec, state: CycleState, date: LocalDate): CycleStep? {
        if (!spec.isCycle || spec.steps.isEmpty()) return null
        val size = spec.steps.size
        val start = state.startedAt
        val index = if (start == null) {
            Math.floorMod(state.currentStepIndex, size)
        } else {
            Math.floorMod(state.currentStepIndex + ChronoUnit.DAYS.between(start, date).toInt(), size)
        }
        val label = spec.steps[index]
        return CycleStep(index = index, label = label, isRest = isRestLabel(label))
    }

    /** Store today's step so the next day continues from it, keeping the original anchor. */
    fun advance(state: CycleState, spec: RecurrenceSpec, date: LocalDate): CycleState {
        if (!spec.isCycle || spec.steps.isEmpty()) return state
        val start = state.startedAt ?: date
        val step = cycleStepFor(spec, state.copy(startedAt = start), date) ?: return state
        return CycleState(currentStepIndex = step.index, startedAt = start)
    }

    /** How many days from [date] until the next rest step, or null when the cycle has no rest step. */
    fun daysUntilRest(spec: RecurrenceSpec, state: CycleState, date: LocalDate): Int? {
        if (!spec.isCycle || spec.steps.none { isRestLabel(it) }) return null
        var cursor = date
        for (offset in 0..spec.steps.size) {
            val step = cycleStepFor(spec, state, cursor) ?: return null
            if (step.isRest) return offset
            cursor = cursor.plusDays(1)
        }
        return null
    }
}
