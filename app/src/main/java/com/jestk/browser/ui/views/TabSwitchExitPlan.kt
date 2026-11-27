package com.jestk.browser.ui.views

import com.jestk.browser.domain.model.Tab

/** Tuning constants of the page-change animation played when another tab is picked. */
internal object TabSwitchTransitionSpec {
    const val DURATION_MS = 220
    const val END_SCALE = 0.94f

    /** Share of the page width the outgoing page travels. */
    const val SLIDE_FRACTION = 0.25f

    /** The captured frame is downscaled to at most this width: a software draw is the cost. */
    const val CAPTURE_MAX_WIDTH_PX = 540
}

/** Where the outgoing page goes; [sign] is the direction of its horizontal travel. */
internal enum class TabSwitchExitDirection(val sign: Int) {
    /** Shrinks and fades without moving (the tabs are not comparable by position). */
    InPlace(0),

    /** The picked tab is left of the old one: the old page leaves to the right. */
    SlideRight(1),

    /** The picked tab is right of the old one: the old page leaves to the left. */
    SlideLeft(-1),
}

/** Direction from the positions of the old and the new tab in the dock's displayed list. */
internal fun tabSwitchExitDirection(oldIndex: Int, newIndex: Int): TabSwitchExitDirection = when {
    oldIndex < 0 || newIndex < 0 || oldIndex == newIndex -> TabSwitchExitDirection.InPlace
    newIndex < oldIndex -> TabSwitchExitDirection.SlideRight
    else -> TabSwitchExitDirection.SlideLeft
}

/**
 * Decides how the outgoing page of a tab switch is animated, or null for no animation.
 *
 * [newTabs] is the dock's displayed list. An old tab missing from it in the same workspace was
 * just closed: no animation. A workspace change or an incognito/normal switch has no position
 * order, so the page only shrinks and fades.
 */
internal fun planTabSwitchExit(
    oldTabId: String,
    newTabId: String,
    oldTabs: List<Tab>,
    newTabs: List<Tab>,
    oldWorkspaceId: String?,
    newWorkspaceId: String?,
): TabSwitchExitDirection? {
    if (oldTabId == newTabId) return null
    val oldIndex = newTabs.indexOfFirst { it.id == oldTabId }
    val newIndex = newTabs.indexOfFirst { it.id == newTabId }
    if (oldWorkspaceId != newWorkspaceId) return TabSwitchExitDirection.InPlace
    if (oldIndex < 0) return null
    val oldIncognito = oldTabs.firstOrNull { it.id == oldTabId }?.isIncognito
    val newIncognito = newTabs.getOrNull(newIndex)?.isIncognito
    if (oldIncognito != null && newIncognito != null && oldIncognito != newIncognito) {
        return TabSwitchExitDirection.InPlace
    }
    return tabSwitchExitDirection(oldIndex, newIndex)
}
