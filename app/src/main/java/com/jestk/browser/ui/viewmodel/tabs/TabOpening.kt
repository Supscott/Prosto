package com.jestk.browser.ui.viewmodel.tabs

import android.util.Log
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.SimpleWindow
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.IncognitoProfile
import com.jestk.browser.engine.SiteSnapshots
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.util.UrlForLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "TabCoordinator"

internal class TabOpening(
    private val ctx: TabCoordinatorContext,
    private val activation: TabActivation,
    private val pageEvents: PageEvents,
) {
    private val tabRepository = ctx.tabRepository
    private val webViewPool = ctx.webViewPool
    private val tabOperationMutex = ctx.tabOperationMutex
    private val getCurrentState = ctx.getCurrentState
    private val updateUiState = ctx.updateUiState
    private val emitNavigation = ctx.emitNavigation
    private val scope = ctx.scope
    private val ioDispatcher = ctx.ioDispatcher
    private val tabLoadingProgress = ctx.tabLoadingProgress
    private val dismissedExternalAppDomains = ctx.dismissedExternalAppDomains
    private val pendingExternalAppPrompts = ctx.pendingExternalAppPrompts
    private val timedOutExternalAppDomains = ctx.timedOutExternalAppDomains
    private val certificateErrors = CertificateErrors(ctx)

    fun openNewTabForSearch(onSearchOpened: () -> Unit) {
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                ctx.restoreLastWorkspace()
                val activeWorkspaceId = getCurrentState().activeWorkspaceId
                val created = tabRepository.createTab(url = "", title = "", workspaceId = activeWorkspaceId)
                Log.d(TAG, "Created search tab ${created.id}")
                tabRepository.setActiveTab(created.id)
                webViewPool?.onTabActivated(created.id, false)
                val fallbackTabs = loadFallbackTabs(created.id, activeWorkspaceId)
                tabLoadingProgress[created.id] = 100
                updateUiState {
                    it.copy(
                        tabs = it.tabsWithNewTab(created.copy(isActive = true), fallbackTabs),
                        activeTabId = created.id,
                        currentUrl = "",
                        pageTitle = "",
                        isLoading = false,
                        loadingProgress = 0f,
                        activeThemeColor = null,
                        activeBottomThemeColor = null,
                        activeOverlay = OverlayType.SEARCH,
                        searchQuery = "",
                        isSearchHistoryExpanded = false,
                        canGoBack = false,
                        canGoForward = false,
                    )
                }
                onSearchOpened()
            }
        }
    }

    /** Tabs to show when the UI has none yet (cold start); empty otherwise. */
    private suspend fun loadFallbackTabs(excludeId: String, workspaceId: String): List<Tab> =
        if (getCurrentState().tabs.isEmpty()) {
            tabRepository.getInitialTabs().filter { it.id != excludeId && it.workspaceId == workspaceId }
        } else {
            emptyList()
        }

    suspend fun activateNewTabState(
        created: Tab,
        url: String,
        pageTitle: String,
        cachedFavicon: String?,
        isWebLoading: Boolean,
        isHome: Boolean,
        simpleWindows: (BrowserUiState) -> Map<String, SimpleWindow> = { emptyMap() },
        publishIf: (() -> Boolean)? = null,
    ): Boolean {
        tabRepository.setActiveTab(created.id)
        dismissedExternalAppDomains.remove(created.id)
        pendingExternalAppPrompts.remove(created.id)
        timedOutExternalAppDomains.remove(created.id)
        if (cachedFavicon != null) {
            tabRepository.updateFavicon(created.id, cachedFavicon)
        }
        val fallbackTabs = loadFallbackTabs(created.id, getCurrentState().activeWorkspaceId)
        fun publish() {
            webViewPool?.onTabActivated(created.id, false)
            publishActiveTab(created, url, pageTitle, cachedFavicon, isWebLoading, isHome, fallbackTabs, simpleWindows)
        }
        if (publishIf == null) {
            publish()
            return true
        }
        // On the main thread, where the WebViews close: nothing can happen between check and publish.
        return withContext(Dispatchers.Main.immediate) { publishIf().also { if (it) publish() } }
    }

    /** The opener of popup [tabId] while the popup has no page of its own yet. */
    fun openerOfUnloadedPopup(tabId: String): String? {
        val opener = ctx.popupOpeners[tabId] ?: return null
        val page = webViewPool?.getWebView(tabId)?.copyBackForwardList()?.currentItem?.url
        return opener.takeIf { page == null || page == "about:blank" }
    }

    /**
     * Makes a Home tab active in the UI state before this call returns, so the next frame already
     * shows it; the database write follows on the IO dispatcher. Returns the id of the active tab.
     */
    fun openHomeTabNow(): String {
        val state = getCurrentState()
        val existing = state.tabs.firstOrNull { it.isHomeTab && !it.isIncognito && it.workspaceId == state.activeWorkspaceId }
        val tab =
            existing ?: Tab(
                id = UUID.randomUUID().toString(),
                url = "",
                title = "",
                lastActiveTimestamp = System.currentTimeMillis(),
                position = (state.tabs.maxOfOrNull { it.position } ?: -1) + 1,
                workspaceId = state.activeWorkspaceId,
            )
        webViewPool?.onTabActivated(tab.id, false)
        publishActiveTab(tab, "", "", null, isWebLoading = false, isHome = true, fallbackTabs = emptyList())
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                if (existing == null) {
                    tabRepository.createTab(url = "", title = "", id = tab.id, workspaceId = tab.workspaceId)
                }
                tabRepository.setActiveTab(tab.id)
            }
        }
        return tab.id
    }

    private fun publishActiveTab(
        created: Tab,
        url: String,
        pageTitle: String,
        cachedFavicon: String?,
        isWebLoading: Boolean,
        isHome: Boolean,
        fallbackTabs: List<Tab>,
        simpleWindows: (BrowserUiState) -> Map<String, SimpleWindow> = { emptyMap() },
    ) {
        tabLoadingProgress[created.id] = if (isWebLoading) 15 else 100
        val awaitingTabId = ctx.holdUntilFirstPaintIfRecreated(created.id, url)
        updateUiState {
            it.copy(
                tabs = it.tabsWithNewTab(created.copy(isActive = true, faviconUrl = cachedFavicon), fallbackTabs),
                activeTabId = created.id,
                awaitingFirstPaintTabIds = it.awaitingFirstPaintTabIds + setOfNotNull(awaitingTabId),
                currentUrl = url,
                pageTitle = pageTitle,
                isLoading = isWebLoading,
                loadingProgress = if (isWebLoading) 0.15f else 0f,
                activeThemeColor = null,
                activeBottomThemeColor = null,
                isMenuExpanded = false,
                isSearchEngineSwitcherEditExpanded = false,
                externalAppPrompt = null,
                activeScreen = ScreenType.NONE,
                activeOverlay = if (isHome) OverlayType.HOME else OverlayType.NONE,
                linkContextMenuUrl = null,
                selectedImageUrl = null,
                isBottomBarVisible = true,
                simpleWindows = simpleWindows(it),
                isSimpleWindowOpening = false,
            )
        }
    }

    /**
     * Opens [url] in a new active tab. [isIncognito] null means a link opened from an incognito
     * tab stays incognito; an empty URL (the "+" button) and external-app links are regular.
     * With [simpleWindow] the tab has no dock, and [onOpened] runs on the main thread once it is on screen.
     */
    fun openNewTab(
        url: String,
        openedByExternalApp: Boolean = false,
        isIncognito: Boolean? = null,
        simpleWindow: SimpleWindow? = null,
        onOpened: () -> Unit = {},
    ) {
        // "New tab" from a shortcut's window means a tab of the browser.
        if (ctx.isSiteWindow && simpleWindow == null && url.isNotEmpty()) {
            emitNavigation(NavigationCommand.OpenInBrowser(url))
            return
        }
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                ctx.restoreLastWorkspace()
                val isHome = url.isEmpty() || url == "about:blank"
                val title = ""
                val incognito = isIncognito
                    ?: (!isHome && !openedByExternalApp && getCurrentState().activeTab?.isIncognito == true)
                val cachedFavicon = if (!isHome) FaviconManager.getCachedFaviconForUrl(url) else null
                val activeWorkspaceId = getCurrentState().activeWorkspaceId
                val created =
                    tabRepository.createTab(
                        url = url,
                        title = title,
                        isIncognito = incognito,
                        workspaceId = activeWorkspaceId,
                        // Back closes the tab of another app's link, so it never takes one already open at this address.
                        reuseExisting = !openedByExternalApp,
                    )
                Log.d(TAG, "Created tab ${created.id} for ${UrlForLog.redact(url)}")
                val isWebLoading = !isHome && url.isNotEmpty()
                // A shortcut shows what it showed last time until the page is painted.
                val shown = simpleWindow?.takeIf { it.ownSite != null }?.let { withSitePicture(created, it.url) } ?: created
                activateNewTabState(shown, url, title, cachedFavicon, isWebLoading, isHome, { state ->
                    // The windows before it stay listed until [onOpened] closes them, so that they leave no undo.
                    simpleWindow?.let {
                        val returnTabId = state.simpleWindow?.returnTabId ?: state.activeTabId
                        state.simpleWindows + (created.id to it.copy(returnTabId = returnTabId))
                    } ?: emptyMap()
                })
                scope.launch { onOpened() }
                if (openedByExternalApp) {
                    updateUiState { it.copy(externalAppTabIds = it.externalAppTabIds + created.id) }
                }
                if (url.isNotEmpty() && url != "about:blank") {
                    emitNavigation(NavigationCommand.LoadUrl(url))
                }
            }
        }
    }

    private suspend fun withSitePicture(tab: Tab, url: String): Tab {
        val picture = SiteSnapshots.path(url, tab.workspaceId) ?: return tab
        val topColor = SiteSnapshots.topColor(url, tab.workspaceId)
        tabRepository.updateSnapshot(tab.id, picture)
        tabRepository.updateThemeColor(tab.id, topColor)
        return tab.copy(snapshotPath = picture, themeColor = topColor)
    }

    fun openPopupTab(tabId: String, openerTabId: String? = null) {
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                // The page can close its popup (window.close()) before this runs: there is no tab to make.
                if (webViewPool?.getWebView(tabId) == null) return@withLock
                val activeWorkspaceId = getCurrentState().activeWorkspaceId
                // The popup WebView already exists; its profile says whether the opener was incognito.
                val incognito = IncognitoProfile.isIncognito(webViewPool?.getProfileForTab(tabId))
                val created = tabRepository.createTab(url = "", title = "", isIncognito = incognito, id = tabId, workspaceId = activeWorkspaceId)
                Log.d(TAG, "Created popup tab ${created.id}")
                // A popup of a window without a dock has none either, and closes back to its opener.
                val windows = { state: BrowserUiState ->
                    openerTabId?.let { opener ->
                        state.simpleWindows[opener]?.let { state.simpleWindows + (created.id to it.copy(url = "", returnTabId = opener)) }
                    } ?: emptyMap()
                }
                val published = activateNewTabState(created, "", "", null, isWebLoading = true, isHome = false, windows) {
                    webViewPool?.getWebView(tabId) != null
                }
                if (!published) {
                    // Closed while the tab was being made.
                    tabRepository.deleteTab(created.id)
                    getCurrentState().activeTabId?.let { tabRepository.setActiveTab(it) }
                    return@withLock
                }
                openerTabId?.let { ctx.popupOpeners[created.id] = it }
                // On the main thread, so it cannot interleave with the WebView callbacks of the page.
                scope.launch {
                    certificateErrors.showAfterPublish(tabId)
                    ctx.showPopupPageAfterPublish(tabId, pageEvents)
                }
            }
        }.invokeOnCompletion {
            // Published or failed. On the main thread, where the pool drops the WebViews of unlisted tabs.
            scope.launch { WindowTransportHandler.releasePopup(tabId) }
        }
    }

    /** Adds an inactive tab right after the active one (or after its folder) and saves that order. */
    fun openTabInBackground(url: String) {
        if (ctx.isSiteWindow) {
            emitNavigation(NavigationCommand.OpenInBrowser(url, inBackground = true))
            return
        }
        scope.launch(ioDispatcher) {
            tabOperationMutex.withLock {
                ctx.restoreLastWorkspace()
                val title = ""
                val cachedFavicon = if (url.isNotEmpty() && url != "about:blank") {
                    FaviconManager.getCachedFaviconForUrl(url)
                } else null
                val activeWorkspaceId = getCurrentState().activeWorkspaceId
                val anchorTabId = getCurrentState().activeTabId
                val incognito = getCurrentState().activeTab?.isIncognito == true
                val created = tabRepository.createTab(
                    url = url,
                    title = title,
                    isIncognito = incognito,
                    workspaceId = activeWorkspaceId,
                    reuseExisting = false,
                )
                Log.d(TAG, "Created background tab ${created.id} for ${UrlForLog.redact(url)}")
                if (cachedFavicon != null) {
                    tabRepository.updateFavicon(created.id, cachedFavicon)
                }
                val fallbackTabs = loadFallbackTabs(created.id, activeWorkspaceId)
                val newTab = created.copy(isActive = false, faviconUrl = cachedFavicon)
                if (anchorTabId != null) {
                    tabRepository.reorderTabs(getCurrentState().tabsWithBackgroundTab(newTab, anchorTabId, fallbackTabs))
                }
                updateUiState {
                    it.copy(
                        tabs = it.tabsWithBackgroundTab(newTab, anchorTabId, fallbackTabs),
                        backgroundOpenedTabId = newTab.id,
                        linkContextMenuUrl = null,
                        selectedImageUrl = null,
                    )
                }
            }
        }
    }
}

