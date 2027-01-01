package com.blife_os.bisto.core.engines.orbit

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Orbit layout engine (G8): pure geometry for ORBIT pages.
 *
 * One center node, concentric elliptical rings for the rest, moons
 * around cluster (group) nodes. The engine guarantees, for the
 * given box: every placed node is fully inside the box, nodes on a
 * ring do not overlap (ring capacity comes from circumference), and
 * anything that cannot fit is returned as overflow so the UI can
 * list it — nothing is silently lost off-screen. Order is the
 * caller's order (placement position); rotation is a display angle
 * only and never rewrites the saved order (MT39 returns to it).
 *
 * Units are abstract (dp in the UI). No Android, no Compose.
 */
data class OrbitItem(
    val id: String,
    /** Preferred node radius; the engine may shrink it to fit. */
    val radius: Double = 34.0,
    /** Non-null = moon of the cluster item with this id. */
    val moonOf: String? = null,
    /** Timeline orbit: today's items take the inner ring. */
    val today: Boolean = false
)

data class OrbitNode(
    val id: String,
    val x: Double,
    val y: Double,
    val radius: Double,
    /** -1 = center, 0.. = ring index, -2 = moon. */
    val ring: Int,
    val angleDeg: Double,
    val moonOf: String? = null,
    /** True when it could not fit: UI lists it in the fallback. */
    val overflow: Boolean = false
) {
    val isCenter: Boolean get() = ring == -1
    val isMoon: Boolean get() = ring == -2
}

data class OrbitConfig(
    val centerId: String? = null,
    val zoom: Double = 1.0,
    val rotationDeg: Double = 0.0,
    val timeline: Boolean = false,
    val showMoons: Boolean = true
)

object OrbitEngine {
    val ZOOM_LEVELS = listOf(0.75, 1.0, 1.25, 1.5)
    const val MIN_NODE_RADIUS = 20.0
    const val LABEL_MIN_RADIUS = 24.0
    private const val GAP = 14.0
    private const val EDGE_PAD = 6.0

    fun clampZoom(zoom: Double): Double =
        zoom.coerceIn(ZOOM_LEVELS.first(), ZOOM_LEVELS.last())

    /** Next zoom level in [direction] (+1 in, -1 out), clamped. */
    fun stepZoom(zoom: Double, direction: Int): Double {
        val levels = ZOOM_LEVELS
        val idx = levels.indices.minByOrNull {
            kotlin.math.abs(levels[it] - zoom)
        } ?: 1
        return levels[(idx + direction).coerceIn(0, levels.lastIndex)]
    }

    /** Labels stay readable: hidden only for tiny nodes at low zoom. */
    fun labelVisible(radius: Double, zoom: Double, showLabels: Boolean): Boolean =
        showLabels && radius * zoom >= LABEL_MIN_RADIUS

    /**
     * Fallback list is offered automatically when the box is too
     * small or there are more top-level items than rings can hold
     * at minimum node size (Orbit Fallback List).
     */
    fun fallbackNeeded(items: List<OrbitItem>, width: Double, height: Double): Boolean {
        if (width < 320.0 || height < 320.0) return true
        val top = items.count { it.moonOf == null }
        return top > capacity(width, height, MIN_NODE_RADIUS) + 1
    }

    /** How many ring nodes fit (excluding the center) at [radius]. */
    fun capacity(width: Double, height: Double, radius: Double): Int {
        val rings = ringRadii(width, height, radius, radius * 1.35)
        return rings.sumOf { ringCapacity(it, radius) }
    }

    private fun ringCapacity(ringRadius: Double, nodeRadius: Double): Int {
        if (ringRadius <= 0) return 0
        val circumference = 2 * PI * ringRadius
        return max(1, (circumference / (2 * nodeRadius + GAP)).toInt())
    }

    /**
     * Ring radii (vertical) that fit inside the box: first ring
     * clears the center, each next clears the previous ring's nodes.
     */
    private fun ringRadii(
        width: Double, height: Double, nodeRadius: Double, centerRadius: Double
    ): List<Double> {
        val maxR = min(width, height) / 2 - nodeRadius - EDGE_PAD
        val radii = mutableListOf<Double>()
        var r = centerRadius + GAP + nodeRadius
        while (r <= maxR && radii.size < 4) {
            radii += r
            r += 2 * nodeRadius + GAP
        }
        return radii
    }

