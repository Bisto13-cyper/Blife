package com.blife_os.bisto.core.engines.design

import java.time.LocalDate

/**
 * H10 — time inside the app, recorded on its own (not task time).
 * One total per day, stored as `yyyy-MM-dd=seconds;…`, pruned to the
 * last [KEEP_DAYS] days. Pure: the session timer in MainActivity only
 * measures foreground seconds and hands them here; turning recording
 * off stops new sessions and leaves the history readable until the
 * user clears it.
 */
object AppTimeLog {

    const val KEEP_DAYS = 90

    /** A single foreground stretch longer than this is a left-open app,
     *  not use; it is capped rather than recorded whole. */
    const val MAX_SESSION_SECONDS = 4 * 60 * 60

    fun decode(stored: String?): Map<LocalDate, Long> {
        if (stored.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<LocalDate, Long>()
        stored.split(';').forEach { part ->
            val pieces = part.split('=', limit = 2)
            if (pieces.size != 2) return@forEach
            val day = runCatching { LocalDate.parse(pieces[0].trim()) }
                .getOrNull() ?: return@forEach
            val seconds = pieces[1].trim().toLongOrNull() ?: return@forEach
            if (seconds > 0) out[day] = (out[day] ?: 0L) + seconds
        }
        return out
    }

    fun encode(log: Map<LocalDate, Long>): String =
        log.entries.filter { it.value > 0 }
            .sortedBy { it.key }
            .joinToString(";") { "${it.key}=${it.value}" }

    /**
     * Add one foreground session ending on [day]. Sessions under a
     * second and negative spans record nothing; the cap above keeps
     * a forgotten open app from inventing a day of use.
     */
    fun record(
        log: Map<LocalDate, Long>,
        day: LocalDate,
        sessionSeconds: Long
    ): Map<LocalDate, Long> {
        val seconds = sessionSeconds.coerceIn(0L, MAX_SESSION_SECONDS.toLong())
        if (seconds == 0L) return prune(log, day)
        val next = log.toMutableMap()
        next[day] = (next[day] ?: 0L) + seconds
        return prune(next, day)
    }

    fun prune(
        log: Map<LocalDate, Long>,
        today: LocalDate
    ): Map<LocalDate, Long> {
        val floor = today.minusDays((KEEP_DAYS - 1).toLong())
        return log.filterKeys { !it.isBefore(floor) && !it.isAfter(today) }
    }

    fun secondsOn(log: Map<LocalDate, Long>, day: LocalDate): Long =
        log[day] ?: 0L

    /** Inclusive range total, for the week row in the summary. */
    fun secondsBetween(
        log: Map<LocalDate, Long>,
        from: LocalDate,
        to: LocalDate
    ): Long = log.entries
        .filter { !it.key.isBefore(from) && !it.key.isAfter(to) }
        .sumOf { it.value }

    /** "2h 05m" / "12m" / "40s" — compact, locale-neutral digits. */
    fun format(seconds: Long): String {
        val total = seconds.coerceAtLeast(0L)
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        return when {
            hours > 0 -> "%dh %02dm".format(hours, minutes)
            minutes > 0 -> "${minutes}m"
            else -> "${total}s"
        }
    }
}

/** H10 switches: recording on, shows in summary on (proposal defaults). */
data class AppTimeSettings(
    val recordingEnabled: Boolean = true,
    val showInSummary: Boolean = true
)
