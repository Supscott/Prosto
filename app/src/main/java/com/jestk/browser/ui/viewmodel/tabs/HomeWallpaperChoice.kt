package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** Where in [Workspace.wallpapers] the next Home tab takes its photo; null without photos. */
private val Workspace.nextWallpaperIndex: Int?
    get() = if (wallpapers.isEmpty()) null else wallpaperCursor.mod(wallpapers.size)

/** The tab a workspace that is not active shows on its card, and opens with. */
internal fun BrowserUiState.tabOfWorkspace(workspaceId: String): Tab? {
    val tabs = allTabs.ifEmpty { tabs }.filter { it.workspaceId == workspaceId }
    return tabs.find { it.isActive } ?: tabs.maxByOrNull { it.lastActiveTimestamp }
}

/** The photo a Home tab of the workspace opens with: the one it [has], if the workspace still holds it, else the next. */
internal fun Workspace.homePhoto(has: String?): String? =
    has?.takeIf { it in wallpapers } ?: nextWallpaperIndex?.let { wallpapers[it] }

/**
 * The state with a photo for the active tab if it shows Home and has none its workspace still holds. A new Home tab, and one
 * whose photo was removed, takes the next photo of the workspace, round and round; a tab that has one keeps it.
 */
internal fun BrowserUiState.withHomeWallpaper(): BrowserUiState {
    if (!isHomeContentVisible && !isHomeBehindSearch) return this
    val tab = activeTab ?: return this
    val workspace = activeWorkspace ?: return this
    val index = workspace.nextWallpaperIndex ?: return this
    if (tab.workspaceId != workspace.id || activeHomeWallpaper != null) return this
    val next = workspace.copy(wallpaperCursor = (index + 1) % workspace.wallpapers.size)
    return copy(
        homeWallpapers = homeWallpapers + (tab.id to workspace.wallpapers[index]),
        workspaces = workspaces.map { if (it.id == next.id) next else it },
    )
}

/**
 * [updateUiState] that also gives Home its photo, in the same update that shows it: its first frame then has the photo and
 * the photo's colours. Every way to a Home tab goes through the tab coordinator, so this one place covers them all.
 * [onTaken] gets the workspace whose cursor moved, once per update, however often the update was retried.
 */
internal fun withHomeWallpaperChoice(
    updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    onTaken: (Workspace) -> Unit,
): ((BrowserUiState) -> BrowserUiState) -> Unit =
    { transform ->
        var taken: Workspace? = null
        updateUiState { state ->
            val changed = transform(state)
            changed.withHomeWallpaper().also { taken = if (it === changed) null else it.activeWorkspace }
        }
        taken?.let(onTaken)
    }

/**
 * The photos worth keeping decoded, most needed first: the one on screen, the one "+" takes next, those of the other Home
 * tabs of the workspace, those on the cards of the other workspaces.
 */
internal fun BrowserUiState.wallpapersToKeepReady(limit: Int): List<String> {
    val workspace = activeWorkspace ?: return emptyList()
    val next = workspace.nextWallpaperIndex?.let { workspace.wallpapers[it] }
    val ofOtherTabs = tabs.filter { it.isHomeTab }.mapNotNull { homeWallpapers[it.id] }
    val ofWorkspace = (listOf(activeHomeWallpaper, next) + ofOtherTabs).filterNotNull().filter { it in workspace.wallpapers }
    val ofOtherWorkspaces =
        workspaces.filter { it.id != workspace.id }.mapNotNull { other ->
            val tab = tabOfWorkspace(other.id)
            if (tab == null || tab.isHomeTab) other.homePhoto(homeWallpapers[tab?.id]) else null
        }
    return (ofWorkspace + ofOtherWorkspaces).distinct().take(limit)
}
