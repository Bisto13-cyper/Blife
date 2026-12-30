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

/**
 * What one Back press does inside a document tab (Notes, Ideas, Sheets)
 * before the home screen's handler ever sees it. The tab screens register
 * their BackHandler after the home screen's, and the dispatcher runs the
 * most recently registered enabled handler first, so a tab steps up its
 * own levels — selection, then search, then group — and only when none
 * of those is open does Back fall through to [homeBackAction] (main tab,
 * then the exit confirmation). Dialogs, popups and the keyboard still
 * consume Back before either handler.
 */
enum class TabBackAction {
    /** Multi-select is active: clear it, stay in the group/search. */
    CLEAR_SELECTION,

    /** Search is open: close it (and its query), stay in the group. */
    CLOSE_SEARCH,

    /** Inside a group or subgroup: step up to its parent, one level. */
    LEAVE_GROUP,

    /** Nothing to step up from: the home handler decides. */
    NONE
}

/**
 * One level at a time, innermost first: selection is the most recent,
 * most modal state, then the search field over the list, then the
 * group the list is showing.
 */
fun tabBackAction(
    selecting: Boolean,
    searchOpen: Boolean,
    inGroup: Boolean
): TabBackAction = when {
    selecting -> TabBackAction.CLEAR_SELECTION
    searchOpen -> TabBackAction.CLOSE_SEARCH
    inGroup -> TabBackAction.LEAVE_GROUP
    else -> TabBackAction.NONE
}
