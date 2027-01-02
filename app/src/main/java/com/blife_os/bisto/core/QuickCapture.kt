package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.Priority
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * One line in, one task out.
 *
 * Written for the case this app is actually used in: a person at 2 AM who wants to write
 * "بكرة 3 العصر مراجعة #دراسة !مهم" and go back to sleep, not fill a form. Everything it cannot
 * understand stays in the title, so a wrong guess costs nothing.
 */
data class QuickCaptureResult(
    val title: String,
    val date: LocalDate,
    val time: LocalTime? = null,
    val priority: Priority = Priority.NORMAL,
    val tags: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val original: String = ""
)

object QuickCaptureParser {

    private val MORNING = setOf("الصبح", "الصباح", "الفجر", "بالفجر")
    private val LATE = setOf("الضهر", "الظهر", "العصر", "المغرب", "بالليل", "الليل", "بالعشا", "العشا")

    private val WEEKDAYS: Map<String, DayOfWeek> = mapOf(
        "السبت" to DayOfWeek.SATURDAY, "سبت" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "الاحد" to DayOfWeek.SUNDAY, "الأحد" to DayOfWeek.SUNDAY, "حد" to DayOfWeek.SUNDAY,
        "sun" to DayOfWeek.SUNDAY, "sunday" to DayOfWeek.SUNDAY,
        "الاتنين" to DayOfWeek.MONDAY, "الاثنين" to DayOfWeek.MONDAY, "اتنين" to DayOfWeek.MONDAY,
        "mon" to DayOfWeek.MONDAY, "monday" to DayOfWeek.MONDAY,
        "التلات" to DayOfWeek.TUESDAY, "الثلاثاء" to DayOfWeek.TUESDAY, "تلات" to DayOfWeek.TUESDAY,
        "tue" to DayOfWeek.TUESDAY, "tuesday" to DayOfWeek.TUESDAY,
        "الاربع" to DayOfWeek.WEDNESDAY, "الأربع" to DayOfWeek.WEDNESDAY, "الاربعاء" to DayOfWeek.WEDNESDAY,
        "الأربعاء" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
        "الخميس" to DayOfWeek.THURSDAY, "خميس" to DayOfWeek.THURSDAY,
        "thu" to DayOfWeek.THURSDAY, "thursday" to DayOfWeek.THURSDAY,
        "الجمعة" to DayOfWeek.FRIDAY, "الجمعه" to DayOfWeek.FRIDAY, "جمعة" to DayOfWeek.FRIDAY,
        "جمعه" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY, "friday" to DayOfWeek.FRIDAY
    )

    fun parse(input: String, today: LocalDate, now: LocalTime? = null): QuickCaptureResult {
        val original = input.trim()
        if (original.isEmpty()) return QuickCaptureResult(title = "", date = today, original = original)

        val prepared = normalizeDigits(original)
            .replace("بعد بكرة", "بعدبكرة")
            .replace("بعد بكره", "بعدبكرة")
        val tokens = prepared.split(Regex("\\s+")).filter { it.isNotBlank() }

        var date = today
        var dateSet = false
        var time: LocalTime? = null
        var priority = Priority.NORMAL
        var duration: Int? = null
        val tags = mutableListOf<String>()
        val titleParts = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val clean = token.trim(',', '،', '.', ':', ';', '!', '؟', '?')

            if (time == null) {
                val match = matchTime(tokens, i)
                if (match != null) {
                    time = match.time
                    i = match.next
                    continue
                }
                // "بعد ساعة" and "in 30m" are the phrases a person uses at 2 AM, when the clock
                // time is the last thing they want to work out.
                val relative = matchRelative(tokens, i, now)
                if (relative != null) {
                    time = relative.time
                    if (relative.crossesMidnight) date = today.plusDays(1)
                    dateSet = true
                    i = relative.next
                    continue
                }
            }

            if (!dateSet) {
                val parsedDate = matchDate(clean.lowercase(), today)
                if (parsedDate != null) {
                    date = parsedDate
                    dateSet = true
                    i++
                    continue
                }
            }

            val matchedPriority = matchPriority(token.lowercase()) ?: matchPriority(clean.lowercase())
            if (matchedPriority != null) {
                priority = matchedPriority
                i++
                continue
            }

            if (clean.startsWith("#") && clean.length > 1) {
                tags += clean.removePrefix("#")
                i++
                continue
            }

            if (duration == null) {
                val dur = matchDuration(tokens, i)
                if (dur != null) {
                    duration = dur.minutes
                    i = dur.next
                    continue
                }
            }

            titleParts += token
            i++
        }

        val title = titleParts.joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim(',', '،', '.', '-', ':')
            .ifBlank { original }

