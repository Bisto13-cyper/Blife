package com.blife_os.bisto.core.engines.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phone-feedback round item 5: the 30 prototype shapes exist with
 * their exact names, applying one sets mode+shape without touching
 * placements, and the populate mechanism fills sparse pages.
 */
class MainShapesTest {

    @Test
    fun `twenty five shapes five houses ten orbit ten dashboard`() {
        assertEquals(25, MainShapes.ALL.size)
        assertEquals(5, MainShapes.forMode(MainLayoutMode.HOUSE).size)
        assertEquals(10, MainShapes.forMode(MainLayoutMode.ORBIT).size)
        assertEquals(10, MainShapes.forMode(MainLayoutMode.DASHBOARD).size)
        assertEquals(25, MainShapes.ALL.map { it.id }.toSet().size)
        val names = MainShapes.ALL.map { it.nameEn }
        listOf(
            "Gable cottage", "Stacked building", "Courtyard house",
            "Long villa", "Narrow tower",
            "Solar System", "Priority Rings",
            "Constellation", "Atom", "Clock Orbit", "Spiral Galaxy",
            "Clusters", "Carousel Orbit", "Gravity Wells",
            "Timeline Orbit", "Bento Grid", "Today Focus",
            "Life Areas Columns", "Minimal List", "Masonry Cards",
            "Command Center", "Weekly Planner", "Calm Single Column",
            "Split Duo", "Timeline Feed"
        ).forEach { assertTrue(it, it in names) }
        MainShapes.ALL.forEach {
            assertTrue(it.id, it.nameAr.isNotBlank())
            assertTrue(it.id, it.descEn.isNotBlank() && it.descAr.isNotBlank())
        }
    }

    @Test
    fun `the old room mode reads back as the house`() {
        // Pages stored before the House still say ROOM; the decode must
        // keep their mode instead of falling back to a dashboard.
        assertEquals(MainLayoutMode.HOUSE, MainLayoutMode.fromStored("ROOM"))
        assertEquals(MainLayoutMode.HOUSE, MainLayoutMode.fromStored("house"))
        assertEquals(MainLayoutMode.ORBIT, MainLayoutMode.fromStored("ORBIT"))
        assertNull(MainLayoutMode.fromStored(null))
        assertNull(MainLayoutMode.fromStored(""))
        assertNull(MainLayoutMode.fromStored("ROOMY"))
    }

    @Test
    fun `applying a shape sets mode and stores id, placements untouched`() {
        val page = MainWorkspace(
            id = "p1", name = "Home", mode = MainLayoutMode.DASHBOARD
        )
        val orbit = MainShapes.byId("orbit-atom")!!
        val applied = MainShapes.applyTo(page, orbit)
        assertEquals(MainLayoutMode.ORBIT, applied.mode)
        assertEquals("orbit-atom", applied.config[MainSettings.SHAPE])
        assertEquals(orbit, MainShapes.resolve(applied))

        val house = MainShapes.applyTo(page, MainShapes.byId("house-villa")!!)
        assertEquals(MainLayoutMode.HOUSE, house.mode)
        assertEquals("house-villa", house.config[MainSettings.SHAPE])
        // A dwelling draws its own shell, so no Room shell is written.
        assertNull(house.config[MainSettings.ROOM_SHELL])
    }

    @Test
    fun `resolve never falls back to dashboard`() {
        // Stored shape of another mode: the page mode wins.
        val page = MainWorkspace(
            id = "p1", name = "Home", mode = MainLayoutMode.ORBIT,
            config = mapOf(MainSettings.SHAPE to "dash-bento")
        )
        assertEquals(MainLayoutMode.ORBIT, MainShapes.resolve(page).mode)
        // No stored shape: mode default, still that mode.
        val bare = page.copy(config = emptyMap())
        assertEquals("orbit-solar", MainShapes.resolve(bare).id)
        val house = bare.copy(mode = MainLayoutMode.HOUSE)
        assertEquals("house-cottage", MainShapes.resolve(house).id)
        // A page carrying a shape id that no longer exists (an old Room
        // page) lands on the first dwelling, never on a dashboard.
        val old = bare.copy(
            mode = MainLayoutMode.HOUSE,
            config = mapOf(MainSettings.SHAPE to "room-library")
        )
        assertEquals("house-cottage", MainShapes.resolve(old).id)
    }

