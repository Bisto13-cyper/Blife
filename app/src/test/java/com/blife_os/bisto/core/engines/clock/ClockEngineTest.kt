package com.blife_os.bisto.core.engines.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

/** G11 clock engine: next occurrence, repeat, snooze, gentle wake, timers. */
class ClockEngineTest {

    // 2027-01-01 is a Friday.
    private val fridayMorning = LocalDateTime.of(2027, 1, 1, 6, 0)

    private fun alarm(
        hour: Int = 7, minute: Int = 0,
        days: Set<DayOfWeek> = emptySet(),
        enabled: Boolean = true
    ) = AlarmSpec(
        id = "a1", hour = hour, minute = minute,
        repeatDays = days, enabled = enabled
    )

    @Test
    fun `one-shot later today rings today`() {
        assertEquals(
            LocalDateTime.of(2027, 1, 1, 7, 0),
            AlarmMath.nextOccurrence(alarm(), fridayMorning)
        )
    }

    @Test
    fun `one-shot already passed rings tomorrow`() {
        assertEquals(
            LocalDateTime.of(2027, 1, 2, 7, 0),
            AlarmMath.nextOccurrence(alarm(), LocalDateTime.of(2027, 1, 1, 7, 0))
        )
        assertEquals(
            LocalDateTime.of(2027, 1, 2, 5, 30),
            AlarmMath.nextOccurrence(
                alarm(hour = 5, minute = 30), fridayMorning
            )
        )
    }

    @Test
    fun `disabled alarm has no next occurrence`() {
        assertNull(AlarmMath.nextOccurrence(alarm(enabled = false), fridayMorning))
    }

    @Test
    fun `weekday alarm skips the weekend`() {
        // Friday 08:00, weekdays 07:00 -> Monday 2027-01-04.
        assertEquals(
            LocalDateTime.of(2027, 1, 4, 7, 0),
            AlarmMath.nextOccurrence(
                alarm(days = RepeatMask.WEEKDAYS),
                LocalDateTime.of(2027, 1, 1, 8, 0)
            )
        )
    }

    @Test
    fun `repeat today still ahead counts, single day wraps a week`() {
        assertEquals(
            LocalDateTime.of(2027, 1, 1, 7, 0),
            AlarmMath.nextOccurrence(
                alarm(days = setOf(DayOfWeek.FRIDAY)), fridayMorning
            )
        )
        assertEquals(
            LocalDateTime.of(2027, 1, 8, 7, 0),
            AlarmMath.nextOccurrence(
                alarm(days = setOf(DayOfWeek.FRIDAY)),
                LocalDateTime.of(2027, 1, 1, 7, 0)
            )
        )
    }

