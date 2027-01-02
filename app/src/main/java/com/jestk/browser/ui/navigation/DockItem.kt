package com.jestk.browser.ui.navigation

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder

/**
 * Represents an item rendered in [TabStripRow]'s LazyRow:
 * either a folder indicator or a tab item (which may belong to a folder).
 */
sealed interface DockItem {
    val key: String

    data class TabItem(
        val tab: Tab,
        val folder: TabFolder? = null,
        val isFirstInFolder: Boolean = false,
        val isLastInFolder: Boolean = false,
    ) : DockItem {
        override val key: String get() = tab.id
    }

    data class FolderItem(
        val folder: TabFolder,
        val hasVisibleTabs: Boolean = false,
    ) : DockItem {
        override val key: String get() = "folder_${folder.id}"
    }
}

/**
 * Computes ordered dock items from current tabs and folders.
 * When a folder is collapsed, its member tabs are omitted from the returned list.
 * When a folder is expanded, the folder indicator is followed by its member tabs.
 */
fun computeDockItems(
    tabs: List<Tab>,
    folders: List<TabFolder>,
): List<DockItem> {
    val folderMap = folders.associateBy { it.id }
    val result = mutableListOf<DockItem>()
    val seenFolders = mutableSetOf<String>()

    for (tab in tabs) {
        val folderId = tab.folderId
        if (folderId == null) {
            result.add(DockItem.TabItem(tab = tab))
        } else if (folderId !in seenFolders) {
            seenFolders.add(folderId)
            val folder = folderMap[folderId]
            if (folder != null) {
                val memberTabs = tabs.filter { it.folderId == folderId }
                val isCollapsed = folder.isCollapsed
                val hasVisibleTabs = !isCollapsed && memberTabs.isNotEmpty()
                result.add(DockItem.FolderItem(folder = folder, hasVisibleTabs = hasVisibleTabs))
                if (!isCollapsed) {
                    memberTabs.forEachIndexed { index, mTab ->
                        result.add(
                            DockItem.TabItem(
                                tab = mTab,
                                folder = folder,
                                isFirstInFolder = false,
                                isLastInFolder = index == memberTabs.lastIndex,
                            )
                        )
                    }
                }
            } else {
                result.add(DockItem.TabItem(tab = tab))
            }
        }
    }

    return result
}

/**
 * The tab next to [tabId] in the dock's order: the one after it for a positive [step], before it for a
 * negative one. Null at the end of the strip. Tabs of a collapsed folder are passed over.
 */
fun dockNeighbourTab(
    tabs: List<Tab>,
    folders: List<TabFolder>,
    tabId: String?,
    step: Int,
): Tab? {
    val items = computeDockItems(tabs, folders)
    var index = items.indexOfFirst { it is DockItem.TabItem && it.tab.id == tabId }
    if (index < 0) {
        // The tab itself is in a collapsed folder: count from the folder's chip.
        val folderId = tabs.firstOrNull { it.id == tabId }?.folderId
        index = items.indexOfFirst { it is DockItem.FolderItem && it.folder.id == folderId }
    }
    if (index < 0 || step == 0) return null
    val direction = if (step > 0) 1 else -1
    return generateSequence(index + direction) { it + direction }
        .takeWhile { it in items.indices }
        .firstNotNullOfOrNull { (items[it] as? DockItem.TabItem)?.tab }
}
