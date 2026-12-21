package com.jestk.browser.ui.viewmodel.tabs

import android.util.Log
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.JestkWebViewClient
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.PageUnderneath
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.engine.adblock.BlockPage
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.ui.viewmodel.isInOtherWorkspace
import com.jestk.browser.ui.viewmodel.isSameDomain
import com.jestk.browser.ui.viewmodel.openTab
import com.jestk.browser.util.UrlForLog
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val TAG = "TabCoordinator"

/** Chromium reports this much as a load starts, before the server has answered. */
private const val INITIAL_PROGRESS = 10

internal class PageEvents(
    private val ctx: TabCoordinatorContext,
) {
    private val tabRepository = ctx.tabRepository
    private val visits = PageVisits(
        historyRepository = ctx.historyRepository,
        frequentSites = ctx.frequentSitesRepository,
        searchEngines = { ctx.getCurrentState().searchEngines },
    )
    private val webViewPool = ctx.webViewPool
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
    val certificateErrors = CertificateErrors(ctx)
    val rendererCrashes = RendererCrashes(ctx)

    /** Per tab, the URL its page reported last. A tab of another workspace has it in no state. */
    private val reportedUrls = mutableMapOf<String, String>()

    /** Per tab, the URL that is showing an error page instead of the page. */
    private val failedUrls = mutableMapOf<String, String>()

    /** The address of the active tab was typed without a scheme and now loads as [url]. */
    fun expectHttpsUpgrade(url: String) {
        getCurrentState().activeTabId?.let { ctx.httpsUpgrades.expect(it, url) }
    }

    fun dropHttpsUpgrade(tabId: String?) {
        tabId?.let(ctx.httpsUpgrades::drop)
    }

    fun dropHttpsUpgradeFor(command: NavigationCommand, activeTabId: String?) =
        ctx.httpsUpgrades.dropFor(command, activeTabId)

    fun handlePageCommitted(tabId: String, url: String) = ctx.httpsUpgrades.dropShown(tabId, url)

    /** Returns the http address to load instead in the active tab, see [HttpsUpgrades]. */
    fun handleLoadFailure(tabId: String, failedUrl: String?, errorCode: Int? = null): String? {
        if (failedUrl == null) {
            failedUrls.remove(tabId)
        } else {
            failedUrls[tabId] = failedUrl
            endAwaitingResponse(tabId)
            // The error page must be seen, and it may report no frame of its own.
            ctx.endFirstPaintHold(tabId)
            val retryUrl = ctx.httpsUpgrades.takeHttpRetry(tabId, failedUrl, errorCode) ?: return null
            return ctx.offerHttpRetry(tabId, failedUrl, retryUrl)
        }
        return null
    }

    fun takeDueHttpRetry(): String? = ctx.httpsUpgrades.takeDue(getCurrentState())

    private fun endAwaitingResponse(tabId: String) {
        if (tabId !in getCurrentState().awaitingResponseTabIds) return
        updateUiState { it.copy(awaitingResponseTabIds = it.awaitingResponseTabIds - tabId) }
    }

    /** An error page is not a visit, and coming back from it to the last page counts that again. */
    private fun isFailedLoad(tabId: String, url: String): Boolean {
        val isFailed = failedUrls[tabId]?.substringBefore('#') == url.substringBefore('#')
        if (isFailed) visits.forget(tabId)
        return isFailed
    }

    fun navigateToUrl(finalUrl: String, matchedShortcutEngine: SearchEngine? = null) {
        val activeId = getCurrentState().activeTabId ?: run {
            Log.w(TAG, "Navigation to ${UrlForLog.redact(finalUrl)} ignored: no active tab")
            return
        }
        Log.d(TAG, "Navigating tab $activeId to ${UrlForLog.redact(finalUrl)} (engine=${matchedShortcutEngine?.id ?: "default"})")
        webViewPool?.onTabActivated(activeId, false)
        certificateErrors.clear(activeId)
        rendererCrashes.forget(activeId)
        ctx.httpsUpgrades.drop(activeId)
        visits.markTyped(activeId)
        if (finalUrl.isEmpty()) {
            resetToHome(activeId)
            updateUiState { it.copy(isMenuExpanded = false, isSearchEngineSwitcherEditExpanded = false) }
            return
        }

        val currentTab = getCurrentState().tabs.find { it.id == activeId }
        val sameDomain = currentTab != null && isSameDomain(currentTab.url, finalUrl)
        if (!sameDomain) {
            FaviconManager.deleteTabFavicons(activeId)
        }
        val cachedFavicon = if (!sameDomain || currentTab?.faviconUrl == null) {
            FaviconManager.getCachedFaviconForUrl(finalUrl)
        } else null
        val newFavicon = if (sameDomain && currentTab?.faviconUrl != null) {
            currentTab.faviconUrl
        } else {
            cachedFavicon
        }
        // Like Chrome's NTP: Home stays on screen until the page paints its first frame.
        val startsFromHome = currentTab == null || currentTab.isHomeTab
        if (startsFromHome) webViewPool?.markAwaitingFirstPaint(activeId)
        // A hold the tab already has lasts until its page paints, whatever is typed meanwhile.
        val holdsHome = startsFromHome || getCurrentState().let {
            activeId in it.homeHoldTabIds && activeId in it.awaitingFirstPaintTabIds
        }
        // A second address typed before the first one answered is still waiting; a non-web one never is.
        val awaitsResponse = JestkWebViewClient.isWebUrl(finalUrl) &&
            (startsFromHome || activeId in getCurrentState().awaitingResponseTabIds)

        tabLoadingProgress[activeId] = INITIAL_PROGRESS
        updateUiState {
            val updatedTabs =
                it.tabs.map { tab ->
                    if (tab.id == activeId) tab.copy(url = finalUrl, title = finalUrl, faviconUrl = newFavicon) else tab
                }
            it.copy(
                tabs = updatedTabs,
                currentUrl = finalUrl,
                pageTitle = finalUrl,
                settings = if (matchedShortcutEngine != null) it.settings.copy(searchEngine = matchedShortcutEngine) else it.settings,
                isLoading = true,
                loadingProgress = 0.1f,
                awaitingFirstPaintTabIds = if (startsFromHome) it.awaitingFirstPaintTabIds + activeId else it.awaitingFirstPaintTabIds,
                homeHoldTabIds = if (holdsHome) it.homeHoldTabIds + activeId else it.homeHoldTabIds - activeId,
                awaitingResponseTabIds = if (awaitsResponse) it.awaitingResponseTabIds + activeId else it.awaitingResponseTabIds - activeId,
                activeThemeColor = tabThemeColors[activeId] ?: it.tabs.find { tab -> tab.id == activeId }?.themeColor,
                isVideoPlaying = false,
                isMenuExpanded = false,
                isSearchEngineSwitcherEditExpanded = false,
                activeOverlay = OverlayType.NONE,
            )
        }
        scope.launch(ioDispatcher) {
            tabRepository.updateTabDetails(activeId, finalUrl, finalUrl, canGoBack = false, canGoForward = false)
            if (newFavicon != currentTab?.faviconUrl) {
                tabRepository.updateFavicon(activeId, newFavicon)
            }
        }
        emitNavigation(NavigationCommand.LoadUrl(finalUrl))
    }

    /**
     * The address typed on Home is a download: Home stays and [tabId] is a Home tab again. False,
     * with nothing changed, when the tab holds no Home.
     */
    fun resetHomeForDownload(tabId: String): Boolean {
        if (tabId !in getCurrentState().homeHoldTabIds) return false
        handleStopLoading(tabId)
        updateUiState {
            val reset =
                it.copy(
                    tabs = it.tabs.map { tab ->
                        if (tab.id != tabId) return@map tab
                        tab.copy(url = "", title = "", faviconUrl = null, themeColor = null, bottomThemeColor = null)
                    },
                )
            if (it.activeTabId != tabId) return@updateUiState reset
            reset.copy(
                currentUrl = "",
                pageTitle = "",
                loadingProgress = 0f,
                activeThemeColor = null,
                activeBottomThemeColor = null,
                // An overlay opened while waiting stays open.
                activeOverlay = if (it.activeOverlay == OverlayType.NONE) OverlayType.HOME else it.activeOverlay,
            )
        }
        clearStoredAddress(tabId)
        return true
    }

    /**
     * Back at the start of the only tab's history: the load ends and the tab is a Home tab again,
     * whose next address opens in a fresh WebView with no history.
     */
    fun resetToHome(tabId: String) {
        certificateErrors.clear(tabId)
        rendererCrashes.forget(tabId)
        visits.reset(tabId)
        reportedUrls.remove(tabId)
        failedUrls.remove(tabId)
        // The command is collected later; what the old WebView reports until then must not count.
        (webViewPool?.getWebView(tabId) as? NestedWebView)?.isDropped = true
        ctx.endTabLoad(tabId)
        updateUiState {
            val reset = it.copy(
                tabs = it.tabs.map { tab ->
                    if (tab.id != tabId) return@map tab
                    tab.copy(
                        url = "",
                        title = "",
                        faviconUrl = null,
                        canGoBack = false,
                        canGoForward = false,
                        themeColor = null,
                        bottomThemeColor = null,
                    )
                },
            )
            // The fields below describe the page on screen, which a background tab is not.
            if (it.activeTabId != tabId) return@updateUiState reset
            reset.copy(
                currentUrl = "",
                pageTitle = "",
                canGoBack = false,
                canGoForward = false,
                isVideoPlaying = false,
                activeThemeColor = null,
                activeBottomThemeColor = null,
                activeOverlay = OverlayType.HOME,
            )
        }
        clearStoredAddress(tabId)
        emitNavigation(NavigationCommand.DropWebView(tabId))
    }

    /** An app link took [tabId] nowhere: it shows the [page] its WebView still holds, or Home. */
    fun handleAppLinkCancelled(tabId: String, page: PageUnderneath?) {
        handleStopLoading(tabId)
        if (page == null) {
            if (!resetHomeForDownload(tabId)) resetToHome(tabId)
            return
        }
        val tab = getCurrentState().tabs.find { it.id == tabId } ?: return
        // A typed address is both the URL and the title until its page answers.
        if (tab.url == page.url || tab.url != tab.title) return
        val title = page.title.ifEmpty { page.url }
        updateUiState {
            val tabs = it.tabs.map { t -> if (t.id == tabId) t.copy(url = page.url, title = title) else t }
            if (it.activeTabId == tabId) it.copy(tabs = tabs, currentUrl = page.url, pageTitle = title) else it.copy(tabs = tabs)
        }
        scope.launch(ioDispatcher) {
            tabRepository.updateTabDetails(tabId, page.url, title, tab.canGoBack, tab.canGoForward)
        }
    }

    private fun clearStoredAddress(tabId: String) {
        tabThemeColors.remove(tabId)
        ctx.tabBottomThemeColors.remove(tabId)
        scope.launch(ioDispatcher) {
            // The colour goes first: the tab list emitted by a later write must not carry it.
            tabRepository.updateThemeColor(tabId, null)
            tabRepository.updateTabDetails(tabId, "", "", canGoBack = false, canGoForward = false)
            tabRepository.updateFavicon(tabId, null)
        }
    }

    fun handlePageStarted(tabId: String, url: String) {
        if (url.isEmpty() || url == "about:blank") return
        ctx.httpsUpgrades.noteStarted(tabId, url)
        endAwaitingResponse(tabId)
        // A new document has removed the certificate error screen by now (OnDocumentStarted), so
        // under it this is the covered page rewriting its history: the tab keeps the failed address.
        if (certificateErrors.holdUrl(tabId, url)) return
        Log.d(TAG, "Page started in tab $tabId: ${UrlForLog.redact(url)}")
        // A new navigation supersedes any offer queued for a previous page of this tab.
        pendingExternalAppPrompts.remove(tabId)
        tabLoadingProgress[tabId] = 15
        val currentTab = tabWithReportedUrl(tabId)
        reportedUrls[tabId] = url
        val sameDomain = currentTab != null && isSameDomain(currentTab.url, url)
        if (!sameDomain) {
            FaviconManager.deleteTabFavicons(tabId)
        }
        val cachedFavicon = if (!sameDomain || currentTab?.faviconUrl == null) {
            FaviconManager.getCachedFaviconForUrl(url)
        } else null
        val newFavicon = if (sameDomain && currentTab?.faviconUrl != null) {
            currentTab.faviconUrl
        } else {
            cachedFavicon
        }

        val shouldResetTitle = currentTab != null && currentTab.url != url && !sameDomain
        val newTitle = if (shouldResetTitle) "" else null

        if (!sameDomain) {
            dismissedExternalAppDomains[tabId]?.clear()
            timedOutExternalAppDomains[tabId]?.clear()
        }

        updateUiState { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        title = newTitle ?: tab.title,
                        faviconUrl = newFavicon
                    )
                } else tab
            }
            if (state.activeTabId == tabId) {
                val isPromptForCurrentNavigation = state.externalAppPrompt?.let { prompt ->
                    isSameDomain(prompt.domain, url) ||
                        isSameDomain(prompt.intentUri, url) ||
                        com.jestk.browser.engine.ExternalAppResolver.areDomainAliases(
                            prompt.domain,
                            com.jestk.browser.engine.ExternalAppResolver.extractDomain(url)
                        )
                } ?: false

                state.copy(
                    tabs = updatedTabs,
                    currentUrl = url,
                    pageTitle = if (shouldResetTitle) "" else state.pageTitle,
                    isLoading = true,
                    loadingProgress = 0.15f,
                    isBottomBarVisible = true,
                    externalAppPrompt = if (sameDomain || isPromptForCurrentNavigation) state.externalAppPrompt else null,
                )
            } else {
                state.copy(tabs = updatedTabs)
            }
        }
        // A tab of another workspace is not in `state.tabs`: only the repository can hold its new address.
        val isOnlyStored = currentTab != null && currentTab.url != url && getCurrentState().isInOtherWorkspace(tabId)
        if (shouldResetTitle || isOnlyStored) {
            scope.launch(ioDispatcher) {
                tabRepository.updateTabDetails(
                    id = tabId,
                    url = url,
                    title = newTitle ?: currentTab?.title.orEmpty(),
                    canGoBack = currentTab?.canGoBack ?: false,
                    canGoForward = currentTab?.canGoForward ?: false
                )
            }
        }
        if (newFavicon != currentTab?.faviconUrl) {
            scope.launch(ioDispatcher) {
                tabRepository.updateFavicon(tabId, newFavicon)
            }
        }
    }

    /** The open tab; `allTabs` follows the database, so another workspace's tab gets its address from the page. */
    private fun tabWithReportedUrl(tabId: String): Tab? {
        val tab = getCurrentState().openTab(tabId) ?: return null
        return tab.copy(url = reportedUrlElsewhere(tabId) ?: tab.url)
    }

    private fun reportedUrlElsewhere(tabId: String): String? =
        reportedUrls[tabId]?.takeIf { getCurrentState().isInOtherWorkspace(tabId) }

    fun handlePageFinished(tabId: String, url: String, title: String) {
        // Under the certificate error screen only a late finish of the page underneath can arrive.
        if (url.isEmpty() || url == "about:blank" || certificateErrors.isShown(tabId)) return
        Log.d(TAG, "Page finished in tab $tabId: ${UrlForLog.redact(url)}")
        endAwaitingResponse(tabId)
        ctx.httpsUpgrades.dropShown(tabId, url)
        tabLoadingProgress[tabId] = 100
        reportedUrls[tabId] = url
        // A `$document` block page is shown but is not a visit: no history, no recent tab.
        val isBlockPage = BlockPage.isBlockPageTitle(title)
        val displayTitle = BlockPage.displayTitle(title).ifEmpty { url }
        updateUiState { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) tab.copy(url = url, title = displayTitle) else tab
            }
            if (state.activeTabId == tabId) {
                state.copy(
                    tabs = updatedTabs,
                    currentUrl = url,
                    pageTitle = displayTitle,
                    isLoading = false,
                    loadingProgress = 1.0f,
                )
            } else {
                state.copy(tabs = updatedTabs)
            }
        }
        // A popup can finish before its tab exists, when nothing says yet whether it is incognito.
        // Nothing is claimed then: publishing the tab reports the finished page again.
        val isUnpublishedPopup =
            WindowTransportHandler.isPopupPending(tabId) && getCurrentState().tabs.none { it.id == tabId }
        val isVisit = !isUnpublishedPopup && !isBlockPage && !isFailedLoad(tabId, url)
        val isNewVisit = isVisit && visits.claim(tabId, url)
        val visitedDomain = if (isNewVisit) visits.claimDomain(tabId, url) else null
        scope.launch(ioDispatcher) {
            val tab = tabRepository.getTabById(tabId)
            tabRepository.updateTabDetails(
                id = tabId,
                url = url,
                title = displayTitle,
                canGoBack = tab?.canGoBack ?: getCurrentState().canGoBack,
                canGoForward = tab?.canGoForward ?: false,
            )
            if (isVisit) visits.persist(tab, url, displayTitle, isNewVisit, visitedDomain)
        }
    }

    fun handleTitleReceived(tabId: String, title: String) {
        val isBlockPage = BlockPage.isBlockPageTitle(title)
        val trimmedTitle = BlockPage.displayTitle(title).trim()
        if (trimmedTitle.isEmpty() || trimmedTitle.equals("about:blank", ignoreCase = true)) return
        if (certificateErrors.holdTitle(tabId, title)) return
        val effectiveUrl = tabWithReportedUrl(tabId)?.url.orEmpty()
        if (effectiveUrl.isEmpty() || effectiveUrl == "about:blank") return

        updateUiState { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) tab.copy(title = trimmedTitle) else tab
            }
            if (state.activeTabId == tabId) {
                state.copy(
                    tabs = updatedTabs,
                    pageTitle = trimmedTitle,
                )
            } else {
                state.copy(tabs = updatedTabs)
            }
        }

        // A title for a page that has no visit yet (a same-document navigation never reports
        // onPageFinished) records it; later titles for the same page only rename that visit.
        val isVisit = !isBlockPage && !isFailedLoad(tabId, effectiveUrl)
        val isNewVisit = isVisit && visits.claim(tabId, effectiveUrl)
        val visitedDomain = if (isNewVisit) visits.claimDomain(tabId, effectiveUrl) else null
        scope.launch(ioDispatcher) {
            val tab = tabRepository.getTabById(tabId)
            tabRepository.updateTabDetails(
                id = tabId,
                url = effectiveUrl,
                title = trimmedTitle,
                canGoBack = tab?.canGoBack ?: (if (getCurrentState().activeTabId == tabId) getCurrentState().canGoBack else false),
                canGoForward = tab?.canGoForward ?: false,
            )
            if (isVisit) visits.persist(tab, effectiveUrl, trimmedTitle, isNewVisit, visitedDomain)
        }
    }

    fun handleProgressChanged(tabId: String, progress: Int) {
        tabLoadingProgress[tabId] = progress
        if (progress > INITIAL_PROGRESS) endAwaitingResponse(tabId)
        if (getCurrentState().activeTabId == tabId) {
            updateUiState {
                it.copy(
                    loadingProgress = (progress / 100f).coerceIn(0f, 1f),
                    isLoading = progress < 100,
                )
            }
        }
    }

    fun handleStopLoading(tabId: String? = null) {
        val targetId = tabId ?: getCurrentState().activeTabId ?: return
        tabLoadingProgress[targetId] = 100
        ctx.httpsUpgrades.drop(targetId)
        endAwaitingResponse(targetId)
        // A load stopped before it commits reports nothing more.
        ctx.endFirstPaintHold(targetId)
        if (getCurrentState().activeTabId == targetId) {
            updateUiState { it.copy(isLoading = false) }
        }
    }

    fun handleNavState(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
        if (getCurrentState().activeTabId == tabId) {
            updateUiState { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
        }
        // The same navigation may still be storing its address.
        val reportedUrl = reportedUrlElsewhere(tabId)
        scope.launch(ioDispatcher) {
            val tab = tabRepository.getTabById(tabId)
            if (tab != null) {
                tabRepository.updateTabDetails(
                    id = tabId,
                    url = reportedUrl ?: tab.url,
                    title = tab.title,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                )
            }
        }
    }
}
