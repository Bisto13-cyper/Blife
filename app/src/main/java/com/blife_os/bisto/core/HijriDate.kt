package com.blife_os.bisto.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One day in the Hijri calendar: a year, a month (1..12) and a day (1..30).
 *
 * This type is only a container. Where the date comes from is decided by the caller: on the phone
 * it is the platform's own Umm al-Qura calendar (`com.blife_os.bisto.ui.components.DeviceHijri`),
 * because a Hijri date that is a day out shows up on Ramadan and Eid and reads as a bug.
 */
data class HijriDate(val year: Int, val month: Int, val day: Int) {

    /** 1..12, so a caller can index a month list without checking. */
    val safeMonth: Int get() = month.coerceIn(1, 12)

    val safeDay: Int get() = day.coerceIn(1, 30)
}

/**
 * Ages, in both calendars. Both take the two dates they compare, so this file never needs to know
 * which calendar produced the Hijri pair.
 */
object Ages {

    /** Whole Gregorian years between two days; 0 when the second is not after the first. */
    fun years(birth: LocalDate, today: LocalDate): Int =
        if (today.isBefore(birth)) 0 else ChronoUnit.YEARS.between(birth, today).toInt()

    /** Whole Hijri years, counted the way a person counts: the day has to have come round again. */
    fun hijriYears(birth: HijriDate, today: HijriDate): Int {
        var years = today.year - birth.year
        if (today.safeMonth < birth.safeMonth ||
            (today.safeMonth == birth.safeMonth && today.safeDay < birth.safeDay)
        ) {
            years -= 1
        }
        return years.coerceAtLeast(0)
    }

    /** True on the day itself, in whichever calendar the pair belongs to. */
    fun isToday(birthMonth: Int, birthDay: Int, todayMonth: Int, todayDay: Int): Boolean =
        birthMonth == todayMonth && birthDay == todayDay
}

/**
 * TEST-ONLY arithmetic Hijri conversion. It is never the path the app displays: the phone uses the
 * platform's Umm al-Qura calendar. This exists so the age arithmetic above has a second date to be
 * checked against off-device, and so a future reader can see what "the same day in another
 * calendar" means. If it ever disagrees with the platform calendar, the platform is right.
 *
 * The conversion is the standard arithmetic (Kuwaiti) algorithm: the Islamic year is 354 or 355
 * days in a 30-year cycle, with no sighting and no leap-second correction.
 */
object HijriArithmetic {

    fun of(date: LocalDate): HijriDate {
        val jd = julianDay(date.year, date.monthValue, date.dayOfMonth)
        var l = (jd - 1948440 + 10632).toInt()
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = (10985 - l) / 5316 * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - (30 - j) / 15 * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l) / 709
        val day = l - (709 * month) / 24
        val year = 30 * n + j - 30
        return HijriDate(year, month, day)
    }

    /** The Julian day number of a Gregorian date, at noon, which is what the algorithm expects. */
    fun julianDay(year: Int, month: Int, day: Int): Long {
        var y = year
        var m = month
        if (m < 3) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        return (365.25 * (y + 4716)).toLong() + (30.6001 * (m + 1)).toLong() + day + b - 1524
    }
}
