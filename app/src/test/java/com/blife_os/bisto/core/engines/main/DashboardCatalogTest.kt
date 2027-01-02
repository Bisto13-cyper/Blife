package com.blife_os.bisto.core.engines.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** G7 dashboard catalog: registry, placement resolution, row packing. */
class DashboardCatalogTest {

    private fun p(
        id: String, kind: SlotKind, size: SlotSize = SlotSize.M,
        section: String = "", config: Map<String, String> = emptyMap()
    ) = MainPlacement(
        id = id, workspaceId = "w", kind = kind, size = size,
        sectionId = section, config = config
    )

    @Test
    fun `catalog resolves every slot kind and section widgets`() {
        val catalog = DashboardWidgets.catalog()
        assertEquals("clock", catalog.forPlacement(p("1", SlotKind.CLOCK))?.id)
        assertEquals(
            "quick_actions",
            catalog.forPlacement(
                p("2", SlotKind.ACTION, config = mapOf("actionId" to "quick_actions"))
            )?.id
        )
        assertEquals(
            "section:notes",
            catalog.forPlacement(p("3", SlotKind.SECTION, section = "notes"))?.id
        )
        // Unknown section still renders through the generic widget.
        assertEquals(
            "section",
            catalog.forPlacement(p("4", SlotKind.SECTION, section = "future"))?.id
        )
        assertEquals("item", catalog.forPlacement(p("5", SlotKind.ITEM))?.id)
        assertEquals("group", catalog.forPlacement(p("6", SlotKind.GROUP))?.id)
        assertEquals("empty", catalog.forPlacement(p("7", SlotKind.EMPTY))?.id)
        assertEquals(
            "saved_view",
            catalog.forPlacement(p("8", SlotKind.SAVED_VIEW, section = "ideas"))?.id
        )
        assertNull(catalog.byId("section:vault"))
        assertTrue(catalog.all().none { it.sectionId == "vault" })
    }

    @Test
    fun `registry rejects duplicates and vault`() {
        val catalog = WidgetCatalog()
        catalog.register(WidgetDef("x", SlotKind.CLOCK, titleEn = "X", titleAr = "س"))
        try {
            catalog.register(WidgetDef("x", SlotKind.CLOCK, titleEn = "Y", titleAr = "ص"))
            fail("duplicate widget id accepted")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            catalog.register(
                WidgetDef(
                    "vault", SlotKind.SECTION, sectionId = "vault",
                    titleEn = "Vault", titleAr = "خزنة"
                )
            )
            fail("vault widget accepted")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `small widgets pair, medium and large take full rows, order kept`() {
        val placements = listOf(
            p("a", SlotKind.SECTION, SlotSize.S),
            p("b", SlotKind.SECTION, SlotSize.S),
            p("c", SlotKind.CLOCK, SlotSize.L),
            p("d", SlotKind.SECTION, SlotSize.S),
            p("e", SlotKind.SECTION, SlotSize.M),
            p("f", SlotKind.SECTION, SlotSize.S),
            p("g", SlotKind.SECTION, SlotSize.S),
            p("h", SlotKind.SECTION, SlotSize.S)
        )
        val rows = DashboardWidgets.rows(placements)
        assertEquals(
            listOf(
                listOf("a", "b"), listOf("c"), listOf("d"),
                listOf("e"), listOf("f", "g"), listOf("h")
            ),
            rows.map { row -> row.map { it.id } }
        )
        assertEquals(emptyList<List<MainPlacement>>(), DashboardWidgets.rows(emptyList()))
    }
}
