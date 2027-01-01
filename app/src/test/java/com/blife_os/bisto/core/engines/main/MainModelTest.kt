package com.blife_os.bisto.core.engines.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** G5 Main Workspace engine: slots, time rules, badges, settings levels. */
class MainModelTest {

    private var seq = 0
    private fun ids(): () -> String = { "id-${++seq}" }

    @Test
    fun `every slot kind validates and vault is refused`() {
        fun p(kind: SlotKind, section: String = "", itemKind: String = "",
              itemId: Long = 0, config: Map<String, String> = emptyMap()) =
            MainPlacement(
                id = "p", workspaceId = "w", kind = kind,
                sectionId = section, itemKind = itemKind,
                itemId = itemId, config = config
            )
        assertTrue(MainRules.isValid(p(SlotKind.SECTION, section = "notes")))
        assertTrue(MainRules.isValid(p(SlotKind.ITEM, itemKind = "note", itemId = 3)))
        assertTrue(MainRules.isValid(p(SlotKind.GROUP, config = mapOf("groupId" to "g"))))
        assertTrue(MainRules.isValid(p(SlotKind.SAVED_VIEW, section = "ideas")))
        assertTrue(MainRules.isValid(p(SlotKind.ACTION, config = mapOf("actionId" to "note"))))
        assertTrue(MainRules.isValid(p(SlotKind.CLOCK)))
        assertTrue(MainRules.isValid(p(SlotKind.EMPTY)))
        assertFalse(MainRules.isValid(p(SlotKind.SECTION, section = "vault")))
        assertFalse(MainRules.isValid(p(SlotKind.ITEM, itemKind = "vault_entry", itemId = 1)))
        assertFalse(MainRules.isValid(p(SlotKind.ITEM, itemKind = "note", itemId = 0)))
        assertFalse(MainRules.isValid(p(SlotKind.SECTION)))
    }

    @Test
    fun `time rules match days windows and midnight crossing`() {
        val work = MainTimeRule(enabled = true, days = setOf(1, 2, 3, 4, 5),
            startMinute = 8 * 60, endMinute = 17 * 60)
        assertTrue(work.matches(1, 9 * 60))
        assertFalse(work.matches(6, 9 * 60))
        assertFalse(work.matches(1, 18 * 60))
        val night = MainTimeRule(enabled = true, startMinute = 22 * 60, endMinute = 6 * 60)
        assertTrue(night.matches(3, 23 * 60))
        assertTrue(night.matches(3, 5 * 60))
        assertFalse(night.matches(3, 12 * 60))
        assertFalse(MainTimeRule().matches(1, 600))
        assertEquals(work, MainTimeRule.decode(work.encode()))
        assertEquals(MainTimeRule(), MainTimeRule.decode("garbage"))
        assertEquals(MainTimeRule(), MainTimeRule.decode(null))
    }

    @Test
    fun `page for time picks first matching page in order`() {
        val a = MainWorkspace("a", "A", position = 0,
            timeRule = MainTimeRule(enabled = true, startMinute = 0, endMinute = 600))
        val b = MainWorkspace("b", "B", position = 1,
            timeRule = MainTimeRule(enabled = true, startMinute = 0, endMinute = 600))
        assertEquals("a", MainRules.pageForTime(listOf(b, a), 2, 300)?.id)
        assertNull(MainRules.pageForTime(listOf(a, b), 2, 900))
    }

    @Test
    fun `duplicate remaps ids and group references, sources stay references`() {
        val layout = MainLayout(
            workspace = MainWorkspace("w", "Home", isPreset = true),
            groups = listOf(MainGroup("g1", "w", "Study")),
            placements = listOf(
                MainPlacement("p1", "w", groupId = "g1", kind = SlotKind.ITEM,
                    itemKind = "note", itemId = 7),
                MainPlacement("p2", "w", kind = SlotKind.GROUP,
                    config = mapOf("groupId" to "g1"))
            )
        )
        val copy = MainRules.duplicate(layout, ids())
        assertFalse(copy.workspace.isPreset)
        assertEquals("Home copy", copy.workspace.name)
        assertTrue(copy.workspace.id != "w")
        val newGroup = copy.groups.single().id
        assertTrue(newGroup != "g1")
        assertEquals(newGroup, copy.placements[0].groupId)
        assertEquals(newGroup, copy.placements[1].config["groupId"])
        assertEquals(7L, copy.placements[0].itemId)
        assertTrue(copy.placements.all { it.workspaceId == copy.workspace.id })
        assertTrue(copy.placements.none { it.id in setOf("p1", "p2") })
    }

