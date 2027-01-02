package com.blife_os.bisto.core

/**
 * What a level can hold. These are the seven the spec names, plus a plain line of text so a level
 * can explain itself. They are not one block with different names: each has its own data and its own
 * behaviour in working mode.
 */
enum class ContentKind { TEXT, TODO, REQUIRED, REQUIRED_RESULT, CONTAINER, SHEET, NOTE, PICTURE }

/**
 * One line inside a level.
 *
 * A to-do is done or not. A Required line is a target and a counter and is only complete when he
 * confirms it, even at the target. A Required-with-result line is complete the moment a result is
 * saved, whatever the result was. A container holds other lines and never another container.
 */
data class ContentLine(
    val id: Long = 0L,
    val kind: ContentKind = ContentKind.TODO,
    val title: String = "",
    val done: Boolean = false,
    /** Required: what he set out to do, and how far he has got. */
    val target: Double = 0.0,
    val current: Double = 0.0,
    /** Required: he has seen the target reached and said yes. Never implied by the counter. */
    val confirmed: Boolean = false,
    /** Required with result: the result he recorded, and whether one is recorded at all. */
    val result: Double? = null,
    /** A free percentage line, 0..100, which does not have to reach 100. */
    val percent: Double? = null,
    /** How much this line counts towards the level. */
    val weight: Double = 1.0,
    /** The container this line sits in, if any. */
    val parentId: Long? = null
)

object Levels {

    /** True when this line is finished, in the way its own kind finishes. */
    fun isComplete(line: ContentLine): Boolean = when (line.kind) {
        ContentKind.TODO -> line.done
        ContentKind.TEXT -> true
        ContentKind.REQUIRED -> line.target > 0.0 && line.current >= line.target && line.confirmed
        ContentKind.REQUIRED_RESULT -> line.result != null
        ContentKind.CONTAINER -> true
        ContentKind.SHEET, ContentKind.NOTE, ContentKind.PICTURE -> line.done
    }

    /** How much of one line is done, 0..1, never below zero and never above one. */
    fun progress(line: ContentLine): Double = when (line.kind) {
        ContentKind.REQUIRED -> when {
            line.target <= 0.0 -> if (line.confirmed) 1.0 else 0.0
            // Reaching the target is not finishing it: only his confirmation is.
            line.current < line.target -> (line.current / line.target).coerceIn(0.0, 1.0)
            else -> if (line.confirmed) 1.0 else 0.999
        }
        ContentKind.REQUIRED_RESULT -> if (line.result != null) 1.0 else 0.0
        ContentKind.TEXT -> 0.0
        else -> if (isComplete(line)) 1.0 else 0.0
    }

    /**
     * The level's own percentage: every line by its weight, with a container counted by its children
     * and never on its own. Null when the level has nothing that can be done, so the screen can show
     * a dash instead of a made-up zero.
     */
    fun levelPercent(lines: List<ContentLine>): Double? {
        if (lines.isEmpty()) return null
        val parents = lines.filter { it.kind == ContentKind.CONTAINER }
        // A line inside a container is counted through its container, never twice.
        val counted = lines.filter {
            it.kind != ContentKind.CONTAINER && it.kind != ContentKind.TEXT && it.parentId == null
        }
        if (counted.isEmpty()) return null
        val total = counted.sumOf { it.weight.coerceAtLeast(0.0) } + parents.size
        if (total <= 0.0) return null
        var sum = 0.0
        counted.forEach { line ->
            sum += progress(line) * line.weight.coerceAtLeast(0.0)
        }
        parents.forEach { parent ->
            // Inside its own container, a line is a top-level line again.
            val children = lines.filter { it.parentId == parent.id }.map { it.copy(parentId = null) }
            sum += (levelPercent(children) ?: 0.0) / 100.0
        }
        return (sum / total * 100.0).coerceIn(0.0, 100.0)
    }

    /** A container holds anything but another container; nothing may sit inside a sheet or a note. */
    fun canContain(parent: ContentKind, child: ContentKind): Boolean = when (parent) {
        ContentKind.CONTAINER -> child != ContentKind.CONTAINER
        else -> false
    }

    /** The target has been reached but he has not confirmed it yet: the screen offers the button. */
    fun awaitingConfirmation(line: ContentLine): Boolean =
        line.kind == ContentKind.REQUIRED && line.target > 0.0 && line.current >= line.target && !line.confirmed

    /** He pressed the confirm button. */
    fun confirm(line: ContentLine): ContentLine =
        if (awaitingConfirmation(line)) line.copy(confirmed = true) else line

    /** The counter moves, and never below zero. Correcting it down is allowed. */
    fun moveCounter(line: ContentLine, by: Double): ContentLine =
        line.copy(current = (line.current + by).coerceAtLeast(0.0))

    /**
     * A new target. Raising it after the line was finished re-opens it, because the work he said was
     * done no longer covers what he is now asking for.
     */
    fun setTarget(line: ContentLine, target: Double): ContentLine {
        val clean = target.coerceAtLeast(0.0)
        val reopened = if (clean > line.current) line.copy(confirmed = false) else line
        return reopened.copy(target = clean)
    }

    /** A recorded result. Saving one is what completes the line; changing it does not undo that. */
    fun recordResult(line: ContentLine, result: Double?): ContentLine = line.copy(result = result)
}
