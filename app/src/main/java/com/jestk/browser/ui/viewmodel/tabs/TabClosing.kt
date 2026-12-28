package com.jestk.browser.ui.viewmodel.tabs

import android.util.Log
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.IncognitoProfile
import com.jestk.browser.engine.SnapshotEngine
import com.jestk.browser.engine.WebViewStateStore
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.util.UrlForLog
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

private const val TAG = "TabCoordinator"

internal class TabClosing(
    private val ctx: TabCoordinatorContext,
    private val activation: TabActivation,
) {
    private val tabRepository = ctx.tabRepository
    private val webViewPool = ctx.webViewPool
    private val tabOperationMutex = ctx.tabOperationMutex
    private val tabThemeColors = ctx.tabThemeColors
    private val getCurrentState = ctx.getCurrentState
    private val updateUiState = ctx.updateUiState
    private val emitNavigation = ctx.emitNavigation
    private val scope = ctx.scope
    private val ioDispatcher = ctx.ioDispatcher
    private val tabLoadingProgress = ctx.tabLoadingProgress
    private val dismissedExternalAppDomains = ctx.dismissedExternalAppDomains
    private val pendingExternalAppPrompts = ctx.pendingExternalAppPrompts
    private val timedOutExternalAppDomains = ctx.timedOutExternalAppDomains
    private val tabBottomThemeColors = ctx.tabBottomThemeColors
    private val recentlyClosedTabsByWorkspace = ctx.recentlyClosedTabsByWorkspace

    /** Drops what the coordinator holds in memory about a closed tab. */
    private fun forgetTabCaches(tabId: String) {
        tabThemeColors.remove(tabId)
        tabBottomThemeColors.remove(tabId)
        ctx.endTabLoad(tabId)
        tabLoadingProgress.remove(tabId)
        dismissedExternalAppDomains.remove(tabId)
        pendingExternalAppPrompts.remove(tabId)
        timedOutExternalAppDomains.remove(tabId)
        ctx.popupOpeners.remove(tabId)
    }

    /**
     * A link from another app that turned out to be a download shows no page: its tab goes, and the
     * tab used before it comes back.
     */
    fun closeTabLeftByDownload(tabId: String) {
        val state = getCurrentState()
        if (tabId !in state.externalAppTabIds) return
        val window = state.simpleWindows[tabId]
        if (window?.isOwnTask == true) return
        val closing = state.tabs.find { it.id == tabId } ?: return
        val previous = state.tabs
            .filter { it.id != tabId && it.workspaceId == closing.workspaceId }
            .maxByOrNull { it.lastActiveTimestamp }
        closeTab(tabId, returnTo = window?.returnTabId ?: previous?.id, leavesUndo = false)
    }

    /** [returnTo] is the tab to show next when [tabId] is the active one; its neighbour otherwise. */
    fun closeTab(tabId: String, returnTo: String? = null, leavesUndo: Boolean = true) {
        Log.d(TAG, "Closing tab $tabId")
        // A window without a dock goes without a trace in the dock: no undo, and back to where it was opened from.
        val window = getCurrentState().simpleWindows[tabId]
        if (window != null) updateUiState { it.copy(simpleWindows = it.simpleWindows - tabId) }
        val isTraceless = window != null || !leavesUndo
        val neverPublished = WindowTransportHandler.isPopupPending(tabId) && getCurrentState().tabs.none { it.id == tabId }
        forgetTabCaches(tabId)
        val isIncognito = getCurrentState().allTabs.find { it.id == tabId }?.isIncognito == true
        val isLastIncognito = isIncognito && getCurrentState().allTabs.none { it.isIncognito && it.id != tabId }
        // An incognito state is never saved. The last incognito tab clears the session's HTTP cache
        // through its WebView, then ends the session now, so a tab opened next gets a fresh profile.
        if (isLastIncognito) webViewPool?.getWebView(tabId)?.clearCache(true)
        webViewPool?.removeWebView(tabId, keepState = !isIncognito)
        WindowTransportHandler.releasePopup(tabId)
        if (isLastIncognito) IncognitoProfile.endSession()
        ctx.forgetTabSafetyState(tabId)
        WebViewStateStore.onTabClosed(tabId)
        // A popup that got no tab leaves the undo snackbar as it was.
        if (neverPublished) return
        if (tabId in getCurrentState().externalAppTabIds) {
            updateUiState { it.copy(externalAppTabIds = it.externalAppTabIds - tabId) }
        }

        val currentTabs = getCurrentState().tabs
        val closingTab = currentTabs.find { it.id == tabId }
        val closedIdx = currentTabs.indexOfFirst { it.id == tabId }
        val wasActive = getCurrentState().activeTabId == tabId
        val remainingTabs = currentTabs.filter { it.id != tabId }

        closingTab?.folderId?.let { folderId ->
            ctx.checkAndPruneEmptyFolder(folderId, remainingTabs)
        }

        val effectiveWorkspaceId = closingTab?.workspaceId ?: getCurrentState().activeWorkspaceId
        // An incognito tab leaves no trace: it cannot be undone or reopened from the recent list.
        val undoTab = closingTab?.takeUnless { it.isIncognito || isTraceless }
        if (undoTab != null) {
            recentlyClosedTabsByWorkspace[effectiveWorkspaceId] = undoTab
        }

        if (!wasActive) {
            updateUiState { state ->
                val updatedTabs = state.tabs.filter { it.id != tabId }.map { t ->
                    val c = tabThemeColors[t.id] ?: t.themeColor
                    t.copy(themeColor = c)
                }
                state.copy(
                    tabs = updatedTabs,
                    recentlyClosedTab = undoTab,
                    showUndoTabCloseSnackbar = undoTab != null,
                )
            }
            scope.launch(ioDispatcher) {
                SnapshotEngine.deleteTabSnapshot(tabId)
                FaviconManager.deleteTabFavicons(tabId)
                tabOperationMutex.withLock {
                    val tabToSave = undoTab ?: tabRepository.getTabById(tabId)?.takeUnless { it.isIncognito || isTraceless }
                    if (tabToSave != null) {
                        recentlyClosedTabsByWorkspace[effectiveWorkspaceId] = tabToSave
                    }
                    tabRepository.closeTab(tabId)
                }
            }
            return
        }

        if (remainingTabs.isEmpty() && ctx.isSiteWindow) {
            updateUiState { it.copy(tabs = emptyList(), activeTabId = null) }
            emitNavigation(NavigationCommand.CloseSiteWindow)
            return
        }

        if (remainingTabs.isEmpty()) {
            updateUiState { state ->
                state.copy(
                    tabs = emptyList(),
                    activeTabId = null,
                    currentUrl = "",
                    pageTitle = "",
                    isLoading = false,
                    loadingProgress = 0f,
                    activeThemeColor = null,
                    activeOverlay = if (state.activeOverlay == OverlayType.TAB_GRID) OverlayType.TAB_GRID else OverlayType.HOME,
                    recentlyClosedTab = undoTab,
                    showUndoTabCloseSnackbar = undoTab != null,
                    externalAppPrompt = null,
                )
            }
            scope.launch(ioDispatcher) {
                SnapshotEngine.deleteTabSnapshot(tabId)
                FaviconManager.deleteTabFavicons(tabId)
                tabOperationMutex.withLock {
                    val tabToSave = undoTab ?: tabRepository.getTabById(tabId)?.takeUnless { it.isIncognito || isTraceless }
                    if (tabToSave != null) {
                        recentlyClosedTabsByWorkspace[effectiveWorkspaceId] = tabToSave
                    }
                    tabRepository.closeTab(tabId)
                    // A workspace switch may have taken the lock first: its tabs are shown now, and
                    // switching back to an empty workspace makes the Home tab then.
                    if (getCurrentState().activeWorkspaceId != effectiveWorkspaceId) return@withLock
                    val newTab = tabRepository.createTab(url = "", title = "", workspaceId = effectiveWorkspaceId)
                    tabRepository.setActiveTab(newTab.id)
                    webViewPool?.onTabActivated(newTab.id, false)
                    tabLoadingProgress[newTab.id] = 100
                    updateUiState {
                        it.copy(
                            tabs = listOf(newTab.copy(isActive = true)),
                            activeTabId = newTab.id,
                            currentUrl = "",
                            pageTitle = "",
                            isLoading = false,
                            loadingProgress = 0f,
                            activeThemeColor = null,
                        activeBottomThemeColor = null,
                            activeOverlay = if (it.activeOverlay == OverlayType.TAB_GRID) OverlayType.TAB_GRID else OverlayType.HOME,
                            recentlyClosedTab = tabToSave,
                            showUndoTabCloseSnackbar = tabToSave != null,
                            externalAppPrompt = null,
                        )
                    }
                }
            }
        } else {
            val nextActive =
                remainingTabs.find { it.id == (returnTo ?: window?.returnTabId) }
                    ?: if (closedIdx > 0) currentTabs[closedIdx - 1] else remainingTabs.first()

            activation.activateTabInternal(
                selected = nextActive,
                removedTabId = tabId,
                keepOverlayIfTabGrid = true,
                recentlyClosedTab = undoTab,
            )

            scope.launch(ioDispatcher) {
                SnapshotEngine.deleteTabSnapshot(tabId)
                FaviconManager.deleteTabFavicons(tabId)
                tabOperationMutex.withLock {
                    val tabToSave = undoTab ?: tabRepository.getTabById(tabId)?.takeUnless { it.isIncognito || isTraceless }
                    if (tabToSave != null) {
                        recentlyClosedTabsByWorkspace[effectiveWorkspaceId] = tabToSave
                    }
                    tabRepository.closeTab(tabId)
                    // A tab picked or a workspace switched to since then stays the active one.
                    if (getCurrentState().activeTabId == nextActive.id) tabRepository.setActiveTab(nextActive.id)
                }
            }
        }
    }

    fun undoCloseTab() {
        val activeWs = getCurrentState().activeWorkspaceId
        val tabToRestore = recentlyClosedTabsByWorkspace.remove(activeWs) ?: getCurrentState().recentlyClosedTab ?: return
        Log.d(TAG, "Undo close tab requested for ${tabToRestore.id}")
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                val created =
                    tabRepository.createTab(
                        url = tabToRestore.url,
                        title = tabToRestore.title,
                        isIncognito = tabToRestore.isIncognito,
                        workspaceId = tabToRestore.workspaceId,
                    )
                Log.d(TAG, "Restored closed tab as ${created.id} (url=${UrlForLog.redact(tabToRestore.url)})")
                WebViewStateStore.move(tabToRestore.id, created.id)
                tabToRestore.snapshotPath?.let { tabRepository.updateSnapshot(created.id, it) }
                tabToRestore.faviconUrl?.let { tabRepository.updateFavicon(created.id, it) }
                tabToRestore.themeColor?.let {
                    tabThemeColors[created.id] = it
                    tabRepository.updateThemeColor(created.id, it)
                }
                tabRepository.setActiveTab(created.id)

                val restoredTab =
                    created.copy(
                        isActive = true,
                        snapshotPath = tabToRestore.snapshotPath,
                        faviconUrl = tabToRestore.faviconUrl,
                        themeColor = tabToRestore.themeColor,
                        canGoBack = tabToRestore.canGoBack,
                        canGoForward = tabToRestore.canGoForward,
                    )


                val isHome = restoredTab.url.isEmpty() || restoredTab.url == "about:blank"
                val isWebLoading = !isHome && restoredTab.url.isNotEmpty()
                ctx.holdUntilFirstPaintIfRecreated(created.id, restoredTab.url)
                if (isWebLoading) {
                    tabLoadingProgress[created.id] = 15
                } else {
                    tabLoadingProgress[created.id] = 100
                }
                val themeColor = if (isHome) null else (tabThemeColors[created.id] ?: restoredTab.themeColor)

                updateUiState { state ->
                    state.copy(
                        tabs = state.tabsWithNewTab(restoredTab, fallbackTabs = emptyList()),
                        activeTabId = created.id,
                        currentUrl = restoredTab.url,
                        pageTitle = restoredTab.title,
                        canGoBack = restoredTab.canGoBack,
                        canGoForward = restoredTab.canGoForward,
                        isLoading = isWebLoading,
                        loadingProgress = if (isWebLoading) 0.15f else 0f,
                        activeThemeColor = themeColor,
                        recentlyClosedTab = null,
                        showUndoTabCloseSnackbar = false,
                        activeOverlay =
                            if (state.activeOverlay == OverlayType.TAB_GRID) {
                                OverlayType.TAB_GRID
                            } else if (isHome) {
                                OverlayType.HOME
                            } else {
                                OverlayType.NONE
                            },
                    )
                }

                if (restoredTab.url.isNotEmpty() && restoredTab.url != "about:blank") {
                    emitNavigation(NavigationCommand.LoadUrl(restoredTab.url))
                }
            }
        }
    }

    /** Closes the tabs of the active workspace, its incognito tabs included; others stay. */
    fun closeAllTabs() {
        val state = getCurrentState()
        val workspaceId = state.activeWorkspaceId
        Log.d(TAG, "Closing all tabs of workspace $workspaceId")
        val knownTabs = (state.tabs + state.allTabs).distinctBy { it.id }
        val closedTabs = knownTabs.filter { it.workspaceId == workspaceId }
        val closedTabIds = closedTabs.mapTo(HashSet()) { it.id }
        val endsIncognito =
            closedTabs.any { it.isIncognito } && knownTabs.none { it.isIncognito && it.id !in closedTabIds }
        // A popup still waiting for its tab was opened by a page that is closing now.
        val pendingPopupIds =
            webViewPool?.loadedTabIds?.value.orEmpty().filter { WindowTransportHandler.isPopupPending(it) }
        // The last incognito tabs clear the session's HTTP cache through a WebView, as in closeTab.
        if (endsIncognito) {
            closedTabs.filter { it.isIncognito }
                .firstNotNullOfOrNull { webViewPool?.getWebView(it.id) }
                ?.clearCache(true)
        }
        (closedTabIds + pendingPopupIds).forEach { tabId ->
            forgetTabCaches(tabId)
            webViewPool?.removeWebView(tabId, keepState = false)
            WindowTransportHandler.releasePopup(tabId)
            ctx.forgetTabSafetyState(tabId)
            WebViewStateStore.delete(tabId)
        }
        // Failures kept for popups that have no tab yet go with their openers.
        ctx.unpublishedCertificateErrors.clear()
        if (endsIncognito) IncognitoProfile.endSession()
        updateUiState { it.copy(externalAppTabIds = it.externalAppTabIds - closedTabIds) }
        closedTabs.mapNotNull { it.folderId }.distinct().forEach { folderId ->
            ctx.checkAndPruneEmptyFolder(folderId, remainingTabs = emptyList())
        }
        scope.launch(ioDispatcher) {
            closedTabIds.forEach { tabId ->
                SnapshotEngine.deleteTabSnapshot(tabId)
                FaviconManager.deleteTabFavicons(tabId)
            }
            tabOperationMutex.withLock {
                tabRepository.deleteTabsInWorkspace(workspaceId)
                val newTab = tabRepository.createTab(url = "", title = "", workspaceId = workspaceId)
                // A workspace switch may have taken the lock first. setActiveTab deactivates the
                // tabs of every workspace, so the new tab is then neither activated nor shown.
                if (getCurrentState().activeWorkspaceId != workspaceId) return@withLock
                tabRepository.setActiveTab(newTab.id)
                webViewPool?.onTabActivated(newTab.id, false)
                tabLoadingProgress[newTab.id] = 100
                updateUiState {
                    it.copy(
                        tabs = listOf(newTab.copy(isActive = true)),
                        activeTabId = newTab.id,
                        currentUrl = "",
                        pageTitle = "",
                        isLoading = false,
                        loadingProgress = 0f,
                        activeThemeColor = null,
                        activeBottomThemeColor = null,
                        externalAppPrompt = null,
                        activeOverlay = if (it.activeOverlay == OverlayType.TAB_GRID) OverlayType.TAB_GRID else OverlayType.HOME,
                    )
                }
            }
        }
    }

    fun clearRecentlyClosedTab(workspaceId: String = getCurrentState().activeWorkspaceId) {
        recentlyClosedTabsByWorkspace.remove(workspaceId)
        updateUiState { state ->
            if (state.activeWorkspaceId == workspaceId) {
                state.copy(recentlyClosedTab = null, showUndoTabCloseSnackbar = false)
            } else {
                state
            }
        }
    }
}
