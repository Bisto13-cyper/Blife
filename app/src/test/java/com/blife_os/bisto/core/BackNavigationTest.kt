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
}
