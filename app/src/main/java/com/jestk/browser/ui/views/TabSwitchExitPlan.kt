package com.jestk.browser.ui.views

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.ui.navigation.DockItem
import com.jestk.browser.ui.navigation.computeDockItems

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
 * Position of [tabId] among the dock's displayed items, or -1 when it is not shown. A tab inside
 * a collapsed folder takes its folder chip's position.
 */
internal fun dockPositionOf(tabId: String, tabs: List<Tab>, folders: List<TabFolder>): Int {
    val tab = tabs.firstOrNull { it.id == tabId } ?: return -1
    return computeDockItems(tabs, folders).indexOfFirst { item ->
        when (item) {
            is DockItem.TabItem -> item.tab.id == tabId
            is DockItem.FolderItem -> item.folder.id == tab.folderId && item.folder.isCollapsed
        }
    }
}

/**
 * Decides how the outgoing page of a tab switch is animated, or null for no animation.
 *
 * Positions follow the dock's displayed order ([computeDockItems]) over [newTabs]. An old tab
 * missing from [newTabs] in the same workspace was just closed: no animation. While an earlier
 * exit animation still runs ([exitRunning]) nothing new is captured: it finishes undisturbed.
 * A workspace change or an incognito/normal switch (a workspace holds both) is not a move along
 * the dock, so the page only shrinks and fades.
 */
internal fun planTabSwitchExit(
    oldTabId: String,
    newTabId: String,
    oldTabs: List<Tab>,
    newTabs: List<Tab>,
    folders: List<TabFolder>,
    oldWorkspaceId: String?,
    newWorkspaceId: String?,
    exitRunning: Boolean = false,
): TabSwitchExitDirection? {
    if (exitRunning || oldTabId == newTabId) return null
    if (oldWorkspaceId != newWorkspaceId) return TabSwitchExitDirection.InPlace
    val oldIndex = dockPositionOf(oldTabId, newTabs, folders)
    val newIndex = dockPositionOf(newTabId, newTabs, folders)
    if (oldIndex < 0) return null
    val oldIncognito = oldTabs.firstOrNull { it.id == oldTabId }?.isIncognito
    val newIncognito = newTabs.getOrNull(newIndex)?.isIncognito
    if (oldIncognito != null && newIncognito != null && oldIncognito != newIncognito) {
        return TabSwitchExitDirection.InPlace
    }
    return tabSwitchExitDirection(oldIndex, newIndex)
}