    @Test
    fun `repeat mask round-trips`() {
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY)
        assertEquals(days, RepeatMask.decode(RepeatMask.encode(days)))
        assertEquals(emptySet<DayOfWeek>(), RepeatMask.decode(0))
        assertEquals(127, RepeatMask.encode(RepeatMask.EVERY_DAY))
    }

    @Test
    fun `after ring one-shot turns off, repeating stays on`() {
        assertFalse(AlarmMath.afterRing(alarm()).enabled)
        assertTrue(
            AlarmMath.afterRing(alarm(days = RepeatMask.EVERY_DAY)).enabled
        )
    }

    @Test
    fun `next alarm picks the soonest enabled`() {
        val later = alarm(hour = 9).copy(id = "later")
        val sooner = alarm(hour = 7).copy(id = "sooner")
        val off = alarm(hour = 6, minute = 30, enabled = false).copy(id = "off")
        val next = AlarmMath.nextAlarm(listOf(later, off, sooner), fridayMorning)
        assertEquals("sooner", next?.first?.id)
        assertEquals(LocalDateTime.of(2027, 1, 1, 7, 0), next?.second)
        assertNull(AlarmMath.nextAlarm(listOf(off), fridayMorning))
    }

    @Test
    fun `snooze rules enforce the max and the length`() {
        val spec = alarm().copy(snoozeMinutes = 5, snoozeMax = 3)
        assertTrue(SnoozeRules.canSnooze(spec, 0))
        assertTrue(SnoozeRules.canSnooze(spec, 2))
        assertFalse(SnoozeRules.canSnooze(spec, 3))
        assertEquals(
            fridayMorning.plusMinutes(5),
            SnoozeRules.snoozeUntil(spec, 2, fridayMorning)
        )
        assertNull(SnoozeRules.snoozeUntil(spec, 3, fridayMorning))
        assertEquals(1, SnoozeRules.remaining(spec, 2))
        assertEquals(0, SnoozeRules.remaining(spec, 9))
        // Max 0 disables snooze entirely.
        assertFalse(SnoozeRules.canSnooze(spec.copy(snoozeMax = 0), 0))
    }

    @Test
    fun `gentle wake ramps monotonically from floor to full`() {
        val ramp = 60
        assertEquals(
            GentleWake.VOLUME_FLOOR,
            GentleWake.volume(0.0, ramp, gentle = true), 0.001f
        )
        assertEquals(1f, GentleWake.volume(60.0, ramp, gentle = true), 0.001f)
        assertEquals(1f, GentleWake.volume(600.0, ramp, gentle = true), 0.001f)
        var previous = 0f
        for (second in 0..60 step 5) {
            val volume = GentleWake.volume(second.toDouble(), ramp, true)
            assertTrue(volume >= previous)
            previous = volume
        }
        // Not gentle = full immediately, on every channel.
        assertEquals(1f, GentleWake.volume(0.0, ramp, gentle = false), 0.001f)
        assertEquals(255, GentleWake.vibrationAmplitude(0.0, ramp, false))
        assertEquals(1f, GentleWake.lightBrightness(0.0, ramp, false), 0.001f)
        // Gentle channels stay in range.
        assertTrue(GentleWake.vibrationAmplitude(0.0, ramp, true) in 1..255)
        assertEquals(
            GentleWake.LIGHT_FLOOR,
            GentleWake.lightBrightness(0.0, ramp, true), 0.001f
        )
    }

    @Test
    fun `timer start pause resume cancel math`() {
        val idle = TimerSpec(id = "t", durationMs = 600_000)
        val running = TimerMath.start(idle, nowMs = 1_000)
        assertEquals(TimerState.RUNNING, running.state)
        assertEquals(601_000L, running.endAtMs)
        assertEquals(540_000L, TimerMath.remaining(running, 61_000))
        assertFalse(TimerMath.isFinished(running, 61_000))
        assertTrue(TimerMath.isFinished(running, 601_000))

        val paused = TimerMath.pause(running, 61_000)
        assertEquals(TimerState.PAUSED, paused.state)
        assertEquals(540_000L, TimerMath.remaining(paused, 999_999))

        val resumed = TimerMath.resume(paused, 100_000)
        assertEquals(640_000L, resumed.endAtMs)

        val cancelled = TimerMath.cancel(resumed)
        assertEquals(TimerState.IDLE, cancelled.state)
        assertEquals(600_000L, TimerMath.remaining(cancelled, 0))

        assertEquals(0.5f, TimerMath.progress(running, 301_000), 0.001f)
        assertEquals(1f, TimerMath.progress(idle.copy(durationMs = 0), 0), 0.001f)
    }

    @Test
    fun `duration formatting`() {
        assertEquals("0:00", TimerMath.formatDuration(0))
        assertEquals("1:00", TimerMath.formatDuration(59_500))
        assertEquals("12:34", TimerMath.formatDuration(754_000))
        assertEquals("1:02:03", TimerMath.formatDuration(3_723_000))
        assertEquals("12:34.5", TimerMath.formatStopwatch(754_500))
        assertEquals("0:00.0", TimerMath.formatStopwatch(0))
    }

    @Test
    fun `stopwatch legs laps and splits`() {
        var watch = StopwatchState().start(1_000)
        assertEquals(5_000L, watch.elapsed(6_000))
        watch = watch.lap(6_000)
        watch = watch.pause(11_000)
        assertEquals(10_000L, watch.elapsed(99_000))
        watch = watch.start(20_000).lap(25_000)
        assertEquals(listOf(5_000L, 15_000L), watch.lapsMs)
        assertEquals(listOf(5_000L, 10_000L), watch.splits())
        assertEquals(StopwatchState(), watch.reset())
        // Lap while paused is a no-op.
        assertEquals(
            watch.pause(25_000),
            watch.pause(25_000).lap(30_000)
        )
    }

    @Test
    fun `settings clamp and seed new alarms`() {
        val settings = ClockSettings(
            snoozeMinutes = 999, snoozeMax = -1,
            gentleRampSeconds = 99_999, defaultTargetKind = "habit"
        ).clamped()
        assertEquals(60, settings.snoozeMinutes)
        assertEquals(0, settings.snoozeMax)
        assertEquals(600, settings.gentleRampSeconds)
        val seeded = settings.newAlarm("x", 6, 30)
        assertEquals(AlarmTargetKind.HABIT, seeded.targetKind)
        assertEquals(60, seeded.snoozeMinutes)
        assertEquals(
            AlarmTargetKind.NONE,
            ClockSettings().newAlarm("y", 6, 30).targetKind
        )
    }
}
