package com.blife_os.bisto.core

/**
 * What one Back press does at the outermost level of the app: the home
 * screen, where the navigation back stack holds only the start destination
 * and there is no inner route left to pop. Inner routes never reach this:
 * the NavHost pops them one level at a time, and dialogs, popups and the
 * keyboard consume Back before it reaches the home screen at all.
 */
enum class HomeBackAction {
    /** The side bar overlay is open: close it, stay where you are. */
    CLOSE_SIDE_BAR,

    /** On a non-main tab: return to the first (main) tab. */
    GO_TO_MAIN_TAB,

    /** On the main tab: ask before closing; one Back never exits. */
    CONFIRM_EXIT
}

/**
 * One level at a time, outermost last: side bar first, then the tab,
 * then the exit confirmation.
 */
fun homeBackAction(sideOpen: Boolean, tabIndex: Int, mainTabIndex: Int = 0): HomeBackAction = when {
    sideOpen -> HomeBackAction.CLOSE_SIDE_BAR
    tabIndex != mainTabIndex -> HomeBackAction.GO_TO_MAIN_TAB
    else -> HomeBackAction.CONFIRM_EXIT
}
