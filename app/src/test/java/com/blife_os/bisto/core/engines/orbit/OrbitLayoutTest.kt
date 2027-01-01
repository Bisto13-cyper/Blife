package com.blife_os.bisto.core.engines.orbit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** G8 orbit engine: fit, no overlap, moons, calm motion, fallback. */
class OrbitLayoutTest {

    private fun items(n: Int) = (1..n).map { OrbitItem("i$it") }

    @Test
    fun `center choice and first item default`() {
        val nodes = OrbitEngine.layout(items(5), 400.0, 600.0)
        assertEquals("i1", nodes.first { it.isCenter }.id)
        val chosen = OrbitEngine.layout(
            items(5), 400.0, 600.0, OrbitConfig(centerId = "i3")
        )
        assertEquals("i3", chosen.first { it.isCenter }.id)
        // Unknown center falls back, never crashes.
        val unknown = OrbitEngine.layout(
            items(5), 400.0, 600.0, OrbitConfig(centerId = "nope")
        )
        assertEquals("i1", unknown.first { it.isCenter }.id)
    }

    @Test
    fun `every placed node is inside the box`() {
        listOf(320.0 to 480.0, 800.0 to 400.0, 360.0 to 360.0).forEach { (w, h) ->
            val nodes = OrbitEngine.layout(items(14), w, h)
            nodes.filter { !it.overflow }.forEach { n ->
                assertTrue("$n left", n.x - n.radius >= 0)
                assertTrue("$n right", n.x + n.radius <= w)
                assertTrue("$n top", n.y - n.radius >= 0)
                assertTrue("$n bottom", n.y + n.radius <= h)
            }
        }
    }

    @Test
    fun `ring nodes do not overlap`() {
        val nodes = OrbitEngine.layout(items(10), 420.0, 640.0)
            .filter { !it.overflow && !it.isMoon }
        for (a in nodes) for (b in nodes) {
            if (a.id >= b.id) continue
            val d = hypot(a.x - b.x, a.y - b.y)
            assertTrue(
                "${a.id}/${b.id} overlap d=$d",
                d >= (a.radius + b.radius) * 0.92
            )
        }
    }

    @Test
    fun `overflow is flagged not lost`() {
        val nodes = OrbitEngine.layout(items(60), 360.0, 520.0)
        assertEquals(60, nodes.size)
        assertTrue(nodes.any { it.overflow })
        assertTrue(OrbitEngine.fallbackNeeded(items(60), 360.0, 520.0))
        // Phone-feedback round: threshold lowered (chrome no longer
        // starves the orbit box), so 300dp wide no longer falls back.
        assertFalse(OrbitEngine.fallbackNeeded(items(3), 300.0, 520.0))
        assertTrue(OrbitEngine.fallbackNeeded(items(3), 240.0, 200.0))
        assertFalse(OrbitEngine.fallbackNeeded(items(6), 420.0, 640.0))
        // A shape-populated page (22 sections + clock/quick) on a
        // 360dp-wide phone must render as orbit, not fall back to
        // the list and mask the shape (0.70.1 audit).
        assertFalse(OrbitEngine.fallbackNeeded(items(24), 360.0, 600.0))
        assertFalse(OrbitEngine.fallbackNeeded(items(40), 360.0, 600.0))
        assertTrue(OrbitEngine.fallbackNeeded(items(41), 360.0, 600.0))
    }

    @Test
    fun `moons orbit their cluster and can hide`() {
        val all = listOf(
            OrbitItem("clock"), OrbitItem("group"),
            OrbitItem("m1", moonOf = "group"),
            OrbitItem("m2", moonOf = "group"),
            OrbitItem("m3", moonOf = "group")
        ) + items(4)
        val nodes = OrbitEngine.layout(all, 420.0, 640.0)
        val moons = nodes.filter { it.isMoon }
        assertEquals(3, moons.size)
        assertTrue(moons.all { it.moonOf == "group" && it.radius < 34.0 })
        val hidden = OrbitEngine.layout(
            all, 420.0, 640.0, OrbitConfig(showMoons = false)
        )
        assertTrue(hidden.none { it.isMoon })
    }

    @Test
    fun `timeline puts today on the inner ring`() {
        val all = listOf(OrbitItem("center")) +
            (1..8).map { OrbitItem("i$it", today = it == 7) }
        val nodes = OrbitEngine.layout(
            all, 420.0, 640.0, OrbitConfig(timeline = true)
        )
        assertEquals(0, nodes.first { it.id == "i7" }.ring)
    }

    @Test
    fun `zoom levels clamp and step`() {
        assertEquals(0.75, OrbitEngine.clampZoom(0.1), 0.001)
        assertEquals(1.5, OrbitEngine.clampZoom(9.0), 0.001)
        assertEquals(1.25, OrbitEngine.stepZoom(1.0, 1), 0.001)
        assertEquals(0.75, OrbitEngine.stepZoom(0.75, -1), 0.001)
        assertTrue(OrbitEngine.labelVisible(30.0, 1.0, true))
        assertFalse(OrbitEngine.labelVisible(30.0, 1.0, false))
        assertFalse(OrbitEngine.labelVisible(20.0, 0.75, true))
    }

