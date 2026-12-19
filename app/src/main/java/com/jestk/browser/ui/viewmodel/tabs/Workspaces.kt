package com.jestk.browser.ui.viewmodel.tabs

import androidx.annotation.MainThread
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.ProfileCleanup
import com.jestk.browser.engine.SnapshotEngine
import com.jestk.browser.engine.WallpaperStore
import com.jestk.browser.engine.WebViewStateStore
import com.jestk.browser.engine.applyTabWebPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

internal class Workspaces(
    private val ctx: TabCoordinatorContext,
    private val activation: TabActivation,
) {
    private val tabRepository = ctx.tabRepository
    private val webViewPool = ctx.webViewPool
    private val tabOperationMutex = ctx.tabOperationMutex
    private val tabThemeColors = ctx.tabThemeColors
    private val getCurrentState = ctx.getCurrentState
    private val updateUiState = ctx.updateUiState
    private val scope = ctx.scope
    private val ioDispatcher = ctx.ioDispatcher
    private val tabLoadingProgress = ctx.tabLoadingProgress
    private val dismissedExternalAppDomains = ctx.dismissedExternalAppDomains
    private val pendingExternalAppPrompts = ctx.pendingExternalAppPrompts
    private val timedOutExternalAppDomains = ctx.timedOutExternalAppDomains
    private val tabBottomThemeColors = ctx.tabBottomThemeColors
    private val tabFolderRepository = ctx.tabFolderRepository
    private val workspaceRepository = ctx.workspaceRepository
    private val recentlyClosedTabsByWorkspace = ctx.recentlyClosedTabsByWorkspace
    private val activeWorkspaceIdFlow = ctx.activeWorkspaceIdFlow
    private var cachedAllTabs: List<Tab>
        get() = ctx.cachedAllTabs
        set(value) {
            ctx.cachedAllTabs = value
        }
    private var cachedAllFolders: List<TabFolder>
        get() = ctx.cachedAllFolders
        set(value) {
            ctx.cachedAllFolders = value
        }

    fun switchWorkspace(targetWorkspaceId: String) {
        if (getCurrentState().activeWorkspaceId == targetWorkspaceId) return
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                switchWorkspaceInternal(targetWorkspaceId)
            }
        }
    }

    private suspend fun switchWorkspaceInternal(targetWorkspaceId: String, preserveOverview: Boolean = false) {
        val allTabs = if (cachedAllTabs.isNotEmpty()) cachedAllTabs else tabRepository.getInitialTabs()
        val targetTabs = allTabs.filter { it.workspaceId == targetWorkspaceId }
        val allFolders = if (cachedAllFolders.isNotEmpty()) cachedAllFolders else (tabFolderRepository?.getAllFoldersSync() ?: emptyList())
        val targetFolders = allFolders.filter { it.workspaceId == targetWorkspaceId }

        activeWorkspaceIdFlow.value = targetWorkspaceId
        val targetRecentlyClosed = recentlyClosedTabsByWorkspace[targetWorkspaceId]

        val overlay = if (preserveOverview) OverlayType.WORKSPACES else null

        if (targetTabs.isEmpty()) {
            val newTab = tabRepository.createTab(url = "", title = "", workspaceId = targetWorkspaceId)
            tabRepository.setActiveTab(newTab.id)
            webViewPool?.onTabActivated(newTab.id, false)
            tabLoadingProgress[newTab.id] = 100
            val activeTab = newTab.copy(isActive = true)
            updateUiState { state ->
                state.copy(
                    activeWorkspaceId = targetWorkspaceId,
                    tabs = listOf(activeTab),
                    folders = targetFolders,
                    activeTabId = activeTab.id,
                    currentUrl = "",
                    pageTitle = "",
                    isLoading = false,
                    loadingProgress = 0f,
                    canGoBack = false,
                    canGoForward = false,
                    activeThemeColor = null,
                    activeBottomThemeColor = null,
                    activeOverlay = overlay ?: OverlayType.HOME,
                    activeScreen = ScreenType.NONE,
                    recentlyClosedTab = targetRecentlyClosed,
                    showUndoTabCloseSnackbar = targetRecentlyClosed != null,
                )
            }
        } else {
            val targetActive = targetTabs.find { it.isActive }
                ?: targetTabs.maxByOrNull { it.lastActiveTimestamp }
                ?: targetTabs.first()

            tabRepository.setActiveTab(targetActive.id)
            val updatedTargetTabs = targetTabs.map { t ->
                val c = tabThemeColors[t.id] ?: t.themeColor
                val bc = tabBottomThemeColors[t.id] ?: t.bottomThemeColor
                if (t.id == targetActive.id) {
                    t.copy(isActive = true, themeColor = c, bottomThemeColor = bc)
                } else {
                    t.copy(isActive = false, themeColor = c, bottomThemeColor = bc)
                }
            }
            // Activation reads the WebView; one main block also shows no frame with half the switch.
            withContext(Dispatchers.Main.immediate) {
                updateUiState { state ->
                    state.copy(
                        activeWorkspaceId = targetWorkspaceId,
                        activeTabId = targetActive.id,
                        tabs = updatedTargetTabs,
                        folders = targetFolders,
                        activeScreen = ScreenType.NONE,
                        recentlyClosedTab = targetRecentlyClosed,
                        showUndoTabCloseSnackbar = targetRecentlyClosed != null,
                    )
                }
                activation.activateTabInternal(
                    selected = targetActive,
                    keepOverlayIfTabGrid = false,
                )
                if (overlay != null) {
                    updateUiState { it.copy(activeOverlay = overlay) }
                }
            }
        }
    }

    fun createWorkspace(name: String, color: Int, webPrefs: WebPrefs = WebPrefs(), wallpapers: List<String> = emptyList()) {
        scope.launch(ioDispatcher) {
            val currentWorkspaces = workspaceRepository?.getAllWorkspacesSync() ?: getCurrentState().workspaces
            val id = "ws_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
            val position = (currentWorkspaces.maxOfOrNull { it.position } ?: 0) + 1
            val workspace = Workspace(
                id = id,
                name = name.trim(),
                color = color,
                position = position,
                profileName = id,
                createdAt = System.currentTimeMillis(),
                webPrefs = webPrefs,
                wallpapers = wallpapers,
            )
            workspaceRepository?.insertWorkspace(workspace)
        }
    }

    fun updateWorkspace(workspace: Workspace) {
        scope.launch(ioDispatcher) {
            val previous = getCurrentState().workspaces.find { it.id == workspace.id }
            workspaceRepository?.updateWorkspace(workspace)
            if (previous != null) WallpaperStore.delete(previous.wallpapers - workspace.wallpapers.toSet())
            if (previous != null && previous.webPrefs != workspace.webPrefs) followNewWebPrefs(previous.webPrefs, workspace)
        }
    }

    /** A Home tab takes the next wallpaper of its workspace, round and round; a tab that has one keeps it. */
    fun assignHomeWallpaper(tabId: String) {
        scope.launch(ioDispatcher) {
            val state = getCurrentState()
            val workspace = state.activeWorkspace ?: return@launch
            if (tabId in state.homeWallpapers || workspace.wallpapers.isEmpty()) return@launch
            val index = workspace.wallpaperCursor.mod(workspace.wallpapers.size)
            val next = workspace.copy(wallpaperCursor = (index + 1) % workspace.wallpapers.size)
            updateUiState {
                it.copy(
                    homeWallpapers = it.homeWallpapers + (tabId to workspace.wallpapers[index]),
                    workspaces = it.workspaces.map { ws -> if (ws.id == next.id) next else ws },
                )
            }
            workspaceRepository?.updateWorkspace(next)
        }
    }

    private suspend fun followNewWebPrefs(previous: WebPrefs, workspace: Workspace) {
        // The state first: an attach composed before the repository emits would undo the change.
        updateUiState { state -> state.copy(workspaces = state.workspaces.map { if (it.id == workspace.id) workspace else it }) }
        val allTabs = cachedAllTabs.ifEmpty { tabRepository.getInitialTabs() }
        // A tab with its own switch for the changed value keeps its page.
        val tabs = allTabs.filter { it.workspaceId == workspace.id && it.webPrefs(previous) != it.webPrefs(workspace.webPrefs) }
        val incognitoTabIds = tabs.filter { it.isIncognito }.mapTo(HashSet()) { it.id }
        webViewPool?.applyTabWebPrefs(tabs.associate { it.id to it.webPrefs(workspace.webPrefs) }, incognitoTabIds)
    }

    /** A value equal to the workspace's is not stored, so the tab follows the workspace again. */
    fun setTabWebPrefs(tabId: String, prefs: WebPrefs) {
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                val tab = tabRepository.getTabById(tabId) ?: return@withLock
                val workspacePrefs = getCurrentState().workspaces.find { it.id == tab.workspaceId }?.webPrefs ?: WebPrefs()
                val javaScript = prefs.javaScript.takeIf { it != workspacePrefs.javaScript }
                val desktopUa = prefs.desktopUa.takeIf { it != workspacePrefs.desktopUa }
                tabRepository.updateWebOverrides(tabId, javaScript, desktopUa)
                fun List<Tab>.switched() =
                    map { if (it.id == tabId) it.copy(javaScriptOverride = javaScript, desktopUaOverride = desktopUa) else it }
                cachedAllTabs = cachedAllTabs.switched()
                // The state first: an attach composed before the repository emits would undo the change.
                updateUiState { it.copy(tabs = it.tabs.switched(), allTabs = it.allTabs.switched()) }
                val incognitoTabIds = if (tab.isIncognito) setOf(tabId) else emptySet()
                webViewPool?.applyTabWebPrefs(mapOf(tabId to prefs), incognitoTabIds)
            }
        }
    }

    fun deleteWorkspace(workspaceId: String) {
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                val currentWorkspaces = workspaceRepository?.getAllWorkspacesSync() ?: getCurrentState().workspaces
                if (currentWorkspaces.size <= 1) return@withLock // Cannot delete the last workspace

                val wasActive = (getCurrentState().activeWorkspaceId == workspaceId)
                val nextWorkspace = currentWorkspaces.firstOrNull { it.id != workspaceId }

                if (wasActive && nextWorkspace != null) {
                    val wasInOverview = (getCurrentState().activeOverlay == OverlayType.WORKSPACES)
                    switchWorkspaceInternal(nextWorkspace.id, preserveOverview = wasInOverview)
                }

                // Close and clean up all tabs in the deleted workspace
                val allTabs = if (cachedAllTabs.isNotEmpty()) cachedAllTabs else tabRepository.getInitialTabs()
                val tabsToDelete = allTabs.filter { it.workspaceId == workspaceId }
                tabsToDelete.forEach { tab ->
                    tabThemeColors.remove(tab.id)
                    tabBottomThemeColors.remove(tab.id)
                    ctx.endTabLoad(tab.id)
                    tabLoadingProgress.remove(tab.id)
                    dismissedExternalAppDomains.remove(tab.id)
                    pendingExternalAppPrompts.remove(tab.id)
                    timedOutExternalAppDomains.remove(tab.id)
                    ctx.forgetTabSafetyState(tab.id)
                    WebViewStateStore.delete(tab.id)
                    SnapshotEngine.deleteTabSnapshot(tab.id)
                    FaviconManager.deleteTabFavicons(tab.id)
                    tabRepository.deleteTab(tab.id)
                }

                recentlyClosedTabsByWorkspace.remove(workspaceId)

                // Clean up folders in the deleted workspace
                val allFolders = if (cachedAllFolders.isNotEmpty()) cachedAllFolders else (tabFolderRepository?.getAllFoldersSync() ?: emptyList())
                allFolders.filter { it.workspaceId == workspaceId }.forEach { folder ->
                    tabFolderRepository?.deleteFolder(folder.id)
                }

                // Delete profile and workspace itself
                val wsToDelete = currentWorkspaces.find { it.id == workspaceId }
                val profileToDelete = wsToDelete?.profileName ?: workspaceId
                // WebView teardown and profile deletion are @UiThread; this coroutine runs on IO.
                webViewPool?.let { ProfileCleanup.deleteWorkspaceProfile(it, profileToDelete, tabsToDelete.map { tab -> tab.id }) }
                workspaceRepository?.deleteWorkspace(workspaceId)
                WallpaperStore.delete(wsToDelete?.wallpapers.orEmpty())
            }
        }
    }

    fun moveTabToWorkspace(tabId: String, targetWorkspaceId: String) {
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                val tab = tabRepository.getTabById(tabId) ?: return@withLock
                if (tab.workspaceId == targetWorkspaceId) return@withLock
                val sourceWorkspaceId = tab.workspaceId

                // Move tab in DB: update workspaceId and clear folderId
                tabRepository.updateWorkspaceId(id = tabId, workspaceId = targetWorkspaceId, folderId = null)

                // Prune folder in source workspace if needed
                tab.folderId?.let { oldFolderId ->
                    ctx.checkAndPruneEmptyFolder(oldFolderId, getCurrentState().tabs.filter { it.id != tabId })
                }

                // One main block: no frame may see the moved tab still active without its WebView
                // and create it again.
                val replacement = withContext(Dispatchers.Main.immediate) {
                    webViewPool?.removeWebView(tabId)
                    leaveMovedTab(tabId, sourceWorkspaceId)
                }
                if (replacement != null) {
                    // A Home tab made for an emptied list is not stored yet.
                    if (tabRepository.getTabById(replacement.id) == null) {
                        tabRepository.createTab(url = "", title = "", id = replacement.id, workspaceId = sourceWorkspaceId)
                    }
                    // A pick or close made since the main block is queued behind this lock.
                    tabRepository.setActiveTab(replacement.id)
                }
            }
        }
    }

    /**
     * Takes a moved tab off the shown list and returns the tab that became active instead, if any.
     * Reads the state at this moment: the user may have picked or closed a tab while the database
     * was being written.
     */
    @MainThread
    private fun leaveMovedTab(tabId: String, sourceWorkspaceId: String): Tab? {
        val state = getCurrentState()
        if (state.activeWorkspaceId != sourceWorkspaceId) return null
        if (state.activeTabId != tabId) {
            updateUiState { it.copy(tabs = it.tabs.filterNot { tab -> tab.id == tabId }) }
            return null
        }
        val others = state.tabs.filter { it.id != tabId }
        if (others.isNotEmpty()) {
            val movedIndex = state.tabs.indexOfFirst { it.id == tabId }
            val next = if (movedIndex > 0) state.tabs[movedIndex - 1] else others.first()
            activation.activateTabInternal(selected = next, removedTabId = tabId, keepOverlayIfTabGrid = true)
            return next
        }
        val home = Tab(
            id = UUID.randomUUID().toString(),
            url = "",
            title = "",
            lastActiveTimestamp = System.currentTimeMillis(),
            isActive = true,
            workspaceId = sourceWorkspaceId,
        )
        webViewPool?.onTabActivated(home.id, false)
        tabLoadingProgress[home.id] = 100
        updateUiState {
            it.copy(
                tabs = listOf(home),
                activeTabId = home.id,
                currentUrl = "",
                pageTitle = "",
                isLoading = false,
                loadingProgress = 0f,
                activeThemeColor = null,
                activeBottomThemeColor = null,
                activeOverlay = OverlayType.HOME,
            )
        }
        return home
    }
}
