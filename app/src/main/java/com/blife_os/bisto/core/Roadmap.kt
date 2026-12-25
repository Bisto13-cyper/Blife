package com.blife_os.bisto.core

/** Where a step sits on the map. */
enum class MapPlacement { LEFT, CENTER, RIGHT }

/** A step is either one big block or a pair of small ones. */
enum class MapSize { BIG, SMALL }

/** What fills the box as the work gets done. */
enum class FillStyle { PLAIN, WATER, GAS }

/** The three arrow shapes between one step and the next. */
enum class ArrowShape { STRAIGHT, CURVED, WINDING, DASHED, ZIGZAG }

/** What a block holds. Only BLOCK is built so far; SHEET and NOTE are in the model from the start. */
enum class MapBlockKind { BLOCK, CONTAINER, SHEET, NOTE, PHOTO, CHECKPOINT }

/** The finish line's metal, picked by the user. */
enum class Medal { NONE, BRONZE, SILVER, GOLD, DIAMOND }

/**
 * The arithmetic of a map: how much of a block is done, and how much of the whole map is done.
 * A block's percentage is what fills its box; the map's percentage is the average of its blocks,
 * so one heavy block cannot swallow the whole figure.
 */
object RoadmapMath {

    fun blockPercent(items: List<Pair<Boolean, Double>>): Double? {
        if (items.isEmpty()) return null
        val total = items.sumOf { it.second.coerceAtLeast(0.0) }
        if (total <= 0.0) return null
        val done = items.filter { it.first }.sumOf { it.second.coerceAtLeast(0.0) }
        return (done / total * 100.0).coerceIn(0.0, 100.0)
    }

    fun mapPercent(blockPercents: List<Double?>): Double? {
        val known = blockPercents.filterNotNull()
        if (known.isEmpty()) return null
        return (known.sum() / known.size).coerceIn(0.0, 100.0)
    }

    /** How much of the box is under the fill, 0..1, for drawing. */
    fun fillFraction(percent: Double?): Float =
        ((percent ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()

    fun format(percent: Double?): String = if (percent == null) "—" else "${Math.round(percent)}%"
}
