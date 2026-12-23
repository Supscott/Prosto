package com.jestk.browser.domain.model

/** What the user chose to show on the dock (PRO-447). The menu has no button: a swipe on the dock opens it. */
data class DockOptions(
    /** Without it, search opens with a tap on the active tab. */
    val showSearchButton: Boolean = true,
    /** The × on the active tab; without it a tab is closed from its menu or by dragging it off the dock. */
    val showCloseButton: Boolean = true,
    /** The page address on the active tab instead of its title and domain. */
    val showAddress: Boolean = false,
    /** The page cards over the raised dock (PRO-574), off until turned on in Settings; their own button turns them off. */
    val showPreviews: Boolean = false,
    /** A button after the tab strip that opens the tab overview. */
    val showTabsButton: Boolean = false,
)
