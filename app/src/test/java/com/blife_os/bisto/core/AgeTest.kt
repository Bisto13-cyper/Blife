package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Age in both calendars, and the birthday typed as three boxes. */
class AgeTest {

    private val birthday = LocalDate.of(2005, 6, 15)

    @Test
    fun `gregorian age counts whole years only`() {
        assertEquals(20, Ages.years(birthday, LocalDate.of(2026, 6, 14)))
        assertEquals(21, Ages.years(birthday, LocalDate.of(2026, 6, 15)))
        assertEquals(21, Ages.years(birthday, LocalDate.of(2026, 6, 16)))
        assertEquals(21, Ages.years(birthday, LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `gregorian age never goes backwards past the birthday`() {
        assertEquals(0, Ages.years(birthday, LocalDate.of(2005, 6, 14)))
        assertEquals(0, Ages.years(birthday, LocalDate.of(2000, 1, 1)))
    }

    @Test
    fun `hijri age waits for the same hijri day`() {
        val birth = HijriDate(1426, 5, 8)
        assertEquals(21, Ages.hijriYears(birth, HijriDate(1447, 12, 29)))
        // The month has come round but the day has not: still the year before.
        assertEquals(20, Ages.hijriYears(birth, HijriDate(1447, 5, 7)))
        assertEquals(21, Ages.hijriYears(birth, HijriDate(1447, 5, 8)))
        assertEquals(0, Ages.hijriYears(birth, HijriDate(1426, 1, 1)))
    }

    @Test
    fun `today is the day itself in either calendar`() {
        assertTrue(Ages.isToday(6, 15, 6, 15))
        assertFalse(Ages.isToday(6, 15, 6, 16))
        assertFalse(Ages.isToday(6, 15, 7, 15))
    }

    @Test
    fun `a typed birthday has to be a real day`() {
        assertEquals(LocalDate.of(2005, 6, 15), DayInput.parse("2005", "6", "15"))
        assertNull(DayInput.parse("2005", "2", "31"))
        assertNull(DayInput.parse("2005", "13", "1"))
        assertNull(DayInput.parse("1800", "1", "1"))
        assertNull(DayInput.parse("", "", ""))
    }

    @Test
    fun `a birthday goes into the three boxes and comes back out`() {
        val parts = DayInput.parts("2005-06-15")
        assertEquals(Triple("2005", "6", "15"), parts)
        assertEquals("2005-06-15", DayInput.iso(DayInput.parse(parts.first, parts.second, parts.third)))
    }

    @Test
    fun `an empty birthday is no birthday, not a wrong one`() {
        assertTrue(DayInput.isEmpty("", "", ""))
        assertFalse(DayInput.isEmpty("2005", "", ""))
        assertNull(DayInput.parseIso(""))
        assertEquals("", DayInput.iso(null))
    }
}
