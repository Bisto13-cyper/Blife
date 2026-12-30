package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Back at home goes one level at a time and never closes the app outright. */
class BackNavigationTest {

    @Test
    fun `side bar closes first whatever tab is showing`() {
        assertEquals(HomeBackAction.CLOSE_SIDE_BAR, homeBackAction(sideOpen = true, tabIndex = 0))
        assertEquals(HomeBackAction.CLOSE_SIDE_BAR, homeBackAction(sideOpen = true, tabIndex = 3))
    }

    @Test
    fun `non-main tab returns to the main tab`() {
        for (tab in 1..4) {
            assertEquals(HomeBackAction.GO_TO_MAIN_TAB, homeBackAction(sideOpen = false, tabIndex = tab))
        }
    }

    @Test
    fun `main tab asks before exiting`() {
        assertEquals(HomeBackAction.CONFIRM_EXIT, homeBackAction(sideOpen = false, tabIndex = 0))
    }

    @Test
    fun `main tab index is honoured when it is not zero`() {
        assertEquals(
            HomeBackAction.CONFIRM_EXIT,
            homeBackAction(sideOpen = false, tabIndex = 2, mainTabIndex = 2)
        )
        assertEquals(
            HomeBackAction.GO_TO_MAIN_TAB,
            homeBackAction(sideOpen = false, tabIndex = 0, mainTabIndex = 2)
        )
    }

    // ---- inside a document tab: selection, search, group, then home ----

    @Test
    fun `selection clears before search or group move`() {
        assertEquals(
            TabBackAction.CLEAR_SELECTION,
            tabBackAction(selecting = true, searchOpen = true, inGroup = true)
        )
        assertEquals(
            TabBackAction.CLEAR_SELECTION,
            tabBackAction(selecting = true, searchOpen = false, inGroup = false)
        )
    }

    @Test
    fun `search closes before leaving the group`() {
        assertEquals(
            TabBackAction.CLOSE_SEARCH,
            tabBackAction(selecting = false, searchOpen = true, inGroup = true)
        )
    }

    @Test
    fun `group steps up one level at a time`() {
        assertEquals(
            TabBackAction.LEAVE_GROUP,
            tabBackAction(selecting = false, searchOpen = false, inGroup = true)
        )
    }

    @Test
    fun `at the shelf the tab handler stands aside for home`() {
        assertEquals(
            TabBackAction.NONE,
            tabBackAction(selecting = false, searchOpen = false, inGroup = false)
        )
        // And home then does its own one-level chain.
        assertEquals(HomeBackAction.GO_TO_MAIN_TAB, homeBackAction(false, 3))
        assertEquals(HomeBackAction.CONFIRM_EXIT, homeBackAction(false, 0))
    }
}
