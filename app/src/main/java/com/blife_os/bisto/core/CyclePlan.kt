package com.blife_os.bisto.core

/**
 * One day of a cycle, with the things that day actually contains.
 * "Push: bench, ohp, dips" is one step whose label is Push and whose task list has three items.
 */
data class CycleStepTemplate(val label: String, val tasks: List<String> = emptyList())

/**
 * Cycle steps are written in one line:
 *   Push: bench, overhead press; Pull: rows, curls; Legs: squat, rdl; Rest
 * Steps are separated by ; or |, the label and its tasks by :, tasks by , .
 * Arabic commas and the Arabic semicolon are accepted too.
 */
object CyclePlanParser {

    private val STEP_SEPARATORS = listOf(";", "|", "؛")
    private val TASK_SEPARATORS = listOf(",", "،")
    private const val LABEL_SEPARATOR = ":"

    fun parse(raw: String): List<CycleStepTemplate> {
        if (raw.isBlank()) return emptyList()
        return split(raw, STEP_SEPARATORS)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { chunk ->
                val index = chunk.indexOf(LABEL_SEPARATOR)
                if (index <= 0) {
                    CycleStepTemplate(label = chunk.trim(), tasks = emptyList())
                } else {
                    val label = chunk.substring(0, index).trim()
                    val tasks = split(chunk.substring(index + 1), TASK_SEPARATORS)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    CycleStepTemplate(label = label.ifEmpty { chunk.trim() }, tasks = tasks)
                }
            }
    }

    fun format(steps: List<CycleStepTemplate>): String = steps.joinToString("; ") { step ->
        if (step.tasks.isEmpty()) step.label else "${step.label}: ${step.tasks.joinToString(", ")}"
    }

    fun labels(steps: List<CycleStepTemplate>): List<String> = steps.map { it.label }

    private fun split(raw: String, separators: List<String>): List<String> {
        var working = raw
        separators.forEach { working = working.replace(it, "\u0000") }
        return working.split("\u0000")
    }
}

object CyclePlanner {

    /** What a cycle day produces. A rest day produces nothing; a day with a list produces that list. */
    fun tasksFor(step: CycleStepTemplate?): List<String> {
        if (step == null) return emptyList()
        if (RecurrenceEngine.isRestLabel(step.label)) return emptyList()
        return if (step.tasks.isEmpty()) listOf(step.label) else step.tasks
    }
}
