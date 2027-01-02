package com.blife_os.bisto.ui.components

import android.icu.util.Calendar
import android.icu.util.ULocale
import com.blife_os.bisto.core.HijriDate
import java.time.LocalDate
import java.time.ZoneId

/**
 * The Hijri date exactly as the phone knows it.
 *
 * This is the only place the app gets a Hijri date from: the platform's own Umm al-Qura calendar,
 * which is what decides Ramadan and Eid on the device. There is deliberately no arithmetic
 * fallback here. A date that is a day out would show up on a fast and read as a bug he cannot
 * explain, so when the platform cannot answer, the line is simply not drawn.
 */
object DeviceHijri {

    fun of(date: LocalDate): HijriDate? = runCatching {
        // The "islamic-umalqura" calendar keyword makes ICU build its Umm al-Qura calendar, which
        // is the same calendar the phone uses for Ramadan and Eid.
        val locale = ULocale.forLanguageTag("en-u-ca-islamic-umalqura")
        val calendar = android.icu.util.Calendar.getInstance(android.icu.util.TimeZone.getDefault(), locale)
        calendar.timeInMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        HijriDate(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH)
        )
    }.getOrNull()?.takeIf { it.year in 1300..1600 && it.month in 1..12 && it.day in 1..30 }

    fun today(): HijriDate? = of(LocalDate.now())
}
