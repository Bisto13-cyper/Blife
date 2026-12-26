package com.blife_os.bisto.core

/**
 * What one line inside a block is. A block is a list of these, which is why a container block can
 * hold text, a to-do, a counter, a percentage item, a small sheet and a picture side by side.
 */
/**
 * What one line inside a level is. COUNTER is the spec's "Required" (a target and a counter),
 * REQUIRED_RESULT is a task finished by recording a result, CONTAINER holds other lines, and NOTE
 * and SHEET are the roadmap's own note and table, not the app's separate sections.
 */
enum class ItemKind { TEXT, TODO, REQUIRED, COUNTER, PERCENT, REQUIRED_RESULT, CONTAINER, SHEET, NOTE, PHOTO }

/** A line's progress, as a fraction of itself, 0..1. */
object ItemProgress {

    /**
     * How much of one line is done.
     *
     * A to-do is done or not. A counter is a number he raises, and its weight is what counts as
     * full, so 3 of 10 is three tenths. A percentage item is his own number, and it does not have
     * to reach 100 - a road that is 40% walked is 40% done, not unfinished.
     */
    fun fraction(kind: ItemKind, done: Boolean, value: Double?, weight: Double): Double = when (kind) {
        ItemKind.COUNTER -> {
            val target = if (weight > 0.0) weight else 1.0
            ((value ?: 0.0) / target).coerceIn(0.0, 1.0)
        }
        ItemKind.PERCENT -> ((value ?: 0.0) / 100.0).coerceIn(0.0, 1.0)
        // A recorded result finishes the line whatever the result is; a container is counted by
        // its children, never on its own.
        ItemKind.REQUIRED_RESULT -> if (done || value != null) 1.0 else 0.0
        ItemKind.CONTAINER -> 0.0
        ItemKind.NOTE -> if (done) 1.0 else 0.0
        ItemKind.TEXT -> if (done) 1.0 else 0.0
        ItemKind.REQUIRED, ItemKind.TODO, ItemKind.SHEET, ItemKind.PHOTO -> if (done) 1.0 else 0.0
    }

    /** The block's own percentage: each line by its weight, so a heavy line counts for more. */
    fun blockPercent(lines: List<Triple<ItemKind, Boolean, Double?>>, weights: List<Double>): Double? {
        if (lines.isEmpty() || lines.size != weights.size) return null
        val total = weights.sumOf { it.coerceAtLeast(0.0) }
        if (total <= 0.0) return null
        var sum = 0.0
        lines.forEachIndexed { index, line ->
            val weight = weights[index].coerceAtLeast(0.0)
            sum += fraction(line.first, line.second, line.third, weight) * weight
        }
        return (sum / total * 100.0).coerceIn(0.0, 100.0)
    }
}

/** One block as the map arranges it, without the database's own fields. */
data class MapStep(val id: Long, val size: MapSize, val pinned: Boolean = false)

/**
 * The rows of the map. A big block always has its own row; two small blocks that follow each other
 * share one, which is what "two small ones sit next to each other" means. A pinned note or picture
 * floats, so it takes no row at all.
 */
object MapRows {

    fun rows(steps: List<MapStep>): List<List<Long>> {
        val rows = mutableListOf<List<Long>>()
        var pending: Long? = null
        steps.filterNot { it.pinned }.forEach { step ->
            when (step.size) {
                MapSize.BIG -> {
                    pending?.let { rows.add(listOf(it)); pending = null }
                    rows.add(listOf(step.id))
                }
                MapSize.SMALL -> {
                    if (pending == null) pending = step.id
                    else {
                        rows.add(listOf(pending!!, step.id))
                        pending = null
                    }
                }
            }
        }
        pending?.let { rows.add(listOf(it)) }
        return rows
    }

    /** True when this small block is the second of a pair, so the map draws it beside its partner. */
    fun isSecondOfPair(rows: List<List<Long>>, id: Long): Boolean =
        rows.any { it.size == 2 && it[1] == id }
}

/** A point on an arrow, in the arrow's own box: x and y as fractions of its width and height. */
data class ArrowPoint(val x: Float, val y: Float)

/**
 * The three arrows he asked for, drawn as points so "they look different" is something a test can
 * check instead of something to argue about.
 *
 * STRAIGHT is the line itself. CURVED is one gentle bend. WINDING is a real wave: it crosses its
 * own middle line several times, which is what makes it read as a different arrow and not as a
 * slightly rounder version of the same one. The other two shapes are kept for what is already
 * stored and are drawn as they were.
 */
