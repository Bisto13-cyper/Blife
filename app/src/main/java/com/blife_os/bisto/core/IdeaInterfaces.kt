package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.IdeaKind

/**
 * Which face an idea opens with (Round 15, item 14). The kind column is the
 * stored truth for new ideas — ONE_LINE, TODO and FULL are explicit — but
 * to-do lists made before TODO existed were stored as FULL ideas whose page
 * is only checklist lines, so a FULL idea whose body is nothing but
 * checklist lines (and blanks) still opens as a to-do list. The first edit
 * there writes kind=TODO explicitly, and promoting to a full idea records
 * an override (see Preferences) so the legacy guess never traps it back.
 * Nothing here rewrites stored text: task edits flip or replace exactly
 * one checklist line and leave every other character — indent, ink markup,
 * blank lines, other pages — as it was.
 */
object IdeaInterfaces {

    enum class Face { ONE_LINE, TODO, FULL }

    /** One checklist line read as a task. [lineIndex] is into the page text's lines. */
    data class TodoTask(
        val lineIndex: Int,
        val text: String,
        val done: Boolean,
        val indent: String = ""
    )

    private val checkLine = Regex("^(\\s*)- \\[([ xX])](?: (.*))?$")

    /** The face for [kind] + [body]; [fullOverride] is the promoted-legacy marker. */
    fun face(kind: IdeaKind, body: String, fullOverride: Boolean = false): Face =
        when (kind) {
            IdeaKind.ONE_LINE -> Face.ONE_LINE
            IdeaKind.TODO -> Face.TODO
            IdeaKind.FULL ->
                if (!fullOverride && isLegacyTodo(body)) Face.TODO else Face.FULL
        }

    /**
     * A pre-TODO-kind to-do list: at least one checklist line and no other
     * words. An empty body is a new full idea, not a to-do list.
     */
    fun isLegacyTodo(body: String): Boolean {
        var sawTask = false
        for (line in body.lines()) {
            if (line.isBlank()) continue
            if (!checkLine.matches(line)) return false
            sawTask = true
        }
        return sawTask
    }

    /** Every checklist line in [pageText], in order; other lines are ignored here. */
    fun tasksIn(pageText: String): List<TodoTask> =
        pageText.lines().mapIndexedNotNull { index, line ->
            val match = checkLine.matchEntire(line) ?: return@mapIndexedNotNull null
            TodoTask(
                lineIndex = index,
                text = match.groupValues[3],
                done = match.groupValues[2].lowercase() == "x",
                indent = match.groupValues[1]
            )
        }

    /** True when the page holds words that are not checklist lines. */
    fun hasOtherContent(pageText: String): Boolean =
        pageText.lines().any { it.isNotBlank() && !checkLine.matches(it) }

    /** Flips exactly the checklist line at [lineIndex]; anything else is returned untouched. */
    fun toggleTask(pageText: String, lineIndex: Int): String {
        val lines = pageText.lines().toMutableList()
        val line = lines.getOrNull(lineIndex) ?: return pageText
        val match = checkLine.matchEntire(line) ?: return pageText
        val done = match.groupValues[2].lowercase() == "x"
        lines[lineIndex] = render(match.groupValues[1], !done, match.groupValues[3])
        return lines.joinToString("\n")
    }

    /** Replaces one task's words, keeping its indent and tick. Blank text removes nothing. */
    fun setTaskText(pageText: String, lineIndex: Int, text: String): String {
        val clean = text.replace("\n", " ").trim()
        if (clean.isEmpty()) return pageText
        val lines = pageText.lines().toMutableList()
        val line = lines.getOrNull(lineIndex) ?: return pageText
        val match = checkLine.matchEntire(line) ?: return pageText
        lines[lineIndex] = render(
            match.groupValues[1],
            match.groupValues[2].lowercase() == "x",
            clean
        )
        return lines.joinToString("\n")
    }

    /** Removes exactly one checklist line (and one separating blank line with it). */
    fun removeTask(pageText: String, lineIndex: Int): String {
        val lines = pageText.lines().toMutableList()
        val line = lines.getOrNull(lineIndex) ?: return pageText
        if (!checkLine.matches(line)) return pageText
        lines.removeAt(lineIndex)
        // The blank line that separated this task from the next goes with it,
        // so repeated deletes never pile up empty space.
        if (lineIndex < lines.size && lines[lineIndex].isBlank() &&
            lines.drop(lineIndex).any { it.isNotBlank() }
        ) {
            lines.removeAt(lineIndex)
        }
        return lines.joinToString("\n")
    }

    /** Removes every ticked task, leaving unticked tasks and other content in place. */
    fun clearCompleted(pageText: String): String {
        val kept = mutableListOf<String>()
        var previousWasRemovedTask = false
        for (line in pageText.lines()) {
            val match = checkLine.matchEntire(line)
            val done = match != null && match.groupValues[2].lowercase() == "x"
            if (done) {
                previousWasRemovedTask = true
                continue
            }
            if (previousWasRemovedTask && line.isBlank() && kept.lastOrNull()?.isBlank() == true) {
                continue
            }
            previousWasRemovedTask = false
            kept += line
        }
        return kept.joinToString("\n").trimEnd('\n')
    }

    /**
     * Appends a task to a page, separated by a blank line so BlockSplit cuts
     * it into its own CHECK block exactly like the seeded to-do lists.
     */
    fun appendTask(pageText: String, text: String): String {
        val clean = text.replace("\n", " ").trim()
        if (clean.isEmpty()) return pageText
        val task = render("", false, clean)
        val base = pageText.trimEnd('\n')
        return if (base.isBlank()) task else "$base\n\n$task"
    }

    fun render(indent: String, done: Boolean, text: String): String =
        indent + "- [" + (if (done) "x" else " ") + "]" +
            if (text.isEmpty()) " " else " $text"

    /**
     * The one-line face edits the idea itself as short text: the title is
     * the entry, and a body an older/imported one-line idea carries rides
     * under it instead of being hidden or dropped.
     */
    fun oneLineText(title: String, body: String): String =
        if (body.isBlank()) title else title + "\n" + body.trim()

    /** Splits edited one-line text back into title + body, keeping the kind. */
    fun splitOneLine(text: String): Pair<String, String> {
        val lines = text.trim().lines()
        if (lines.isEmpty()) return "" to ""
        return lines.first().trim() to lines.drop(1).joinToString("\n").trim()
    }
}
