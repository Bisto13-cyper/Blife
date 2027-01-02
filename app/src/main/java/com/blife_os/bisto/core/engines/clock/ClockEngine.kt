package com.blife_os.bisto.core.engines.clock

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToLong

/**
 * Clock engine (G11): pure time math for alarms, timers, stopwatch,
 * snooze rules and the gentle-wake curve. No Android, no I/O — the
 * scheduler and screens are thin shells over these rules, and every
 * rule here is unit-tested. Nothing here listens, records or tracks
 * sleep; gentle wake is only a volume/vibration/light ramp.
 */

/** What an alarm is for: a linked item plus the written reason. */
enum class AlarmTargetKind { NONE, TASK, HABIT, ROADMAP }

data class AlarmSpec(
    val id: String,
    val hour: Int,
    val minute: Int,
    /** Repeat days; empty = one-shot (next time this clock time comes). */
    val repeatDays: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    val label: String = "",
    val purpose: String = "",
    val targetKind: AlarmTargetKind = AlarmTargetKind.NONE,
    val targetId: Long = 0L,
    val snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
    val snoozeMax: Int = DEFAULT_SNOOZE_MAX,
    val gentleWake: Boolean = true,
    val vibrate: Boolean = true
) {
    val time: LocalTime get() = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    val repeats: Boolean get() = repeatDays.isNotEmpty()

    companion object {
        const val DEFAULT_SNOOZE_MINUTES = 5
        const val DEFAULT_SNOOZE_MAX = 3
    }
}

/** Repeat-day bitmask for storage: bit 0 = Monday … bit 6 = Sunday. */
object RepeatMask {
    fun encode(days: Set<DayOfWeek>): Int =
        days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

    fun decode(mask: Int): Set<DayOfWeek> =
        DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()

    val WEEKDAYS: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    )
    val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    val EVERY_DAY: Set<DayOfWeek> = DayOfWeek.entries.toSet()
}

object AlarmMath {

    /**
     * The next moment this alarm should ring, strictly after [now].
     * One-shot: today if still ahead, else tomorrow. Repeating: the
     * next day in the set whose time is still ahead (today counts).
     * Disabled alarms have no next occurrence.
     */
    fun nextOccurrence(alarm: AlarmSpec, now: LocalDateTime): LocalDateTime? {
        if (!alarm.enabled) return null
        val today = LocalDateTime.of(now.toLocalDate(), alarm.time)
        if (!alarm.repeats) {
            return if (today.isAfter(now)) today else today.plusDays(1)
        }
        for (offset in 0..7) {
            val candidate = today.plusDays(offset.toLong())
            if (candidate.dayOfWeek in alarm.repeatDays && candidate.isAfter(now)) {
                return candidate
            }
        }
        return null // unreachable: a non-empty set recurs within 7 days
    }

    /**
     * After ringing: a repeating alarm stays enabled for its next day;
     * a one-shot turns itself off. Snooze state always resets.
     */
    fun afterRing(alarm: AlarmSpec): AlarmSpec =
        if (alarm.repeats) alarm else alarm.copy(enabled = false)

    /** The soonest enabled alarm and when it rings, or null. */
    fun nextAlarm(
        alarms: List<AlarmSpec>,
        now: LocalDateTime
    ): Pair<AlarmSpec, LocalDateTime>? =
        alarms.mapNotNull { alarm ->
            nextOccurrence(alarm, now)?.let { alarm to it }
        }.minByOrNull { it.second }

    /** Whole minutes from [now] until [at], rounded up; never negative. */
    fun minutesUntil(now: LocalDateTime, at: LocalDateTime): Long {
        val seconds = java.time.Duration.between(now, at).seconds
        if (seconds <= 0) return 0
        return (seconds + 59) / 60
    }
}

/**
 * Snooze rules: each snooze waits [AlarmSpec.snoozeMinutes], at most
 * [AlarmSpec.snoozeMax] times per ringing. A max of 0 disables snooze.
 */
object SnoozeRules {

    fun canSnooze(alarm: AlarmSpec, snoozesUsed: Int): Boolean =
        alarm.snoozeMax > 0 && snoozesUsed < alarm.snoozeMax

