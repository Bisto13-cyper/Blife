package com.blife_os.bisto.core.engines.room

import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainWorkspace
import com.blife_os.bisto.core.engines.main.SlotKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** G10 furniture catalog, containers, arranging, vault privacy. */
class FurnitureTest {

    private fun p(
        id: String, kind: SlotKind = SlotKind.SECTION, section: String = "notes",
        groupId: String? = null, config: Map<String, String> = emptyMap(),
        position: Int = 0
    ) = MainPlacement(
        id = id, workspaceId = "w", kind = kind, sectionId = section,
        groupId = groupId, config = config, position = position
    )

    private fun layout(
        placements: List<MainPlacement>,
        groups: List<MainGroup> = emptyList()
    ) = MainLayout(MainWorkspace("w", "Room"), groups, placements)

    @Test
    fun `catalog covers the plan furniture and any accepts any`() {
        val kinds = FurnitureCatalog.ALL.map { it.kind }.toSet()
        assertEquals(FurnitureKind.values().toSet(), kinds)
        // A bed can hold tasks, a safe can hold notes: shape only.
        val bed = p("1", section = "tasks", config = mapOf("roomFurniture" to "BED"))
        assertEquals(FurnitureKind.BED, FurnitureCatalog.resolve(bed).kind)
        assertEquals(
            FurnitureKind.CUPBOARD,
            FurnitureCatalog.defaultFor(p("2", SlotKind.GROUP, "")).kind
        )
        assertEquals(
            RoomZone.WALL_BACK,
            FurnitureCatalog.defaultFor(p("3", SlotKind.CLOCK, "")).defaultZone
        )
    }

    @Test
    fun `vault and safe contents never show`() {
        val safe = p("1", section = "debts") // defaults to SAFE
        assertFalse(FurnitureCatalog.contentVisible(safe))
        val vault = p("2", section = "vault")
        assertFalse(FurnitureCatalog.contentVisible(vault))
        val desk = p("3", section = "notes")
        assertTrue(FurnitureCatalog.contentVisible(desk))
        val l = layout(
            listOf(safe, p("m", groupId = "g")),
            listOf(MainGroup("g", "w", "G"))
        )
        assertNull(RoomContainers.counter(l, safe))
        assertFalse(RoomContainers.glows(l, safe, mapOf("debts" to 5)))
    }

    @Test
    fun `containers counter dominant glow open auto-open`() {
        val group = MainGroup("g", "w", "Study")
        val container = p(
            "c", SlotKind.GROUP, "",
            config = mapOf("groupId" to "g", "roomOpen" to "1")
        )
        val members = listOf(
            p("m1", section = "notes", groupId = "g"),
            p("m2", section = "notes", groupId = "g"),
            p("m3", section = "tasks", groupId = "g")
        )
        val l = layout(listOf(container) + members, listOf(group))
        assertEquals(3, RoomContainers.counter(l, container))
        assertEquals("notes", RoomContainers.dominantSection(l, container))
        assertTrue(RoomContainers.isOpen(container))
        assertTrue(RoomContainers.glows(l, container, mapOf("tasks" to 2)))
        assertFalse(RoomContainers.glows(l, container, mapOf("tasks" to 0)))
        assertNull(RoomContainers.autoOpen(l))
        val auto = layout(listOf(p("a", config = mapOf("roomAutoOpen" to "1"))))
        assertEquals("a", RoomContainers.autoOpen(auto)?.id)
    }

    @Test
    fun `grouping suggestion only past the limit`() {
        val few = layout((1..12).map { p("$it", position = it) })
        assertNull(RoomArranging.groupingSuggestion(few))
        val many = layout((1..16).map { p("$it", position = it) })
        val suggestion = RoomArranging.groupingSuggestion(many)
        assertTrue(suggestion != null && suggestion.candidateIds.size >= 2)
    }

    @Test
    fun `tidy puts wall things back and stays in bounds`() {
        val l = layout(
            listOf(
                p("clock", SlotKind.CLOCK, ""),
                p("board", section = "tasks"),
                p("desk", section = "notes"),
                p("cup", SlotKind.GROUP, "", config = mapOf("groupId" to "g")),
                p("rug", SlotKind.ACTION, "", config = mapOf("actionId" to "x"))
            ),
            listOf(MainGroup("g", "w", "G"))
        )
        val tidy = RoomArranging.tidy(l)
        assertEquals(5, tidy.size)
        assertTrue(tidy.getValue("clock").second < 0.15)
        assertTrue(tidy.getValue("board").second < 0.15)
        tidy.values.forEach { (x, z) ->
            assertTrue(x in 0.0..1.0 && z in 0.0..1.0)
        }
        // Deterministic.
        assertEquals(tidy, RoomArranging.tidy(l))
    }

    @Test
    fun `search and seasons and colors`() {
        val titles = mapOf("1" to "Notes", "2" to "مهام اليوم", "3" to "Ideas")
        assertEquals(listOf("1"), RoomArranging.search("note", titles))
        assertEquals(listOf("2"), RoomArranging.search("مهام", titles))
        assertTrue(RoomArranging.search("  ", titles).isEmpty())
        assertEquals("winter", RoomArranging.seasonForMonth(1))
        assertEquals("summer", RoomArranging.seasonForMonth(7))
        assertNull(RoomArranging.resolveSeason("off", 7))
        assertEquals("summer", RoomArranging.resolveSeason("auto", 7))
        assertEquals("spring", RoomArranging.resolveSeason("spring", 7))
        assertEquals(0xFF112233L, FurnitureCatalog.parseColor("#112233"))
        assertEquals(0x80112233L, FurnitureCatalog.parseColor("80112233"))
        assertNull(FurnitureCatalog.parseColor("junk"))
        assertTrue(FurnitureCatalog.PALETTES.isNotEmpty())
    }
}