    @Test
    fun `history trims to ten newest and diff counts changes`() {
        val entries = (1..14).map {
            MainLayoutHistoryEntry("h$it", "w", it.toLong(), "", "{}")
        }
        val kept = MainRules.trimHistory(entries)
        assertEquals(MainRules.HISTORY_LIMIT, kept.size)
        assertEquals("h14", kept.first().id)
        assertEquals("h5", kept.last().id)

        val before = MainLayout(MainWorkspace("w", "W"), placements = listOf(
            MainPlacement("a", "w", kind = SlotKind.CLOCK),
            MainPlacement("b", "w", kind = SlotKind.EMPTY)
        ))
        val after = MainLayout(MainWorkspace("w", "W"), placements = listOf(
            MainPlacement("a", "w", kind = SlotKind.CLOCK, size = SlotSize.L),
            MainPlacement("c", "w", kind = SlotKind.EMPTY)
        ))
        val diff = MainRules.diffSummary(before, after)
        assertEquals(1, diff.added)
        assertEquals(1, diff.removed)
        assertEquals(1, diff.changed)
        assertFalse(diff.isEmpty)
        assertTrue(MainRules.diffSummary(before, before).isEmpty)
    }

    @Test
    fun `badge rules hide zero dot shape-only threshold and cap`() {
        val rule = BadgeRule()
        assertEquals(BadgeState.None, rule.resolve(0))
        assertEquals(BadgeState.Count("3"), rule.resolve(3))
        assertEquals(BadgeState.Count("99+"), rule.resolve(150))
        assertEquals(BadgeState.Dot, rule.resolve(3, shapeOnly = true))
        assertEquals(BadgeState.Dot, BadgeRule(dotOnly = true).resolve(3))
        assertEquals(BadgeState.None, BadgeRule(show = false).resolve(3))
        assertEquals(BadgeState.None, BadgeRule(threshold = 5).resolve(5))
        assertEquals(BadgeState.Count("6"), BadgeRule(threshold = 5).resolve(6))
    }

    @Test
    fun `settings resolve slot over page over type over app over default`() {
        val resolved = MainSettings.resolve(
            app = mapOf(MainSettings.SHOW_LABELS to "0", MainSettings.BADGE_DOT to "1"),
            type = mapOf(MainSettings.SHOW_LABELS to "1"),
            page = mapOf(MainSettings.SHAPE_ONLY to "1"),
            slot = mapOf(MainSettings.SHOW_LABELS to "0", "unknown" to "x")
        )
        assertEquals("0", resolved[MainSettings.SHOW_LABELS])
        assertEquals("1", resolved[MainSettings.BADGE_DOT])
        assertEquals("1", resolved[MainSettings.SHAPE_ONLY])
        assertEquals("1", resolved[MainSettings.SHOW_BADGES])
        assertFalse(resolved.containsKey("unknown"))
        // Removing the slot override falls back to the type level.
        val inherited = MainSettings.resolve(
            app = mapOf(MainSettings.SHOW_LABELS to "0"),
            type = mapOf(MainSettings.SHOW_LABELS to "1")
        )
        assertEquals("1", inherited[MainSettings.SHOW_LABELS])
    }

    @Test
    fun `config codec round trips separators and arabic`() {
        val map = mapOf("a" to "x;y=z%w", "اسم" to "قيمة\nسطر")
        assertEquals(map, MainConfigCodec.decode(MainConfigCodec.encode(map)))
        assertEquals(emptyMap<String, String>(), MainConfigCodec.decode(""))
        assertEquals(emptyMap<String, String>(), MainConfigCodec.decode(null))
    }

    @Test
    fun `presets build editable pages with clock actions sections empty`() {
        val layout = MainPresets.build(
            MainPresets.byId("classic")!!, ids(), "My Main", now = 5L
        )
        assertFalse(layout.workspace.isPreset)
        assertEquals("classic", layout.workspace.config["presetId"])
        assertEquals(SlotKind.CLOCK, layout.placements.first().kind)
        assertTrue(layout.placements.any {
            it.kind == SlotKind.ACTION && it.config["actionId"] == "quick_actions"
        })
        // Phone-feedback round: Classic carries the main sections
        // so Orbit/Room never open sparse.
        assertEquals(
            listOf(
                "tasks", "notes", "ideas", "sheets", "works",
                "habits", "people", "roadmap", "memorization",
                "important", "debts", "pomodoro"
            ),
            layout.placements.filter { it.kind == SlotKind.SECTION }
                .map { it.sectionId }
        )
        assertEquals(SlotKind.EMPTY, layout.placements.last().kind)
        assertTrue(layout.placements.all { MainRules.isValid(it) })
        assertEquals(
            layout.placements.map { it.position }.sorted(),
            layout.placements.map { it.position }
        )
    }

    @Test
    fun `return state round trips`() {
        val state = MainReturnState(
            workspaceId = "w1", scrollIndex = 4, scrollOffset = 30,
            builderDone = true, listTwin = true,
            appSettings = mapOf("showLabels" to "0"),
            typeSettings = mapOf("DASHBOARD" to mapOf("badgeDot" to "1"))
        )
        assertEquals(state, MainReturnState.decode(state.encode()))
        assertEquals(MainReturnState(), MainReturnState.decode(null))
        assertEquals(MainReturnState(), MainReturnState.decode(""))
    }
}