    /** When the snoozed alarm rings again, or null if snooze is spent. */
    fun snoozeUntil(
        alarm: AlarmSpec,
        snoozesUsed: Int,
        now: LocalDateTime
    ): LocalDateTime? =
        if (!canSnooze(alarm, snoozesUsed)) null
        else now.plusMinutes(alarm.snoozeMinutes.coerceIn(1, 60).toLong())

    fun remaining(alarm: AlarmSpec, snoozesUsed: Int): Int =
        (alarm.snoozeMax - snoozesUsed).coerceAtLeast(0)
}

/**
 * Gentle wake: sound, vibration and screen light ramp from a soft
 * floor to full over [rampSeconds] instead of starting at full blast.
 * Pure curve — smoothstep, monotonic, clamped to [floor, 1].
 */
object GentleWake {

    const val DEFAULT_RAMP_SECONDS = 60
    const val VOLUME_FLOOR = 0.08f
    const val LIGHT_FLOOR = 0.25f

    /** 0..1 progress through the ramp; instant full when not gentle. */
    fun progress(elapsedSeconds: Double, rampSeconds: Int, gentle: Boolean): Double {
        if (!gentle || rampSeconds <= 0) return 1.0
        val t = (elapsedSeconds / rampSeconds).coerceIn(0.0, 1.0)
        return t * t * (3 - 2 * t) // smoothstep
    }

    fun volume(elapsedSeconds: Double, rampSeconds: Int, gentle: Boolean): Float =
        (VOLUME_FLOOR + (1f - VOLUME_FLOOR) *
            progress(elapsedSeconds, rampSeconds, gentle)).toFloat()

    /** Vibration amplitude 1..255, ramping with the same curve. */
    fun vibrationAmplitude(
        elapsedSeconds: Double,
        rampSeconds: Int,
        gentle: Boolean
    ): Int = (40 + 215 * progress(elapsedSeconds, rampSeconds, gentle))
        .roundToLong().toInt().coerceIn(1, 255)

    /** Window brightness 0..1 for the ring screen's light ramp. */
    fun lightBrightness(
        elapsedSeconds: Double,
        rampSeconds: Int,
        gentle: Boolean
    ): Float = (LIGHT_FLOOR + (1f - LIGHT_FLOOR) *
        progress(elapsedSeconds, rampSeconds, gentle)).toFloat()
}

enum class TimerState { IDLE, RUNNING, PAUSED, DONE }

data class TimerSpec(
    val id: String,
    val label: String = "",
    val durationMs: Long,
    val state: TimerState = TimerState.IDLE,
    /** Epoch millis when a running timer ends; 0 otherwise. */
    val endAtMs: Long = 0L,
    /** Remaining millis captured at pause; full duration when idle. */
    val remainingMs: Long = durationMs
)

object TimerMath {

    val PRESET_MINUTES = listOf(1, 3, 5, 10, 15, 25, 30, 45, 60)

    fun start(timer: TimerSpec, nowMs: Long): TimerSpec = timer.copy(
        state = TimerState.RUNNING,
        endAtMs = nowMs + timer.durationMs.coerceAtLeast(0),
        remainingMs = timer.durationMs
    )

    fun pause(timer: TimerSpec, nowMs: Long): TimerSpec =
        if (timer.state != TimerState.RUNNING) timer else timer.copy(
            state = TimerState.PAUSED,
            remainingMs = remaining(timer, nowMs),
            endAtMs = 0L
        )

    fun resume(timer: TimerSpec, nowMs: Long): TimerSpec =
        if (timer.state != TimerState.PAUSED) timer else timer.copy(
            state = TimerState.RUNNING,
            endAtMs = nowMs + timer.remainingMs.coerceAtLeast(0)
        )

    /** Cancel returns to idle at full duration; the timer itself stays. */
    fun cancel(timer: TimerSpec): TimerSpec = timer.copy(
        state = TimerState.IDLE, endAtMs = 0L, remainingMs = timer.durationMs
    )

    fun remaining(timer: TimerSpec, nowMs: Long): Long = when (timer.state) {
        TimerState.RUNNING -> (timer.endAtMs - nowMs).coerceAtLeast(0)
        TimerState.PAUSED -> timer.remainingMs.coerceAtLeast(0)
        TimerState.IDLE -> timer.durationMs
        TimerState.DONE -> 0L
    }

