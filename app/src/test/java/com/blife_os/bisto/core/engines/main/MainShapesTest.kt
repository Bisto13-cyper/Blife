package com.blife_os.bisto.core.engines.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phone-feedback round item 5: the 30 prototype shapes exist with
 * their exact names, applying one sets mode+shape without touching
 * placements, and the populate mechanism fills sparse pages.
 */
class MainShapesTest {

    @Test
    fun `thirty shapes ten per mode with prototype names`() {
        assertEquals(30, MainShapes.ALL.size)
        MainLayoutMode.values().forEach { mode ->
            assertEquals(mode.name, 10, MainShapes.forMode(mode).size)
        }
        assertEquals(30, MainShapes.ALL.map { it.id }.toSet().size)
        val names = MainShapes.ALL.map { it.nameEn }
        listOf(
            "Studio Corner", "L-Shape Room", "Loft Two-Level",
            "Library Walls", "Office Desk-Centric", "Garden Room",
            "Night Cabin", "Gallery Minimal", "Workshop Benches",
            "Courtyard Ring", "Solar System", "Priority Rings",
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
    fun `applying a shape sets mode and stores id, placements untouched`() {
        val page = MainWorkspace(
            id = "p1", name = "Home", mode = MainLayoutMode.DASHBOARD
        )
        val orbit = MainShapes.byId("orbit-atom")!!
        val applied = MainShapes.applyTo(page, orbit)
        assertEquals(MainLayoutMode.ORBIT, applied.mode)
        assertEquals("orbit-atom", applied.config[MainSettings.SHAPE])
        assertEquals(orbit, MainShapes.resolve(applied))

        val room = MainShapes.applyTo(page, MainShapes.byId("room-library")!!)
        assertEquals(MainLayoutMode.ROOM, room.mode)
        assertEquals("LIBRARY", room.config[MainSettings.ROOM_SHELL])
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
        val room = bare.copy(mode = MainLayoutMode.ROOM)
        assertEquals("room-studio", MainShapes.resolve(room).id)
    }

    @Test
    fun `room positions stay inside the room for every shape`() {
        MainShapes.forMode(MainLayoutMode.ROOM).forEach { shape ->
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
    fun `populated room page has no stacked objects`() {
        // 25 = shape-populated page (22 sections + clock/quick/
        // empty). Fixed row spacing used to hit the z cap and
        // stack objects exactly behind each other (0.70.1 audit).
        MainShapes.forMode(MainLayoutMode.ROOM).forEach { shape ->
            val spots = (0 until 25).map {
                MainShapes.roomPosition(shape.id, it, 25)
            }
            assertEquals(shape.id, 25, spots.toSet().size)
        }
    }

    @Test
    fun `room shapes organize differently`() {
        fun spots(id: String) = (0 until 8).map {
            MainShapes.roomPosition(id, it, 8)
        }
        val studio = spots("room-studio")
        listOf(
            "room-lshape", "room-loft", "room-library", "room-office",
            "room-garden", "room-cabin", "room-gallery",
            "room-workshop", "room-courtyard"
        ).forEach { id ->
            assertTrue(id, spots(id) != studio)
        }
        // Library hangs on the wall; courtyard rings the centre.
        assertTrue(MainShapes.roomOnWall("room-library", 0, 8))
        val ring = spots("room-courtyard")
        assertTrue(ring.any { it.first < 0.3 } && ring.any { it.first > 0.7 })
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
