package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The arithmetic Hijri helper. This is NOT the date the app shows: the phone shows the platform's
 * Umm al-Qura calendar (`ui/components/Hijri.kt`). This helper is here so the age arithmetic has a
 * second calendar to be checked against, and these tests pin the days it is known to get right.
 */
class HijriTest {

    private fun of(year: Int, month: Int, day: Int): HijriDate =
        HijriArithmetic.of(LocalDate.of(year, month, day))

    @Test
    fun `the first of Ramadan comes out as the first of Ramadan`() {
        assertEquals(HijriDate(1446, 9, 1), of(2025, 3, 1))
        assertEquals(HijriDate(1447, 9, 1), of(2026, 2, 18))
    }

    @Test
    fun `a birthday he knows lands on the day it landed on`() {
        assertEquals(HijriDate(1426, 5, 8), of(2005, 6, 15))
    }

    @Test
    fun `days run on without a gap or a repeat`() {
        var previous = of(2026, 1, 1)
        var day = LocalDate.of(2026, 1, 1)
        repeat(400) {
            day = day.plusDays(1)
            val next = HijriArithmetic.of(day)
            val wrapped = next.day == 1
            if (!wrapped) assertEquals(previous.day + 1, next.day)
            assertTrue(next.month in 1..12)
            assertTrue(next.day in 1..30)
            previous = next
        }
    }

    @Test
    fun `a hijri year is shorter than a gregorian one`() {
        val start = HijriArithmetic.of(LocalDate.of(2026, 1, 1))
        val yearLater = HijriArithmetic.of(LocalDate.of(2027, 1, 1))
        assertEquals(start.year + 1, yearLater.year)
        // The same gregorian day has moved further into the hijri year, which is how the two drift.
        assertTrue(yearLater.month > start.month || (yearLater.month == start.month && yearLater.day >= start.day))
    }

    @Test
    fun `a month index is clamped so a list can be indexed safely`() {
        assertEquals(12, HijriDate(1448, 13, 1).safeMonth)
        assertEquals(1, HijriDate(1448, 0, 1).safeMonth)
        assertEquals(30, HijriDate(1448, 1, 40).safeDay)
    }

    @Test
    fun `the julian day of a known date is the one every table agrees on`() {
        assertEquals(2451545L, HijriArithmetic.julianDay(2000, 1, 1))
    }
}