    fun layout(
        items: List<OrbitItem>,
        width: Double,
        height: Double,
        config: OrbitConfig = OrbitConfig()
    ): List<OrbitNode> {
        if (items.isEmpty() || width <= 0 || height <= 0) return emptyList()
        val zoom = clampZoom(config.zoom)
        val topLevel = items.filter { it.moonOf == null }
        val center = topLevel.firstOrNull { it.id == config.centerId }
            ?: topLevel.firstOrNull()
        val cx = width / 2
        val cy = height / 2
        val out = mutableListOf<OrbitNode>()
        if (center == null) return emptyList()

        // Shrink nodes until rings fit, never below the minimum;
        // what still does not fit becomes overflow, not overlap.
        var nodeRadius = (topLevel.maxOfOrNull { it.radius } ?: 34.0) * zoom
        val wanted = topLevel.size - 1
        while (nodeRadius > MIN_NODE_RADIUS &&
            capacity(width, height, nodeRadius) < wanted
        ) {
            nodeRadius -= 2.0
        }
        nodeRadius = max(nodeRadius, MIN_NODE_RADIUS)
        val centerRadius = min(nodeRadius * 1.35, min(width, height) / 2 - EDGE_PAD)
        out += OrbitNode(center.id, cx, cy, centerRadius, ring = -1, angleDeg = 0.0)

        var rest = topLevel.filter { it.id != center.id }
        if (config.timeline) {
            // Today's items first: they fill the inner ring (live).
            rest = rest.sortedByDescending { it.today }
        }
        val rings = ringRadii(width, height, nodeRadius, centerRadius)
        var index = 0
        rings.forEachIndexed { ringIdx, ringR ->
            if (index >= rest.size) return@forEachIndexed
            val cap = ringCapacity(ringR, nodeRadius)
            val take = min(cap, rest.size - index)
            // Ellipse: wider than tall on wide boxes, still in bounds.
            val rx = min(width / 2 - nodeRadius - EDGE_PAD, ringR * 1.3)
            val ry = min(height / 2 - nodeRadius - EDGE_PAD, ringR)
            val stagger = if (ringIdx % 2 == 0) -90.0 else -90.0 + 180.0 / max(take, 1)
            for (i in 0 until take) {
                val item = rest[index++]
                val angle = stagger + config.rotationDeg + i * 360.0 / take
                val rad = angle * PI / 180.0
                val r = min(item.radius * zoom, nodeRadius)
                    .coerceAtLeast(MIN_NODE_RADIUS * 0.8)
                out += OrbitNode(
                    id = item.id,
                    x = (cx + rx * cos(rad)).coerceIn(r + EDGE_PAD, width - r - EDGE_PAD),
                    y = (cy + ry * sin(rad)).coerceIn(r + EDGE_PAD, height - r - EDGE_PAD),
                    radius = r, ring = ringIdx, angleDeg = angle
                )
            }
        }
        // Overflow: listed by the UI, never dropped or off-screen.
        while (index < rest.size) {
            val item = rest[index++]
            out += OrbitNode(
                item.id, cx, cy, MIN_NODE_RADIUS, ring = 99,
                angleDeg = 0.0, overflow = true
            )
        }

        if (config.showMoons) {
            val byId = out.associateBy { it.id }
            val moons = items.filter { it.moonOf != null }
                .groupBy { it.moonOf!! }
            moons.forEach { (parentId, members) ->
                val parent = byId[parentId] ?: return@forEach
                if (parent.overflow) return@forEach
                val moonR = max(MIN_NODE_RADIUS * 0.75, parent.radius * 0.55)
                val orbitR = parent.radius + moonR + 6.0
                // Fan moons on the outward arc so they clear the ring.
                val outward = if (parent.isCenter) -90.0 else parent.angleDeg
                val spread = min(200.0, members.size * 55.0)
                members.forEachIndexed { i, moon ->
                    val angle = if (members.size == 1) outward
                    else outward - spread / 2 + spread * i / (members.size - 1)
                    val rad = angle * PI / 180.0
                    out += OrbitNode(
                        id = moon.id,
                        x = (parent.x + orbitR * cos(rad))
                            .coerceIn(moonR + EDGE_PAD, width - moonR - EDGE_PAD),
                        y = (parent.y + orbitR * sin(rad))
                            .coerceIn(moonR + EDGE_PAD, height - moonR - EDGE_PAD),
                        radius = moonR, ring = -2, angleDeg = angle,
                        moonOf = parentId
                    )
                }
            }
        }
        return out
    }

    // ---- Calm motion (MT38/MT39) ----------------------------------

    /**
     * Auto-rotate step (MT38): slow, off by default at the settings
     * layer, and paused while touching or editing. Returns the new
     * display rotation in degrees.
     */
    fun autoRotateStep(
        rotationDeg: Double,
        dtMs: Long,
        speedDegPerSec: Double,
        enabled: Boolean,
        touching: Boolean,
        calm: Boolean
    ): Double {
        if (!enabled || touching) return rotationDeg
        val speed = speedDegPerSec.coerceIn(0.5, 12.0) * if (calm) 0.5 else 1.0
        return rotationDeg + speed * dtMs / 1000.0
    }

    data class Momentum(val rotationDeg: Double, val velocityDegPerSec: Double)

    /**
     * Manual rotate with momentum (MT39): velocity decays, then a
     * gentle spring returns the display to the saved order (0°).
     * [settled] tells the UI it can stop animating.
     */
    fun momentumStep(state: Momentum, dtMs: Long): Momentum {
        val dt = dtMs.coerceIn(0, 64) / 1000.0
        if (dt == 0.0) return state
        var rotation = state.rotationDeg + state.velocityDegPerSec * dt
        var velocity = state.velocityDegPerSec * Math.pow(0.12, dt) // decay
        if (kotlin.math.abs(velocity) < 18.0) {
            // Spring home: ease toward the nearest full turn of 0.
            val target = Math.round(rotation / 360.0) * 360.0
            rotation += (target - rotation) * min(1.0, dt * 3.5)
            velocity = 0.0
            if (kotlin.math.abs(target - rotation) < 0.05) rotation = target
        }
        return Momentum(rotation, velocity)
    }

    fun momentumSettled(state: Momentum): Boolean =
        state.velocityDegPerSec == 0.0 &&
            kotlin.math.abs(state.rotationDeg -
                Math.round(state.rotationDeg / 360.0) * 360.0) < 0.05
}