    @Test
    fun `auto rotate is slow and pauses on touch`() {
        val moved = OrbitEngine.autoRotateStep(
            0.0, 1000, 4.0, enabled = true, touching = false, calm = false
        )
        assertEquals(4.0, moved, 0.001)
        assertEquals(
            0.0,
            OrbitEngine.autoRotateStep(0.0, 1000, 4.0, true, touching = true, calm = false),
            0.001
        )
        assertEquals(
            0.0,
            OrbitEngine.autoRotateStep(0.0, 1000, 4.0, enabled = false, touching = false, calm = false),
            0.001
        )
        // Calm halves the speed; wild speeds are clamped.
        assertEquals(
            2.0,
            OrbitEngine.autoRotateStep(0.0, 1000, 4.0, true, touching = false, calm = true),
            0.001
        )
        assertEquals(
            12.0,
            OrbitEngine.autoRotateStep(0.0, 1000, 90.0, true, touching = false, calm = false),
            0.001
        )
    }

    @Test
    fun `momentum decays and returns to saved order`() {
        var state = OrbitEngine.Momentum(30.0, 240.0)
        var steps = 0
        while (!OrbitEngine.momentumSettled(state) && steps < 600) {
            state = OrbitEngine.momentumStep(state, 16)
            steps++
        }
        assertTrue("settled in $steps steps", OrbitEngine.momentumSettled(state))
        val mod = ((state.rotationDeg % 360) + 360) % 360
        assertTrue(mod < 0.1 || mod > 359.9)
    }

    @Test
    fun `rotation is display only, order preserved`() {
        val plain = OrbitEngine.layout(items(7), 420.0, 640.0)
        val rotated = OrbitEngine.layout(
            items(7), 420.0, 640.0, OrbitConfig(rotationDeg = 40.0)
        )
        assertEquals(plain.map { it.id }, rotated.map { it.id })
        assertEquals(plain.map { it.ring }, rotated.map { it.ring })
    }
}

/** Phone-feedback round: every orbit shape populates the same items. */
class OrbitShapeLayoutTest {

    private val shapeIds = listOf(
        "orbit-solar", "orbit-priority", "orbit-constellation",
        "orbit-atom", "orbit-clock", "orbit-spiral", "orbit-clusters",
        "orbit-carousel", "orbit-gravity", "orbit-timeline"
    )

    @Test
    fun `every shape places every item inside the box`() {
        shapeIds.forEach { shape ->
            listOf(1, 5, 9, 14, 20).forEach { n ->
                val items = (1..n).map {
                    OrbitItem("i$it", weight = (it % 5).toDouble())
                }
                val nodes = OrbitEngine.layout(
                    items, 380.0, 640.0,
                    OrbitConfig(shapeId = shape, centerId = "i1")
                )
                assertEquals("$shape n=$n", n, nodes.size)
                assertEquals(
                    "$shape n=$n ids", items.map { it.id }.toSet(),
                    nodes.map { it.id }.toSet()
                )
                nodes.filter { !it.overflow }.forEach { node ->
                    assertTrue("$shape $node left", node.x - node.radius >= 0)
                    assertTrue("$shape $node right", node.x + node.radius <= 380)
                    assertTrue("$shape $node top", node.y - node.radius >= 0)
                    assertTrue("$shape $node bottom", node.y + node.radius <= 640)
                }
                // A phone page of sections must not overflow away.
                if (n <= 14) {
                    assertTrue(
                        "$shape n=$n overflow",
                        nodes.none { it.overflow }
                    )
                }
            }
        }
    }

    @Test
    fun `shapes organize differently from solar rings`() {
        val items = (1..9).map { OrbitItem("i$it", weight = it.toDouble()) }
        fun spots(shape: String) = OrbitEngine.layout(
            items, 380.0, 640.0, OrbitConfig(shapeId = shape)
        ).associate { it.id to (it.x to it.y) }
        val solar = spots("orbit-solar")
        shapeIds.filter { it != "orbit-solar" }.forEach { shape ->
            assertTrue(shape, spots(shape) != solar)
        }
    }

    @Test
    fun `clusters has three centres, carousel one front planet`() {
        val items = (1..9).map { OrbitItem("i$it") }
        val clusters = OrbitEngine.layout(
            items, 380.0, 640.0, OrbitConfig(shapeId = "orbit-clusters")
        )
        assertEquals(3, clusters.count { it.isCenter })
        val carousel = OrbitEngine.layout(
            items, 380.0, 640.0, OrbitConfig(shapeId = "orbit-carousel")
        )
        val front = carousel.first { it.isCenter }
        assertTrue(carousel.all { it.radius <= front.radius })
    }

    @Test
    fun `gravity pulls heavier items bigger and closer`() {
        val items = listOf(
            OrbitItem("center"),
            OrbitItem("heavy", weight = 50.0),
            OrbitItem("light", weight = 0.0)
        )
        val nodes = OrbitEngine.layout(
            items, 400.0, 640.0,
            OrbitConfig(shapeId = "orbit-gravity", centerId = "center")
        ).associateBy { it.id }
        assertTrue(nodes.getValue("heavy").radius > nodes.getValue("light").radius)
    }

    @Test
    fun `moons survive in shape layouts`() {
        val items = listOf(
            OrbitItem("g1"), OrbitItem("a"),
            OrbitItem("m1", moonOf = "g1"), OrbitItem("m2", moonOf = "g1")
        )
        shapeIds.forEach { shape ->
            val nodes = OrbitEngine.layout(
                items, 380.0, 640.0, OrbitConfig(shapeId = shape)
            )
            assertEquals(shape, 4, nodes.size)
            assertEquals(shape, 2, nodes.count { it.isMoon })
        }
    }

    @Test
    fun `fallback only for genuinely tiny boxes now`() {
        val items = (1..9).map { OrbitItem("i$it") }
        // The screenshot box (chrome-starved) no longer falls back
        // once the full height is available.
        assertFalse(OrbitEngine.fallbackNeeded(items, 380.0, 520.0))
        assertTrue(OrbitEngine.fallbackNeeded(items, 240.0, 200.0))
    }
}
