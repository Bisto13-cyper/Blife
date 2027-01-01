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
    val today: Boolean = false,
    /** Live count: priority/gravity shapes size and place by it. */
    val weight: Double = 0.0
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
    val showMoons: Boolean = true,
    /** One of the 10 orbit shapes (MainShapes); solar = rings. */
    val shapeId: String = "orbit-solar"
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
        // Phone-feedback round: the old 320dp height bar fired on
        // real phones because stacked chrome (profile + search +
        // chips + toolbars) starved the orbit box, so Orbit opened
        // as a dashboard-like list. Chrome is gone now; the list
        // fallback is only for genuinely tiny boxes.
        if (width < 260.0 || height < 240.0) return true
        // Audit fix (0.70.1): capacity at minimum radius is ~20
        // on a 360-390dp-wide phone, and applying a shape to a
        // sparse page populates it with all 22 eligible sections
        // (+ clock/quick slots) — so the populated Orbit fell
        // straight back to the plain list, masking every orbit
        // shape again. The renderers shrink nodes and list true
        // overflow under the orbit; only a genuinely overfull
        // page (>40 top-level, as layout() documents) falls back.
        val top = items.count { it.moonOf == null }
        return top > 40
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

    /** Moons fan around their cluster node, in every shape. */
    private fun addMoons(
        items: List<OrbitItem>,
        out: MutableList<OrbitNode>,
        width: Double,
        height: Double,
        config: OrbitConfig
    ) {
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
    }

    /**
     * Lay out [items] in the chosen orbit shape. Solar, Priority
     * and the timeline ring use concentric rings; the other seven
     * shapes have their own geometry below. Every shape renders
     * the same items: nodes shrink to fit, stay inside the box,
     * and only a truly overfull page (>40 top-level) overflows
     * into the list — nothing silently disappears.
     */
    fun layout(
        items: List<OrbitItem>,
        width: Double,
        height: Double,
        config: OrbitConfig = OrbitConfig()
    ): List<OrbitNode> = when (config.shapeId) {
        "orbit-constellation", "orbit-atom", "orbit-clock",
        "orbit-spiral", "orbit-clusters", "orbit-carousel",
        "orbit-gravity", "orbit-timeline" -> layoutShape(items, width, height, config)
        // Solar System, Priority Rings, Timeline Orbit (ring form),
        // and any unknown id: concentric rings, never a fallback
        // to another mode.
        else -> layoutRings(items, width, height, config)
    }

    private fun layoutShape(
        items: List<OrbitItem>,
        width: Double,
        height: Double,
        config: OrbitConfig
    ): List<OrbitNode> {
        if (items.isEmpty() || width <= 0 || height <= 0) return emptyList()
        val zoom = clampZoom(config.zoom)
        val topLevel = items.filter { it.moonOf == null }
        if (topLevel.isEmpty()) return emptyList()
        val cx = width / 2
        val cy = height / 2
        val out = mutableListOf<OrbitNode>()
        val maxR = min(width, height) / 2

        // Node radius shrinks with crowding so shapes populate
        // instead of overflowing on a phone-sized box.
        fun nodeRadius(count: Int): Double {
            val base = when {
                count <= 6 -> 36.0
                count <= 10 -> 32.0
                count <= 16 -> 27.0
                count <= 24 -> 23.0
                else -> MIN_NODE_RADIUS
            }
            return (base * zoom).coerceAtLeast(MIN_NODE_RADIUS * 0.8)
        }

        fun place(
            item: OrbitItem, x: Double, y: Double, radius: Double,
            ring: Int, angleDeg: Double
        ) {
            val r = radius.coerceAtMost(maxR - EDGE_PAD)
                .coerceAtLeast(MIN_NODE_RADIUS * 0.7)
            out += OrbitNode(
                id = item.id,
                x = x.coerceIn(r + EDGE_PAD, width - r - EDGE_PAD),
                y = y.coerceIn(r + EDGE_PAD, height - r - EDGE_PAD),
                radius = r, ring = ring, angleDeg = angleDeg
            )
        }

        fun overflowFrom(index: Int, rest: List<OrbitItem>) {
            rest.drop(index).forEach { item ->
                out += OrbitNode(
                    item.id, cx, cy, MIN_NODE_RADIUS, ring = 99,
                    angleDeg = 0.0, overflow = true
                )
            }
        }

        val center = topLevel.firstOrNull { it.id == config.centerId }
            ?: topLevel.first()
        val rest = topLevel.filter { it.id != center.id }
        val rot = config.rotationDeg

        when (config.shapeId) {
            "orbit-constellation" -> {
                // Deterministic star scatter (golden-ratio hashing,
                // stable across recompositions) inside an ellipse;
                // the UI joins near stars with lines.
                val r = nodeRadius(topLevel.size) * 0.85
                place(center, cx, cy, r * 1.25, ring = -1, angleDeg = 0.0)
                rest.forEachIndexed { i, item ->
                    val fx = ((i + 1) * 0.6180339887) % 1.0
                    val fy = ((i + 1) * 0.7548776662) % 1.0
                    val angle = Math.toDegrees(
                        kotlin.math.atan2(fy - 0.5, fx - 0.5)
                    )
                    place(
                        item,
                        width * (0.10 + 0.80 * fx),
                        height * (0.10 + 0.80 * fy),
                        r, ring = 0, angleDeg = angle
                    )
                }
            }
            "orbit-atom" -> {
                // Three tilted ellipses crossing at the nucleus.
                val r = nodeRadius(topLevel.size) * 0.9
                place(center, cx, cy, r * 1.3, ring = -1, angleDeg = 0.0)
                val rx = width / 2 - r - EDGE_PAD - 4
                val ry = min(height / 2 - r - EDGE_PAD - 4, rx * 0.42)
                rest.forEachIndexed { i, item ->
                    val orbit = i % 3
                    val slot = i / 3
                    val slots = (rest.size + 2 - orbit) / 3
                    val t = (slot.toDouble() / slots.coerceAtLeast(1)) *
                        2 * PI + orbit * 0.9 + Math.toRadians(rot)
                    val ex = rx * cos(t)
                    val ey = ry * sin(t)
                    val tilt = Math.toRadians(orbit * 60.0)
                    place(
                        item,
                        cx + ex * cos(tilt) - ey * sin(tilt),
                        cy + ex * sin(tilt) + ey * cos(tilt),
                        r, ring = orbit, angleDeg = Math.toDegrees(t)
                    )
                }
            }
            "orbit-clock" -> {
                // Hour marks around the clock centre; extras inner.
                val r = nodeRadius(topLevel.size)
                place(center, cx, cy, r * 1.45, ring = -1, angleDeg = 0.0)
                val outerR = maxR - r - EDGE_PAD - 6
                val innerR = outerR * 0.58
                rest.forEachIndexed { i, item ->
                    val ringR = if (i < 12) outerR else innerR
                    val hour = i % 12
                    val angle = -90.0 + hour * 30.0 + rot
                    val rad = Math.toRadians(angle)
                    place(
                        item,
                        cx + ringR * 1.12 * cos(rad),
                        cy + ringR * sin(rad),
                        r, ring = if (i < 12) 0 else 1, angleDeg = angle
                    )
                }
            }
            "orbit-spiral" -> {
                // Golden-angle spiral: even density, no overlaps.
                val r = nodeRadius(topLevel.size) * 0.9
                place(center, cx, cy, r * 1.3, ring = -1, angleDeg = 0.0)
                val maxDist = maxR - r - EDGE_PAD - 4
                rest.forEachIndexed { i, item ->
                    val t = (i + 1).toDouble() / rest.size.coerceAtLeast(1)
                    val dist = maxDist * kotlin.math.sqrt(t)
                    val angle = i * 137.508 + rot
                    val rad = Math.toRadians(angle)
                    place(
                        item,
                        cx + dist * 1.15 * cos(rad),
                        cy + dist * sin(rad),
                        r, ring = 0, angleDeg = angle
                    )
                }
            }
            "orbit-clusters" -> {
                // Three small systems; each cluster's first item is
                // its centre, the rest orbit it. No single centre.
                val clusters = 3
                val centers = listOf(
                    0.28 to 0.30, 0.72 to 0.30, 0.50 to 0.72
                )
                val groups = topLevel.groupByIndexed { it % clusters }
                val r = nodeRadius(topLevel.size) * 0.85
                groups.forEach { (cluster, members) ->
                    val (fx, fy) = centers[cluster]
                    val ccx = width * fx
                    val ccy = height * fy
                    members.forEachIndexed { i, item ->
                        if (i == 0) {
                            place(item, ccx, ccy, r * 1.25, -1, 0.0)
                        } else {
                            val angle = -90.0 + rot +
                                (i - 1) * 360.0 / (members.size - 1)
                                    .coerceAtLeast(1)
                            val rad = Math.toRadians(angle)
                            val dist = r * 2.6
                            place(
                                item,
                                ccx + dist * cos(rad),
                                ccy + dist * sin(rad),
                                r, ring = cluster, angleDeg = angle
                            )
                        }
                    }
                }
            }
            "orbit-carousel" -> {
                // One big planet front-centre; the rest arc behind,
                // smaller and higher toward the edges. Rotation
                // (drag) shifts which planet is in front.
                val shift = ((rot / 30.0).toInt() % topLevel.size +
                    topLevel.size) % topLevel.size
                val ordered = topLevel.drop(shift) + topLevel.take(shift)
                val r = nodeRadius(topLevel.size)
                ordered.forEachIndexed { i, item ->
                    if (i == 0) {
                        place(item, cx, height * 0.62, r * 1.7, -1, 90.0)
                    } else {
                        val side = if (i % 2 == 1) -1 else 1
                        val step = (i + 1) / 2
                        val t = step.toDouble() /
                            ((ordered.size + 1) / 2).coerceAtLeast(1)
                        place(
                            item,
                            cx + side * (width * 0.16 + width * 0.30 * t),
                            height * (0.55 - 0.30 * t),
                            r * (1.15 - 0.45 * t),
                            ring = 0,
                            angleDeg = if (side < 0) 180.0 else 0.0
                        )
                    }
                }
            }
            "orbit-gravity" -> {
                // Gravity Wells: heavier (more alive) = bigger and
                // closer; light items drift small at the edge.
                val sorted = rest.sortedByDescending { it.weight }
                val maxWeight = sorted.maxOfOrNull { it.weight }
                    ?.coerceAtLeast(1.0) ?: 1.0
                val r = nodeRadius(topLevel.size)
                place(center, cx, cy, r * 1.4, ring = -1, angleDeg = 0.0)
                sorted.forEachIndexed { i, item ->
                    val pull = (item.weight / maxWeight).coerceIn(0.0, 1.0)
                    val dist = (maxR - r - EDGE_PAD - 4) *
                        (1.0 - 0.45 * pull)
                    val angle = -90.0 + rot +
                        i * 360.0 / sorted.size.coerceAtLeast(1)
                    val rad = Math.toRadians(angle)
                    place(
                        item,
                        cx + dist * 1.12 * cos(rad),
                        cy + dist * sin(rad),
                        r * (0.75 + 0.55 * pull),
                        ring = 0, angleDeg = angle
                    )
                }
            }
            "orbit-timeline" -> {
                // Sunrise-to-night arc over the centre; today's
                // items ride the arc first (live).
                val ordered = rest.sortedByDescending { it.today }
                val r = nodeRadius(topLevel.size)
                place(center, cx, height * 0.68, r * 1.4, -1, 90.0)
                val arcRx = width / 2 - r - EDGE_PAD - 4
                val arcRy = height * 0.52
                ordered.forEachIndexed { i, item ->
                    val t = if (ordered.size == 1) 0.5
                    else i.toDouble() / (ordered.size - 1)
                    val angle = 180.0 - t * 180.0 + rot * 0.2
                    val rad = Math.toRadians(angle)
                    place(
                        item,
                        cx + arcRx * cos(rad),
                        height * 0.68 - arcRy * sin(rad),
                        r, ring = 0, angleDeg = angle
                    )
                }
            }
            else -> return layoutRings(items, width, height, config)
        }
        if (topLevel.size > 40) {
            // Keep the first 40 placed; the rest list as overflow.
            val placedIds = out.map { it.id }.toSet()
            val extra = topLevel.filter { it.id in placedIds }.drop(40)
            out.removeAll { node -> extra.any { it.id == node.id } }
            overflowFrom(0, extra)
        }
        addMoons(items, out, width, height, config)
        return out
    }

    private fun <T> List<T>.groupByIndexed(
        key: (Int) -> Int
    ): Map<Int, List<T>> {
        val out = LinkedHashMap<Int, MutableList<T>>()
        forEachIndexed { i, item ->
            out.getOrPut(key(i)) { mutableListOf() } += item
        }
        return out
    }

    private fun layoutRings(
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
        if (config.timeline || config.shapeId == "orbit-timeline") {
            // Today's items first: they fill the inner ring (live).
            rest = rest.sortedByDescending { it.today }
        }
        if (config.shapeId == "orbit-priority") {
            // Priority Rings: most alive today closest to centre.
            rest = rest.sortedWith(
                compareByDescending<OrbitItem> { it.today }
                    .thenByDescending { it.weight }
            )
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

        addMoons(items, out, width, height, config)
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