object ArrowGeometry {

    /** How many bends the wave makes. */
    const val WAVES = 3

    fun points(shape: ArrowShape, steps: Int = 40): List<ArrowPoint> = when (shape) {
        ArrowShape.STRAIGHT -> listOf(ArrowPoint(0f, 0f), ArrowPoint(1f, 1f))
        ArrowShape.CURVED -> (0..steps).map { index ->
            val t = index.toFloat() / steps
            // One gentle bend: it sags away from the line and comes back, once.
            val bend = 0.06f
            ArrowPoint(t, t - bend * kotlin.math.sin(Math.PI.toFloat() * t))
        }.normalised()
        ArrowShape.WINDING -> (0..steps).map { index ->
            val t = index.toFloat() / steps
            val wave = kotlin.math.sin(t * WAVES * 2f * Math.PI.toFloat()) * 0.18f
            ArrowPoint(t, t + wave)
        }.normalised()
        ArrowShape.DASHED -> listOf(ArrowPoint(0f, 0f), ArrowPoint(1f, 1f))
        ArrowShape.ZIGZAG -> (0..8).map { index ->
            val t = index.toFloat() / 8f
            ArrowPoint(t, if (index % 2 == 0) t * 0.6f else t * 0.6f + 0.25f)
        }.normalised()
    }

    /** Points kept inside the box, so an arrow never leaves its own strip. */
    private fun List<ArrowPoint>.normalised(): List<ArrowPoint> = map {
        ArrowPoint(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f))
    }

    /** The furthest the arrow strays from the straight line, as a fraction of the box. */
    fun deviation(shape: ArrowShape): Float {
        var worst = 0f
        points(shape).forEach { point ->
            val gap = kotlin.math.abs(point.y - point.x)
            if (gap > worst) worst = gap
        }
        return worst
    }

    /** How many times the arrow crosses its own middle line: a wave crosses, a bend does not. */
    fun crossings(shape: ArrowShape): Int {
        val straight = points(shape)
        var count = 0
        var previous = 0
        straight.forEach { point ->
            val side = when {
                point.y - point.x > 0.01f -> 1
                point.y - point.x < -0.01f -> -1
                else -> 0
            }
            if (side != 0 && previous != 0 && side != previous) count += 1
            if (side != 0) previous = side
        }
        return count
    }
}

/** Who did one block, and whether it is done. */
data class BlockOwner(val id: Long, val personId: Long?, val done: Boolean)

/** What share of a roadmap one person did, and the figure the settings screen shows. */
data class PersonShare(val personId: Long?, val done: Int, val total: Int, val percent: Double)

/**
 * The roadmap's own percentage does not depend on who did the work: it is what is done, full stop.
 * Who did it is a second reading, shown per person in the roadmap's settings.
 */
object RoadmapPeople {

    fun shares(blocks: List<BlockOwner>): List<PersonShare> {
        val total = blocks.size
        if (total == 0) return emptyList()
        return blocks.groupBy { it.personId }.map { (personId, mine) ->
            val done = mine.count { it.done }
            PersonShare(
                personId = personId,
                done = done,
                total = mine.size,
                percent = done.toDouble() / total * 100.0
            )
        }.sortedWith(compareByDescending<PersonShare> { it.percent }.thenBy { it.personId ?: Long.MAX_VALUE })
    }

    /** The block's owner as stored: empty means he did it himself. */
    fun owner(personId: Long?): Long? = personId?.takeIf { it > 0L }
}

/**
 * Work mode. The rule lives here, in one place, so no screen can invent its own version: in work
 * mode nothing is added, nothing is renamed, nothing is moved and nothing is deleted; only the
 * things that are interactive by nature answer - a to-do's tick, a counter's number, a percentage
 * he types, and a sheet's cells.
 */
object WorkMode {

    fun canAdd(workMode: Boolean): Boolean = !workMode

    fun canChangeStructure(workMode: Boolean): Boolean = !workMode

    fun canEditText(workMode: Boolean): Boolean = !workMode

    /** The exceptions: the things that are the work itself. */
    fun canTick(workMode: Boolean): Boolean = true

    fun canRaiseCounter(workMode: Boolean): Boolean = true

    fun canTypePercent(workMode: Boolean): Boolean = true

    fun canEditSheetCells(workMode: Boolean): Boolean = true

    /** A block's own percentage still moves in work mode, because ticking is allowed. */
    fun blockPercentMoves(workMode: Boolean): Boolean = true
}