    @Test
    fun `house positions stay inside the drawing for every dwelling`() {
        MainShapes.forMode(MainLayoutMode.HOUSE).forEach { shape ->
            listOf(1, 3, 8, 14, 25).forEach { count ->
                repeat(count) { index ->
                    val (x, z) = MainShapes.roomPosition(shape.id, index, count)
                    assertTrue("${shape.id} x=$x", x in 0.0..1.0)
                    assertTrue("${shape.id} z=$z", z in 0.0..1.0)
                }
            }
        }
    }

    @Test
    fun `a place sits in its own room up to the dwelling capacity`() {
        MainShapes.forMode(MainLayoutMode.HOUSE).forEach { shape ->
            val cells = HouseCells.capacity(shape.id)
            assertTrue(shape.id, cells >= 4)
            val spots = (0 until cells).map {
                MainShapes.roomPosition(shape.id, it, cells)
            }
            // One place per room, no two on the same spot.
            assertEquals(shape.id, cells, spots.toSet().size)
            // And the spots are the cell centres the drawing uses.
            spots.forEachIndexed { index, spot ->
                val cell = HouseCells.forShape(shape.id)[index]
                assertEquals(cell.cx / HouseCells.W, spot.first.toFloat(), 0.0001f)
                assertEquals(cell.cy / HouseCells.H, spot.second.toFloat(), 0.0001f)
            }
        }
    }

    @Test
    fun `house dwellings organize differently`() {
        fun spots(id: String) = (0 until 4).map {
            MainShapes.roomPosition(id, it, 4)
        }
        val cottage = spots("house-cottage")
        listOf(
            "house-building", "house-court", "house-villa", "house-tower"
        ).forEach { id ->
            assertTrue(id, spots(id) != cottage)
        }
        // Nothing hangs on a wall in a house.
        assertFalse(MainShapes.roomOnWall("house-cottage", 0, 4))
    }

    private fun layout(vararg placements: MainPlacement) = MainLayout(
        workspace = MainWorkspace(id = "p1", name = "Home"),
        placements = placements.toList()
    )

    private fun slot(kind: SlotKind, sectionId: String = "", pos: Int = 0) =
        MainPlacement(
            id = "s$pos-$sectionId", workspaceId = "p1", kind = kind,
            sectionId = sectionId, position = pos
        )

    @Test
    fun `sparse page needs populating, section page does not`() {
        // The screenshot page: clock + quick actions + empty only.
        val sparse = layout(
            slot(SlotKind.CLOCK, pos = 0),
            slot(SlotKind.ACTION, pos = 1),
            slot(SlotKind.EMPTY, pos = 2)
        )
        assertTrue(MainShapes.needsPopulating(sparse))
        val full = layout(slot(SlotKind.SECTION, "tasks"))
        assertFalse(MainShapes.needsPopulating(full))
        assertTrue(MainShapes.needsPopulating(layout()))
    }

    @Test
    fun `missing sections excludes placed and saved views`() {
        val page = layout(
            slot(SlotKind.SECTION, "tasks", 0),
            slot(SlotKind.SAVED_VIEW, "notes", 1),
            slot(SlotKind.CLOCK, pos = 2)
        )
        assertEquals(
            listOf("ideas", "sheets"),
            MainShapes.missingSections(
                page, listOf("tasks", "notes", "ideas", "sheets")
            )
        )
    }

    @Test
    fun `shape survives layout export round trip`() {
        val page = MainShapes.applyTo(
            MainWorkspace(id = "p1", name = "Home"),
            MainShapes.byId("orbit-spiral")!!
        )
        val decoded = MainLayoutCodec.decode(
            MainLayoutCodec.encode(MainLayout(workspace = page))
        )!!
        assertEquals("orbit-spiral", decoded.workspace.config[MainSettings.SHAPE])
        assertEquals(MainLayoutMode.ORBIT, decoded.workspace.mode)
    }
}
