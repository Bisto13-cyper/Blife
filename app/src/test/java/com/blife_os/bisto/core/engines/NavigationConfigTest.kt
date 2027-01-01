package com.blife_os.bisto.core.engines

import com.blife_os.bisto.core.engines.navigation.MainMode
import com.blife_os.bisto.core.engines.navigation.NavMode
import com.blife_os.bisto.core.engines.navigation.NavigationConfig
import com.blife_os.bisto.core.engines.navigation.ShellBackAction
import com.blife_os.bisto.core.engines.navigation.shellBackAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationConfigTest {

    private val known = setOf("main", "ideas", "sheets", "notes", "works", "people")

    @Test
    fun `validation drops unknown main and duplicate slots`() {
        val config = NavigationConfig(
            slots = listOf("ideas", "main", "ideas", "gone"),
            moreEntries = listOf("people", "people", "gone"),
            startSectionId = "gone"
        ).validated(known)
        assertEquals(listOf("ideas", null, null, null), config.slots)
        assertEquals(listOf("people"), config.moreEntries)
        assertEquals("main", config.startSectionId)
    }

    @Test
    fun `validation appends newly added sections to more`() {
        // Existing user config from before Clock existed (G11).
        val config = NavigationConfig(
            slots = listOf("ideas", "sheets", "notes", "works"),
            moreEntries = listOf("people"),
            moreHidden = setOf("people")
        ).validated(
            known + "clock",
            moreEligibleIds = listOf("ideas", "people", "clock", "search")
        )
        // Slotted and already-in-More sections are not duplicated,
        // the new one lands in More, hidden stays hidden.
        assertEquals(listOf("people", "clock"), config.moreEntries)
        assertEquals(listOf("clock"), config.visibleMore())
    }

    @Test
    fun `withSlot moves instead of duplicating and can empty`() {
        val config = NavigationConfig(slots = listOf("ideas", "sheets", "notes", "works"))
        val moved = config.withSlot(3, "ideas")
        assertEquals(listOf(null, "sheets", "notes", "ideas"), moved.slots)
        assertNull(moved.withSlot(1, null).slots[1])
    }

    @Test
    fun `more mode renders three slots and hides entries`() {
        val config = NavigationConfig(
            slots = listOf("ideas", "sheets", "notes", "works"),
            mode = NavMode.MAIN_PLUS_3_MORE,
            moreEntries = listOf("people", "works"),
            moreHidden = setOf("works")
        )
        assertEquals(3, config.visibleSlots().size)
        assertEquals(listOf("people"), config.visibleMore())
    }

    @Test
    fun `codec round trips including arabic labels`() {
        val config = NavigationConfig(
            slots = listOf("ideas", null, "notes", "works"),
            mode = NavMode.MAIN_PLUS_3_MORE,
            moreEntries = listOf("people"),
            moreHidden = setOf("people"),
            sideEntries = listOf("people", "notes"),
            sideEnabled = false,
            startSectionId = "notes",
            lastMainMode = MainMode.ROOM,
            customLabels = mapOf("notes" to "مفكرتي | الخاصة"),
            customIcons = mapOf("notes" to "star")
        )
        assertEquals(config, NavigationConfig.decode(config.encode()))
    }

    @Test
    fun `decode tolerates garbage`() {
        val config = NavigationConfig.decode("not;a;config")
        assertEquals(NavMode.MAIN_PLUS_4, config.mode)
        assertEquals(MainMode.DASHBOARD, config.lastMainMode)
        assertEquals(NavigationConfig(), NavigationConfig.decode(null))
    }

    @Test
    fun `back steps innermost first and never exits directly`() {
        assertEquals(ShellBackAction.CLOSE_MORE, shellBackAction(true, true, false))
        assertEquals(ShellBackAction.CLOSE_SIDE, shellBackAction(false, true, false))
        assertEquals(ShellBackAction.GO_TO_MAIN, shellBackAction(false, false, false))
        assertEquals(ShellBackAction.CONFIRM_EXIT, shellBackAction(false, false, true))
    }

    @Test
    fun `reorder moves entries`() {
        val config = NavigationConfig(moreEntries = listOf("a", "b", "c"))
        assertEquals(listOf("b", "c", "a"), config.moveMore(0, 2).moreEntries)
        assertEquals(listOf("a", "b", "c"), config.moveMore(0, 9).moreEntries)
    }
}
