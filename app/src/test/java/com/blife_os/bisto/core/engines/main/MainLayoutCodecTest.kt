package com.blife_os.bisto.core.engines.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** G5 layout JSON: export/import/undo snapshot round-trip and safety. */
class MainLayoutCodecTest {

    private fun sample() = MainLayout(
        workspace = MainWorkspace(
            id = "w-1", name = "بيتي \"الرئيسي\"\nMain",
            mode = MainLayoutMode.DASHBOARD, position = 2, isPreset = false,
            timeRule = MainTimeRule(enabled = true, days = setOf(5, 6),
                startMinute = 1080, endMinute = 1380),
            config = mapOf("presetId" to "study", "showLabels" to "0"),
            createdAt = 10L, updatedAt = 20L
        ),
        groups = listOf(
            MainGroup("g-1", "w-1", "مذاكرة", position = 0, collapsed = true,
                config = mapOf("colour" to "#3366FF"))
        ),
        placements = listOf(
            MainPlacement("p-1", "w-1", kind = SlotKind.CLOCK,
                position = 0, size = SlotSize.L),
            MainPlacement("p-2", "w-1", groupId = "g-1", kind = SlotKind.ITEM,
                sectionId = "notes", itemKind = "note", itemId = 42,
                itemStableId = "stable-42", titleOverride = "أهم ملاحظة",
                position = 1, size = SlotSize.S,
                config = mapOf("badgeDot" to "1")),
            MainPlacement("p-3", "w-1", kind = SlotKind.SAVED_VIEW,
                sectionId = "ideas", position = 2,
                config = mapOf("filter" to "done=false")),
            MainPlacement("p-4", "w-1", kind = SlotKind.EMPTY, position = 3)
        )
    )

    @Test
    fun `round trip preserves everything including arabic and escapes`() {
        val layout = sample()
        val decoded = MainLayoutCodec.decode(MainLayoutCodec.encode(layout))
        assertEquals(layout.workspace, decoded?.workspace)
        assertEquals(layout.groups, decoded?.groups)
        assertEquals(layout.placements, decoded?.placements)
    }

    @Test
    fun `malformed and foreign input decode to null`() {
        assertNull(MainLayoutCodec.decode(null))
        assertNull(MainLayoutCodec.decode(""))
        assertNull(MainLayoutCodec.decode("not json"))
        assertNull(MainLayoutCodec.decode("{}"))
        assertNull(MainLayoutCodec.decode(
            "{\"format\":\"other\",\"version\":1,\"workspace\":{\"id\":\"w\"}}"
        ))
        assertNull(MainLayoutCodec.decode(
            "{\"format\":\"blife-main-layout\",\"version\":99," +
                "\"workspace\":{\"id\":\"w\"}}"
        ))
        assertNull(MainLayoutCodec.decode(
            "{\"format\":\"blife-main-layout\",\"version\":1,\"workspace\":{}}"
        ))
        assertNull(MainLayoutCodec.decode(
            MainLayoutCodec.encode(sample()) + " trailing"
        ))
    }

    @Test
    fun `vault placements never enter through import`() {
        val layout = sample().let {
            it.copy(placements = it.placements + MainPlacement(
                "p-vault", "w-1", kind = SlotKind.SECTION,
                sectionId = "vault", position = 9
            ))
        }
        val decoded = MainLayoutCodec.decode(MainLayoutCodec.encode(layout))
        assertTrue(decoded!!.placements.none { it.sectionId == "vault" })
        assertEquals(4, decoded.placements.size)
    }

    @Test
    fun `unknown enum names degrade instead of failing`() {
        val json = "{\"format\":\"blife-main-layout\",\"version\":1," +
            "\"workspace\":{\"id\":\"w\",\"name\":\"W\",\"mode\":\"FUTURE\"}," +
            "\"groups\":[],\"placements\":[{\"id\":\"p\",\"workspaceId\":\"w\"," +
            "\"kind\":\"HOLOGRAM\",\"size\":\"XL\"}]}"
        val decoded = MainLayoutCodec.decode(json)
        assertEquals(MainLayoutMode.DASHBOARD, decoded?.workspace?.mode)
        assertEquals(SlotKind.EMPTY, decoded?.placements?.single()?.kind)
        assertEquals(SlotSize.M, decoded?.placements?.single()?.size)
    }
}
