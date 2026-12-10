package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.WebViewStateStore
import com.jestk.browser.engine.ProfileCleanup
import com.jestk.browser.engine.applyTabWebPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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

    fun createWorkspace(name: String, color: Int, webPrefs: WebPrefs = WebPrefs()) {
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
            )
            workspaceRepository?.insertWorkspace(workspace)
        }
    }

    fun updateWorkspace(workspace: Workspace) {
        scope.launch(ioDispatcher) {
            val previous = getCurrentState().workspaces.find { it.id == workspace.id }
            workspaceRepository?.updateWorkspace(workspace)
            if (previous != null && previous.webPrefs != workspace.webPrefs) followNewWebPrefs(previous.webPrefs, workspace)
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
                    tabRepository.deleteTab(tab.id)
                }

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
            }
        }
    }

    fun moveTabToWorkspace(tabId: String, targetWorkspaceId: String) {
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                val tab = tabRepository.getTabById(tabId) ?: return@withLock
                if (tab.workspaceId == targetWorkspaceId) return@withLock

                val sourceWorkspaceId = tab.workspaceId
                val isCurrentActive = (getCurrentState().activeTabId == tabId)
                val currentUiTabs = getCurrentState().tabs

                // Move tab in DB: update workspaceId and clear folderId
                tabRepository.updateWorkspaceId(id = tabId, workspaceId = targetWorkspaceId, folderId = null)

                val remainingTabs = currentUiTabs.filter { it.id != tabId }
                // Prune folder in source workspace if needed
                tab.folderId?.let { oldFolderId -> ctx.checkAndPruneEmptyFolder(oldFolderId, remainingTabs) }

                val inShownWorkspace = sourceWorkspaceId == getCurrentState().activeWorkspaceId
                val needsNextActive = inShownWorkspace && isCurrentActive
                val newTab = if (needsNextActive && remainingTabs.isEmpty()) {
                    tabRepository.createTab(url = "", title = "", workspaceId = sourceWorkspaceId)
                } else {
                    null
                }
                val nextActive = if (needsNextActive && remainingTabs.isNotEmpty()) {
                    val closedIdx = currentUiTabs.indexOfFirst { it.id == tabId }
                    if (closedIdx > 0) currentUiTabs[closedIdx - 1] else remainingTabs.first()
                } else {
                    null
                }
                (newTab ?: nextActive)?.let { tabRepository.setActiveTab(it.id) }

                // One main block: no frame may see the moved tab still active without its WebView
                // and create it again.
                withContext(Dispatchers.Main.immediate) {
                    webViewPool?.removeWebView(tabId)
                    if (newTab != null) {
                        webViewPool?.onTabActivated(newTab.id, false)
                        tabLoadingProgress[newTab.id] = 100
                        updateUiState { state ->
                            state.copy(
                                tabs = listOf(newTab.copy(isActive = true)),
                                activeTabId = newTab.id,
                                currentUrl = "",
                                pageTitle = "",
                                isLoading = false,
                                loadingProgress = 0f,
                                activeThemeColor = null,
                                activeBottomThemeColor = null,
                                activeOverlay = OverlayType.HOME,
                            )
                        }
                    } else if (nextActive != null) {
                        activation.activateTabInternal(
                            selected = nextActive,
                            removedTabId = tabId,
                            keepOverlayIfTabGrid = true,
                        )
                    } else if (inShownWorkspace) {
                        updateUiState { state ->
                            state.copy(tabs = state.tabs.filterNot { it.id == tabId })
                        }
                    }
                }
            }
        }
    }
}
