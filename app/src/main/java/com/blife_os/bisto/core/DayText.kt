package com.blife_os.bisto.core

/**
 * Turns the day into text a person can paste into a message: a checklist, not a report.
 * Kept free of Android so the exact output can be tested.
 */
object DayText {

    data class Line(val title: String, val done: Boolean)

    fun build(dateLabel: String, lines: List<Line>): String {
        if (lines.isEmpty()) return ""
        val done = lines.count { it.done }
        val header = "$dateLabel  ·  $done/${lines.size}"
        return buildString {
            appendLine(header)
            lines.forEach { line ->
                append(if (line.done) "[x] " else "[ ] ")
                appendLine(line.title)
            }
        }.trimEnd()
    }
}