    fun isFinished(timer: TimerSpec, nowMs: Long): Boolean =
        timer.state == TimerState.RUNNING && nowMs >= timer.endAtMs

    /** 0..1 elapsed fraction for a progress ring; safe at duration 0. */
    fun progress(timer: TimerSpec, nowMs: Long): Float {
        if (timer.durationMs <= 0) return 1f
        val left = remaining(timer, nowMs)
        return (1f - left.toFloat() / timer.durationMs).coerceIn(0f, 1f)
    }

    /** "12:34" or "1:02:03" for a remaining/elapsed duration. */
    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0) + 999) / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s)
        else "%d:%02d".format(m, s)
    }

    /** Stopwatch display keeps tenths: "12:34.5". */
    fun formatStopwatch(ms: Long): String {
        val clamped = ms.coerceAtLeast(0)
        val tenths = (clamped % 1000) / 100
        val totalSeconds = clamped / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d.%d".format(h, m, s, tenths)
        else "%d:%02d.%d".format(m, s, tenths)
    }
}

/**
 * Stopwatch state as data: accumulated millis plus the running leg's
 * start. Laps store total elapsed at each lap; splits are derived.
 */
data class StopwatchState(
    val accumulatedMs: Long = 0L,
    /** Epoch millis the current leg started; 0 when paused/idle. */
    val runningSinceMs: Long = 0L,
    val lapsMs: List<Long> = emptyList()
) {
    val running: Boolean get() = runningSinceMs > 0L

    fun elapsed(nowMs: Long): Long =
        accumulatedMs + if (running) (nowMs - runningSinceMs).coerceAtLeast(0) else 0L

    fun start(nowMs: Long): StopwatchState =
        if (running) this else copy(runningSinceMs = nowMs)

    fun pause(nowMs: Long): StopwatchState =
        if (!running) this
        else copy(accumulatedMs = elapsed(nowMs), runningSinceMs = 0L)

    fun lap(nowMs: Long): StopwatchState =
        if (!running) this else copy(lapsMs = lapsMs + elapsed(nowMs))

    fun reset(): StopwatchState = StopwatchState()

    /** Per-lap durations, oldest first. */
    fun splits(): List<Long> =
        lapsMs.mapIndexed { index, total ->
            total - (lapsMs.getOrNull(index - 1) ?: 0L)
        }
}

/**
 * Clock section settings (SECTION level). Per-alarm fields override
 * these defaults at creation and stay editable per alarm (ITEM level);
 * changing a default never rewrites existing alarms.
 */
data class ClockSettings(
    val snoozeMinutes: Int = AlarmSpec.DEFAULT_SNOOZE_MINUTES,
    val snoozeMax: Int = AlarmSpec.DEFAULT_SNOOZE_MAX,
    val gentleWake: Boolean = true,
    val gentleRampSeconds: Int = GentleWake.DEFAULT_RAMP_SECONDS,
    val vibrate: Boolean = true,
    /** Default purpose target for new alarms: "", "task", "habit", "roadmap". */
    val defaultTargetKind: String = "",
    val use24Hour: Boolean = true,
    val showNextAlarm: Boolean = true,
    /** "default" = system alarm sound; anything else is a stored URI. */
    val alarmSound: String = "default"
) {
    fun clamped(): ClockSettings = copy(
        snoozeMinutes = snoozeMinutes.coerceIn(1, 60),
        snoozeMax = snoozeMax.coerceIn(0, 10),
        gentleRampSeconds = gentleRampSeconds.coerceIn(0, 600)
    )

    /** A fresh alarm seeded from these defaults. */
    fun newAlarm(id: String, hour: Int, minute: Int): AlarmSpec = AlarmSpec(
        id = id, hour = hour, minute = minute,
        targetKind = when (defaultTargetKind) {
            "task" -> AlarmTargetKind.TASK
            "habit" -> AlarmTargetKind.HABIT
            "roadmap" -> AlarmTargetKind.ROADMAP
            else -> AlarmTargetKind.NONE
        },
        snoozeMinutes = snoozeMinutes,
        snoozeMax = snoozeMax,
        gentleWake = gentleWake,
        vibrate = vibrate
    )
}