        return QuickCaptureResult(
            title = title,
            date = date,
            time = time,
            priority = priority,
            tags = tags.distinct(),
            durationMinutes = duration,
            original = original
        )
    }

    private class TimeMatch(val time: LocalTime, val next: Int)

    private fun matchTime(tokens: List<String>, index: Int): TimeMatch? {
        val token = tokens[index].lowercase()

        if (token == "الساعة" || token == "الساعه") {
            val hour = tokens.getOrNull(index + 1)?.toIntOrNull() ?: return null
            if (hour !in 0..23) return null
            val part = tokens.getOrNull(index + 2)?.lowercase()
            if (part != null && isPartOfDay(part)) {
                return TimeMatch(hourOf(hour, part), index + 3)
            }
            return TimeMatch(LocalTime.of(hour, 0), index + 2)
        }

        Regex("^(\\d{1,2})[:.](\\d{2})$").find(token)?.let { m ->
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            if (h in 0..23 && min in 0..59) return TimeMatch(LocalTime.of(h, min), index + 1)
        }

        Regex("^(\\d{1,2})(am|pm|a\\.m|p\\.m|ص|م)$").find(token)?.let { m ->
            val h = m.groupValues[1].toInt()
            val suffix = m.groupValues[2]
            if (h in 1..12) {
                val pm = suffix.startsWith("p") || suffix == "م"
                val hour = when {
                    pm && h == 12 -> 12
                    pm -> h + 12
                    h == 12 -> 0
                    else -> h
                }
                return TimeMatch(LocalTime.of(hour, 0), index + 1)
            }
        }

        val bare = token.toIntOrNull()
        if (bare != null && bare in 0..23) {
            val next = tokens.getOrNull(index + 1)?.lowercase()
            if (next != null && isPartOfDay(next)) return TimeMatch(hourOf(bare, next), index + 2)
        }

        return null
    }

    private fun isPartOfDay(word: String): Boolean = word in MORNING || word in LATE

    private fun hourOf(hour: Int, part: String): LocalTime {
        val adjusted = when {
            part in LATE && hour < 12 -> hour + 12
            part in MORNING && hour == 12 -> 0
            else -> hour
        }
        return LocalTime.of(adjusted.coerceIn(0, 23), 0)
    }

    private fun matchDate(word: String, today: LocalDate): LocalDate? {
        when (word) {
            "today", "النهاردة", "النهارده", "اليوم" -> return today
            "tomorrow", "بكرة", "بكره", "غدا", "غداً" -> return today.plusDays(1)
            "بعدبكرة" -> return today.plusDays(2)
        }
        WEEKDAYS[word]?.let { target ->
            val days = (target.value - today.dayOfWeek.value + 7) % 7
            return today.plusDays(days.toLong())
        }
        Regex("^(\\d{1,2})[/-](\\d{1,2})([/-](\\d{4}))?$").find(word)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return null
            val month = m.groupValues[2].toIntOrNull() ?: return null
            if (day !in 1..31 || month !in 1..12) return null
            val year = m.groupValues[4].toIntOrNull() ?: today.year
            return runCatching { LocalDate.of(year, month, day) }.getOrNull()
                ?.let { if (m.groupValues[3].isNotEmpty()) it else if (it.isBefore(today)) it.plusYears(1) else it }
        }
        return null
    }

    private fun matchPriority(word: String): Priority? = when (word) {
        "!urgent", "!now", "عاجل", "مستعجل", "طارئ" -> Priority.URGENT
        "!high", "!important", "مهم" -> Priority.HIGH
        "!low", "بسيط" -> Priority.LOW
        "!normal", "عادي" -> Priority.NORMAL
        else -> null
    }

    private class RelativeMatch(val time: LocalTime, val crossesMidnight: Boolean, val next: Int)

    private fun matchRelative(tokens: List<String>, index: Int, now: LocalTime?): RelativeMatch? {
        if (now == null) return null
        val word = tokens[index].lowercase().trim(',', '،', '.')
        if (word != "بعد" && word != "in" && word != "خلال") return null
        val duration = matchDuration(tokens, index + 1) ?: return null
        val target = now.plusMinutes(duration.minutes.toLong())
        return RelativeMatch(
            time = target,
            crossesMidnight = target.isBefore(now),
            next = duration.next
        )
    }

    private class DurationMatch(val minutes: Int, val next: Int)

    private val MINUTE_UNITS = setOf("m", "min", "mins", "minute", "minutes", "د", "دقيقة", "دقايق", "دقائق")
    private val HOUR_UNITS = setOf("h", "hr", "hrs", "hour", "hours", "س", "ساعة", "ساعه", "ساعات")

    private fun matchDuration(tokens: List<String>, index: Int): DurationMatch? {
        val word = tokens[index].lowercase().trim(',', '،', '.', ':', ';')
        Regex("^(\\d{1,3})(m|min|mins|minute|minutes|د|دقيقة|دقايق|دقائق)$").find(word)?.let { m ->
            return DurationMatch(m.groupValues[1].toInt(), index + 1)
        }
        Regex("^(\\d{1,2})(h|hr|hrs|hour|hours|س|ساعة|ساعه|ساعات)$").find(word)?.let { m ->
            return DurationMatch(m.groupValues[1].toInt() * 60, index + 1)
        }
        if (word == "نص" || word == "نصف") {
            val next = tokens.getOrNull(index + 1)?.lowercase()
            if (next != null && (next == "ساعة" || next == "ساعه")) return DurationMatch(30, index + 2)
        }
        if (word == "ساعة" || word == "ساعه") return DurationMatch(60, index + 1)
        if (word == "ساعتين" || word == "ساعتان") return DurationMatch(120, index + 1)
        if (word == "دقيقتين" || word == "دقيقتان") return DurationMatch(2, index + 1)
        val number = word.toIntOrNull()
        if (number != null) {
            val next = tokens.getOrNull(index + 1)?.lowercase()?.trim(',', '،', '.')
            if (next != null) {
                if (next in MINUTE_UNITS) return DurationMatch(number, index + 2)
                if (next in HOUR_UNITS) return DurationMatch(number * 60, index + 2)
            }
        }
        return null
    }

    private fun normalizeDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            val mapped = when (ch) {
                in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                else -> ch
            }
            append(mapped)
        }
    }
}
