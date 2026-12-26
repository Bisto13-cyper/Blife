package com.blife_os.bisto.core

/** How a stage depends on the stages that point at it. */
enum class Dependency { NONE, AND, OR }

/** One arrow on the map: from a level to another, with its shape and what it means. */
data class RoadEdge(
    val fromId: Long,
    val toId: Long,
    val shape: ArrowShape = ArrowShape.STRAIGHT,
    val dependency: Dependency = Dependency.NONE
)

/**
 * The arrows are real edges now, not an implication of the order blocks happen to sit in: one level
 * can point at several, and several can point at one.
 */
object Edges {

    fun outgoing(edges: List<RoadEdge>, id: Long): List<RoadEdge> = edges.filter { it.fromId == id }

    fun incoming(edges: List<RoadEdge>, id: Long): List<RoadEdge> = edges.filter { it.toId == id }

    /** A level nobody points at: the start of a path. */
    fun roots(edges: List<RoadEdge>, ids: List<Long>): List<Long> =
        ids.filter { id -> incoming(edges, id).isEmpty() }

    /**
     * Whether a stage is open to be worked on. No arrows into it means it is open. AND means every
     * stage pointing at it is finished; OR means any one of them is.
     */
    fun unlocked(edges: List<RoadEdge>, completed: Set<Long>, id: Long): Boolean {
        val into = incoming(edges, id)
        if (into.isEmpty()) return true
        val finished = into.count { it.fromId in completed }
        return when (into.first().dependency) {
            Dependency.AND -> finished == into.size
            Dependency.OR -> finished > 0
            Dependency.NONE -> true
        }
    }

    /** The first loop in the arrows, or null when there is none. A loop must never hang the screen. */
    fun cycle(edges: List<RoadEdge>): List<Long>? {
        val byFrom = edges.groupBy { it.fromId }
        val state = mutableMapOf<Long, Int>() // 0 unseen, 1 on the path, 2 done
        val path = mutableListOf<Long>()

        fun walk(id: Long): List<Long>? {
            when (state[id]) {
                1 -> return path.dropWhile { it != id } + id
                2 -> return null
            }
            state[id] = 1
            path.add(id)
            byFrom[id].orEmpty().forEach { edge ->
                walk(edge.toId)?.let { return it }
            }
            path.removeAt(path.lastIndex)
            state[id] = 2
            return null
        }

        edges.map { it.fromId }.distinct().forEach { start ->
            walk(start)?.let { return it }
        }
        return null
    }

    /** How many arrows leave each level, so the map knows where to fan them out from. */
    fun fanOut(edges: List<RoadEdge>): Map<Long, Int> = edges.groupingBy { it.fromId }.eachCount()

    /** The arrows that arrive at several levels from one, which is what the spec calls fanning out. */
    fun fans(edges: List<RoadEdge>): List<Long> = fanOut(edges).filterValues { it > 1 }.keys.toList()
}
