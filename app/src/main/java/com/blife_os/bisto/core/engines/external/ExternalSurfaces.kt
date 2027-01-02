package com.blife_os.bisto.core.engines.external

/**
 * G13 external surfaces, pure half: what may leave the app, in what
 * shape, and the switches that turn each surface off. The Android
 * half (external/) only renders these decisions.
 *
 * Privacy rules, enforced here so they can be tested:
 * - Lock-screen glance carries the next alarm *time* only — never
 *   the alarm label, purpose, task title or any user content.
 * - Home widgets may show the one-thing title because the user
 *   placed the widget on their own home screen, and a per-widget
 *   switch hides it.
 * - Nothing here needs the network; there is no INTERNET permission.
 */
data class SurfaceSettings(
    val widgetsEnabled: Boolean = true,
    val shareTargetEnabled: Boolean = true,
    val dynamicShortcutsEnabled: Boolean = true,
    /** Opt-in: an ongoing notification is visible to anyone holding
     *  the phone, so it starts off. */
    val lockGlanceEnabled: Boolean = false,
    /** Section ids the user chose for dynamic shortcuts, max 4. */
    val shortcutSectionIds: List<String> = DEFAULT_SHORTCUTS
) {
    companion object {
        val DEFAULT_SHORTCUTS = listOf("clock", "tasks", "notes")
        const val MAX_SHORTCUTS = 4
    }

    fun sanitised(knownSectionIds: Set<String>): SurfaceSettings = copy(
        shortcutSectionIds = shortcutSectionIds
            .filter { it in knownSectionIds }
            .distinct()
            .take(MAX_SHORTCUTS)
    )
}

object ShortcutSelection {
    fun encode(ids: List<String>): String =
        ids.distinct().take(SurfaceSettings.MAX_SHORTCUTS).joinToString(",")

    fun decode(stored: String?): List<String> {
        if (stored.isNullOrBlank()) return SurfaceSettings.DEFAULT_SHORTCUTS
        return stored.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(SurfaceSettings.MAX_SHORTCUTS)
    }

    /** Toggle one section; adding beyond the cap is refused, not evicting. */
    fun toggle(ids: List<String>, id: String): List<String> = when {
        id in ids -> ids - id
        ids.size >= SurfaceSettings.MAX_SHORTCUTS -> ids
        else -> ids + id
    }
}

/** Shared text, split into a title and a body for note/idea/task. */
data class ShareCapture(
    val title: String,
    val body: String,
    val fullText: String
) {
    val isEmpty: Boolean get() = fullText.isBlank()
}

object ShareCaptureParser {
    const val MAX_TITLE = 120
    const val MAX_TEXT = 20_000

    /**
     * ACTION_SEND payload: subject (if any) becomes the title,
     * otherwise the first line does. Text is capped so a huge share
     * cannot bloat a row; truncation is by character, never mid-word
     * for the title.
     */
    fun parse(subject: String?, text: String?): ShareCapture {
        val full = listOfNotNull(
            subject?.trim()?.takeIf { it.isNotEmpty() },
            text?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString("\n").take(MAX_TEXT)
        if (full.isBlank()) return ShareCapture("", "", "")
        val lines = full.lines()
        val first = lines.first().trim()
        val title = if (first.length <= MAX_TITLE) {
            first
        } else {
            first.take(MAX_TITLE).substringBeforeLast(' ', first.take(MAX_TITLE))
                .ifBlank { first.take(MAX_TITLE) }
        }
        val body = lines.drop(1).joinToString("\n").trim()
        return ShareCapture(title = title, body = body, fullText = full)
    }
}

/** What a home widget shows, decided purely. */
data class WidgetContent(
    val headline: String,
    val subline: String,
    val enabled: Boolean
)

object WidgetContentBuilder {

    /** "07:30" / "7:30 AM" from parts, locale-neutral digits. */
    fun formatTime(hour: Int, minute: Int, use24Hour: Boolean): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        return if (use24Hour) {
            "%02d:%02d".format(h, m)
        } else {
            val hour12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            "%d:%02d %s".format(hour12, m, if (h < 12) "AM" else "PM")
        }
    }

    /**
     * Next-alarm / one-thing widget. [alarmTime] null = no alarm set;
     * [oneThingTitle] shown only when the widget's own switch allows.
     * Disabled surfaces say so instead of showing stale content.
     */
    fun nextAlarmWidget(
        enabled: Boolean,
        alarmTime: String?,
        alarmLabel: String?,
        oneThingTitle: String?,
        showOneThing: Boolean,
        noAlarmText: String,
        disabledText: String
    ): WidgetContent {
        if (!enabled) return WidgetContent(disabledText, "", enabled = false)
        val headline = alarmTime ?: noAlarmText
        val subline = when {
            showOneThing && !oneThingTitle.isNullOrBlank() -> oneThingTitle
            !alarmLabel.isNullOrBlank() -> alarmLabel
            else -> ""
        }
        return WidgetContent(headline, subline, enabled = true)
    }

    /** Room glance (2×2): room name + how much lives in it. */
    fun roomGlanceWidget(
        enabled: Boolean,
        roomName: String?,
        placementCount: Int,
        nextAlarmTime: String?,
        emptyText: String,
        disabledText: String,
        itemsText: (Int) -> String
    ): WidgetContent {
        if (!enabled) return WidgetContent(disabledText, "", enabled = false)
        if (roomName.isNullOrBlank()) {
            return WidgetContent(emptyText, nextAlarmTime.orEmpty(), true)
        }
        val subline = listOfNotNull(
            itemsText(placementCount.coerceAtLeast(0)),
            nextAlarmTime?.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
        return WidgetContent(roomName, subline, enabled = true)
    }
}

/** Lock-screen glance decision: time only, opt-in, permission-honest. */
object LockGlance {

    data class Decision(val show: Boolean, val timeText: String)

    fun decide(
        enabled: Boolean,
        notificationsGranted: Boolean,
        alarmTime: String?
    ): Decision = when {
        !enabled -> Decision(show = false, timeText = "")
        !notificationsGranted -> Decision(show = false, timeText = "")
        alarmTime.isNullOrBlank() -> Decision(show = false, timeText = "")
        else -> Decision(show = true, timeText = alarmTime)
    }
}