/**
 * The tab list with [newTab] added, built from the state being updated so that concurrent
 * title/favicon/DB updates are not overwritten. An active [newTab] deactivates the others.
 */
internal fun BrowserUiState.tabsWithNewTab(newTab: Tab, fallbackTabs: List<Tab>): List<Tab> {
    val base = (tabs.ifEmpty { fallbackTabs }).filter { it.id != newTab.id }
    val others = if (newTab.isActive) base.map { it.copy(isActive = false) } else base
    return (others + newTab).distinctBy { it.id }
}

/**
 * [tabsWithNewTab] for a background open: [newTab] goes right after the tab [anchorTabId], or after the whole
 * folder that tab is in. The folder's members are first pulled together at its first one, where the dock
 * already draws them. Without the anchor [newTab] is appended.
 */
internal fun BrowserUiState.tabsWithBackgroundTab(
    newTab: Tab,
    anchorTabId: String?,
    fallbackTabs: List<Tab>,
): List<Tab> {
    val appended = tabsWithNewTab(newTab, fallbackTabs)
    val others = appended.filter { it.id != newTab.id }
    val anchor = others.find { it.id == anchorTabId } ?: return appended
    val block = anchor.folderId?.let { folderId -> others.filter { it.folderId == folderId } } ?: listOf(anchor)
    val blockIds = block.mapTo(HashSet()) { it.id }
    val start = others.indexOfFirst { it.id in blockIds }
    return others.take(start) + block + newTab + others.drop(start).filter { it.id !in blockIds }
}
