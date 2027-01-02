package com.blife_os.bisto.core

import java.time.LocalDate

/**
 * A birthday typed the way a person types one: a year, a month and a day, in three small boxes.
 * Kept free of Android so the parsing can be tested, including the days that do not exist.
 */
object DayInput {

    /** The three boxes as text, empty when there is no date. */
    fun parts(iso: String?): Triple<String, String, String> {
        val date = parseIso(iso) ?: return Triple("", "", "")
        return Triple(date.year.toString(), date.monthValue.toString(), date.dayOfMonth.toString())
    }

    /** Null unless the three boxes make a real day: 31 February is not one. */
    fun parse(year: String, month: String, day: String): LocalDate? {
        val y = year.trim().toIntOrNull() ?: return null
        val m = month.trim().toIntOrNull() ?: return null
        val d = day.trim().toIntOrNull() ?: return null
        if (y !in 1900..2200) return null
        if (m !in 1..12) return null
        if (d !in 1..31) return null
        return runCatching { LocalDate.of(y, m, d) }.getOrNull()
    }

    fun parseIso(iso: String?): LocalDate? {
        if (iso.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(iso.trim()) }.getOrNull()
    }

    fun iso(date: LocalDate?): String = date?.toString().orEmpty()

    /** True when the boxes are empty, which means "no birthday", not "a wrong one". */
    fun isEmpty(year: String, month: String, day: String): Boolean =
        year.isBlank() && month.isBlank() && day.isBlank()
}
