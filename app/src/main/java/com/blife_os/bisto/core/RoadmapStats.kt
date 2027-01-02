package com.blife_os.bisto.core

/**
 * The numbers the statistics screen shows, all of them counted from the roadmap's own rows.
 *
 * Nothing here is invented: a percentage is the same weighted percentage the map uses, a completed
 * level is one whose own percentage has reached 100, and a "required" line counts as done only when
 * he confirmed it. If a roadmap has no lines at all, its percentage is null rather than 0, because
 * there is nothing to be 0% of yet.
 */
data class RoadmapStats(
    val overallPercent: Double?,
    val levelsDone: Int,
    val levelsLeft: Int,
    val levels: List<LevelStat>,
    val tasksDone: Int,
    val tasksLeft: Int,
    val requiredDone: Double,
    val requiredTarget: Double,
    val resultsRecorded: Int,
    val history: List<DoneEntry>
) {
    val levelsTotal: Int get() = levelsDone + levelsLeft
    val tasksTotal: Int get() = tasksDone + tasksLeft

    /** How far the required lines have got, 0..1, or null when nothing was asked for. */
    val requiredFraction: Double?
        get() = if (requiredTarget <= 0.0) null else (requiredDone / requiredTarget).coerceIn(0.0, 1.0)
}

data class LevelStat(val blockId: Long, val title: String, val percent: Double?, val lines: Int)

/** One line that finished, and when. */
data class DoneEntry(val title: String, val levelTitle: String, val at: Long)

object RoadmapStatsMath {

    /**
     * @param blocks every block of the roadmap, in the order it appears on the road.
     * @param items every line of those blocks.
     */
    fun compute(
        blocks: List<Triple<Long, String, List<Triple<ItemKind, Boolean, Double?>>>>,
        items: List<ItemSnapshot>
    ): RoadmapStats {
        val levels = blocks.map { (id, title, lines) ->
            LevelStat(
                blockId = id,
                title = title,
                percent = ItemProgress.blockPercent(lines, lines.map { 1.0 }),
                lines = lines.size
            )
        }
        val done = levels.count { it.percent != null && it.percent >= 99.999 }
        val left = levels.count { it.percent == null || it.percent < 99.999 }

        val counted = items.filter { it.kind != ItemKind.CONTAINER }
        val tasksDone = counted.count { it.done }
        val tasksLeft = counted.size - tasksDone

        // Required lines only: what he asked for, and how far he got.
        val required = items.filter { it.kind == ItemKind.REQUIRED && it.target > 0.0 }
        val requiredTarget = required.sumOf { it.target }
        val requiredDone = required.sumOf { minOf(it.current, it.target) }

        val results = items.count { it.kind == ItemKind.REQUIRED_RESULT && it.resultValue != null }

        // Only what the data actually knows: lines that carry a finished time.
        val history = items
            .filter { it.done && it.doneAt != null }
            .sortedByDescending { it.doneAt }
            .take(30)
            .map { DoneEntry(it.title, it.levelTitle, it.doneAt!!) }

        // The roadmap's own percentage: every line by its weight, the same rule the blocks use.
        val allLines = blocks.flatMap { it.third }
        val weights = items.filter { it.kind != ItemKind.CONTAINER }.map { it.weight }
        val overall = ItemProgress.blockPercent(allLines, weights)

        return RoadmapStats(
            overallPercent = overall,
            levelsDone = done,
            levelsLeft = left,
            levels = levels,
            tasksDone = tasksDone,
            tasksLeft = tasksLeft,
            requiredDone = requiredDone,
            requiredTarget = requiredTarget,
            resultsRecorded = results,
            history = history
        )
    }
}

/** What the statistics need to know about one line. */
data class ItemSnapshot(
    val title: String,
    val levelTitle: String,
    val kind: ItemKind,
    val done: Boolean,
    val weight: Double,
    val target: Double,
    val current: Double,
    val resultValue: Double?,
    val doneAt: Long?
)
