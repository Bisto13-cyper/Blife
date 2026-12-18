package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ThemeScheduleTest {

    private val slots = listOf(
        ThemeSlot(1, 6 * 60, ThemeMode.DARK, AccentChoice.SILVER, "morning"),
        ThemeSlot(2, 13 * 60, ThemeMode.LIGHT, AccentChoice.BLUE, "afternoon"),
        ThemeSlot(3, 18 * 60, ThemeMode.DARK, AccentChoice.AMBER, "evening"),
        ThemeSlot(4, 22 * 60, ThemeMode.AMOLED, AccentChoice.SILVER, "night")
    )

    private fun modeAt(minute: Int) = ThemeSchedule.resolve(slots, minute)?.mode

    @Test
    fun a_slot_starts_exactly_on_its_minute() {
        assertEquals(ThemeMode.DARK, modeAt(6 * 60))
        assertEquals(ThemeMode.LIGHT, modeAt(13 * 60))
        assertEquals(ThemeMode.AMOLED, modeAt(22 * 60))
    }

    @Test
    fun one_minute_before_a_start_the_previous_slot_still_rules() {
        assertEquals(ThemeMode.AMOLED, modeAt(6 * 60 - 1))   // still the night slot from yesterday
        assertEquals(ThemeMode.DARK, modeAt(13 * 60 - 1))
        assertEquals(ThemeMode.LIGHT, modeAt(18 * 60 - 1))
    }

    @Test
    fun the_last_slot_spans_midnight() {
        assertEquals(ThemeMode.AMOLED, modeAt(23 * 60 + 59))
        assertEquals(ThemeMode.AMOLED, modeAt(0))
        assertEquals(ThemeMode.AMOLED, modeAt(5 * 60 + 59))
    }

    @Test
    fun the_day_is_always_covered() {
        for (minute in 0 until 1440) {
            assertNotNull("no slot at $minute", ThemeSchedule.resolve(slots, minute))
        }
    }

    @Test
    fun minutes_until_the_next_boundary() {
        assertEquals(60, ThemeSchedule.minutesUntilNextBoundary(slots, 21 * 60))
        assertEquals(480, ThemeSchedule.minutesUntilNextBoundary(slots, 22 * 60))
        assertEquals(1, ThemeSchedule.minutesUntilNextBoundary(slots, 5 * 60 + 59))
        assertNull(ThemeSchedule.minutesUntilNextBoundary(emptyList(), 500))
    }

    @Test
    fun duplicate_starts_are_reported_and_not_hidden() {
        val bad = slots + ThemeSlot(5, 13 * 60, ThemeMode.AMOLED, AccentChoice.RED)
        assertTrue(ThemeSchedule.issues(bad).contains("duplicate"))
        assertTrue(ThemeSchedule.issues(emptyList()).contains("empty"))
        assertTrue(ThemeSchedule.issues(listOf(slots.first())).contains("single"))
        assertTrue(ThemeSchedule.issues(slots).isEmpty())
    }

    @Test
    fun slots_round_trip_through_storage() {
        val decoded = ThemeSchedule.decode(ThemeSchedule.encode(slots))
        assertEquals(slots.size, decoded.size)
        assertEquals(slots.map { it.startMinute }, decoded.map { it.startMinute })
        assertEquals(slots.map { it.mode }, decoded.map { it.mode })
        assertEquals(slots.map { it.accent }, decoded.map { it.accent })
        assertTrue(ThemeSchedule.decode("").isEmpty())
        assertTrue(ThemeSchedule.decode("garbage").isEmpty())
    }

    @Test
    fun follow_the_sun_moves_the_two_anchor_slots_only() {
        val moved = ThemeSchedule.withSunAnchors(slots, sunriseMinute = 5 * 60 + 20, sunsetMinute = 19 * 60 + 5)
        assertEquals(5 * 60 + 20, moved.first { it.id == 1 }.startMinute)
        assertEquals(19 * 60 + 5, moved.first { it.id == 3 }.startMinute)
        assertEquals(13 * 60, moved.first { it.id == 2 }.startMinute)
        assertEquals(22 * 60, moved.first { it.id == 4 }.startMinute)
        // and the schedule still covers the whole day afterwards
        for (minute in 0 until 1440) assertNotNull(ThemeSchedule.resolve(moved, minute))
    }

    @Test
    fun a_resolution_carries_the_slot_it_came_from() {
        val resolution = ThemeSchedule.resolution(slots, 14 * 60)
        assertEquals(ThemeMode.LIGHT, resolution?.mode)
        assertEquals(AccentChoice.BLUE, resolution?.accent)
        assertEquals(2, resolution?.slotId)
        assertEquals(13 * 60, resolution?.slotStartMinute)
    }

    @Test
    fun default_slots_cover_a_day_in_four_parts() {
        val defaults = ThemeSchedule.defaultSlots()
        assertEquals(4, defaults.size)
        assertEquals(listOf(360, 780, 1080, 1320), defaults.map { it.startMinute })
        assertTrue(ThemeSchedule.issues(defaults).isEmpty())
    }

    @Test
    fun sun_times_for_cairo_in_june_are_plausible() {
        val zone = ZoneId.of("Africa/Cairo")
        val times = SunTimes.of(LocalDate.of(2026, 6, 21), 30.04, 31.24, zone)
        assertNotNull(times)
        val sunrise = times!!.sunrise
        val sunset = times.sunset
        // Cairo, 21 June, on summer time (UTC+3): the sun rises just before 06:00 local and sets
        // just before 20:00. On standard time it would be an hour earlier, which is exactly the
        // kind of thing a clock-based schedule has to get right.
        assertTrue("sunrise $sunrise", sunrise.isAfter(LocalTime.of(5, 20)) && sunrise.isBefore(LocalTime.of(6, 30)))
        assertTrue("sunset $sunset", sunset.isAfter(LocalTime.of(19, 20)) && sunset.isBefore(LocalTime.of(20, 40)))
        assertTrue("sunset after sunrise", sunset.isAfter(sunrise))
    }

    @Test
    fun sun_times_on_the_equator_are_about_six_and_six() {
        val times = SunTimes.of(LocalDate.of(2026, 3, 21), 0.0, 0.0, ZoneId.of("UTC"))
        assertNotNull(times)
        assertTrue(times!!.sunrise.isAfter(LocalTime.of(5, 30)) && times.sunrise.isBefore(LocalTime.of(6, 30)))
        assertTrue(times.sunset.isAfter(LocalTime.of(17, 30)) && times.sunset.isBefore(LocalTime.of(18, 30)))
    }

    @Test
    fun the_poles_have_no_sunrise_to_report() {
        assertNull(SunTimes.of(LocalDate.of(2026, 6, 21), 78.0, 15.0, ZoneId.of("UTC")))
        assertNull(SunTimes.of(LocalDate.of(2026, 12, 21), -70.0, 15.0, ZoneId.of("UTC")))
    }
}
