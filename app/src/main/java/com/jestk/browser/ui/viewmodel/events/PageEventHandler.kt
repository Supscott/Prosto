package com.jestk.browser.ui.viewmodel.events

import android.util.Log
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.OnAppLinkCancelled
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.ui.viewmodel.PageUiEvent
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.viewmodel.SetTabWebPrefs
import com.jestk.browser.ui.viewmodel.SearchCoordinator
import com.jestk.browser.ui.viewmodel.TabCoordinator
import com.jestk.browser.ui.viewmodel.OnCertificateError
import com.jestk.browser.ui.viewmodel.DismissCachedPageNotice
import com.jestk.browser.ui.viewmodel.OnDocumentStarted
import com.jestk.browser.ui.viewmodel.OnRestoredFromCache
import com.jestk.browser.ui.viewmodel.OnLoadFailureChanged
import com.jestk.browser.ui.viewmodel.OnPageCommitted
import com.jestk.browser.ui.viewmodel.OnRendererGone
import com.jestk.browser.util.UrlForLog
import com.jestk.browser.util.YouTubeUrlHelper

private const val TAG = "BrowserViewModel"

internal class PageEventHandler(
    private val tabCoordinator: TabCoordinator,
    private val searchCoordinator: SearchCoordinator,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val emitNavigation: (NavigationCommand) -> Unit,
    private val loadUrl: (String) -> Unit,
    private val submitSearch: (String) -> Unit,
    private val schedulePreconnect: (String) -> Unit,
    private val getBypassCleanPlayerVideoId: () -> String?,
    private val setBypassCleanPlayerVideoId: (String?) -> Unit,
    /** Loads an address the user did not enter as it is, so dismissing its warning goes back. */
    private val loadHttpRetry: (String) -> Unit = loadUrl,
) {
    private var bypassCleanPlayerVideoId: String?
        get() = getBypassCleanPlayerVideoId()
        set(value) = setBypassCleanPlayerVideoId(value)

    fun handle(event: PageUiEvent) {
        when (event) {
            is BrowserUiEvent.LoadUrl -> {
                Log.d(TAG, "Navigation command: load url ${UrlForLog.redact(event.url)}")
                loadUrl(event.url)
            }

            is BrowserUiEvent.SubmitSearch -> {
                Log.d(TAG, "Navigation command: submit search (${event.query.length} chars)")
                submitSearch(event.query)
            }

            is BrowserUiEvent.UpdateSearchQuery -> {
                updateUiState { it.copy(searchQuery = event.query) }
                searchCoordinator.updateHistorySuggestions(event.query)
                schedulePreconnect(event.query)
            }

            is ReloadTab -> emitNavigation(NavigationCommand.ReloadTab(event.tabId))

            is SetTabWebPrefs -> tabCoordinator.workspaces.setTabWebPrefs(event.tabId, event.prefs)

            is BrowserUiEvent.StopLoading -> {
                Log.d(TAG, "Navigation command: stop loading")
                emitNavigation(NavigationCommand.StopLoading)
                tabCoordinator.pageEvents.handleStopLoading()
            }

            is BrowserUiEvent.SwitchSearchEngineForQuery -> {
                Log.d(TAG, "Navigation command: switch search engine to ${event.targetEngine.id}")
                searchCoordinator.switchSearchEngineForQuery(event.targetEngine, event.query)
            }

            is BrowserUiEvent.OnPageStarted -> {
                tabCoordinator.pageEvents.handlePageStarted(event.tabId, event.url)
            }

            is BrowserUiEvent.OnPageFinished -> {
                tabCoordinator.pageEvents.handlePageFinished(event.tabId, event.url, event.title)
                if (bypassCleanPlayerVideoId != null && YouTubeUrlHelper.extractVideoId(event.url) == bypassCleanPlayerVideoId) {
                    bypassCleanPlayerVideoId = null
                }
            }

            is OnLoadFailureChanged -> {
                tabCoordinator.pageEvents.handleLoadFailure(event.tabId, event.failedUrl, event.errorCode)?.let(loadHttpRetry)
            }

            is OnPageCommitted -> tabCoordinator.pageEvents.handlePageCommitted(event.tabId, event.url)

            is OnAppLinkCancelled -> tabCoordinator.pageEvents.handleAppLinkCancelled(event.tabId, event.page)

            is OnRestoredFromCache -> updateUiState { it.copy(cachedPageUrls = it.cachedPageUrls + (event.tabId to event.url)) }

            is DismissCachedPageNotice -> updateUiState { it.copy(cachedPageUrls = it.cachedPageUrls - event.tabId) }

            is OnDocumentStarted -> {
                updateUiState { it.copy(cachedPageUrls = it.cachedPageUrls - event.tabId) }
                tabCoordinator.pageEvents.certificateErrors.clear(event.tabId)
                tabCoordinator.pageEvents.rendererCrashes.clear(event.tabId)
                tabCoordinator.pageAppearance.handleNewDocument(event.tabId)
            }

            is OnRendererGone -> tabCoordinator.pageEvents.rendererCrashes.handleRendererGone(event.tabId)

            is OnCertificateError -> {
                tabCoordinator.pageEvents.certificateErrors.show(
                    event.tabId, event.failedUrl, event.pageUnderneath, event.failedBackStep, event.fault, event.network,
                )
            }

            is BrowserUiEvent.OnTitleReceived -> {
                tabCoordinator.pageEvents.handleTitleReceived(event.tabId, event.title)
            }

            is BrowserUiEvent.OnProgressChanged -> {
                tabCoordinator.pageEvents.handleProgressChanged(event.tabId, event.progress)
            }

            is BrowserUiEvent.OnNavigationStateChanged -> {
                tabCoordinator.pageEvents.handleNavState(event.tabId, event.canGoBack, event.canGoForward)
            }

            is BrowserUiEvent.OnSnapshotCaptured -> {
                tabCoordinator.pageAppearance.handleSnapshot(event.tabId, event.snapshotPath)
            }

            is BrowserUiEvent.UpdateFaviconUrl -> {
                tabCoordinator.pageAppearance.handleUpdateFavicon(event.tabId, event.faviconUrl, event.pageUrl)
            }

            is BrowserUiEvent.OnThemeColorReceived -> {
                tabCoordinator.pageAppearance.handleThemeColor(event.tabId, event.color)
            }

            is BrowserUiEvent.OnThemeColorsReceived -> {
                val appearance = tabCoordinator.pageAppearance
                if (event.isSampled) {
                    appearance.handleSampledColors(event.tabId, event.topColor, event.bottomColor)
                } else {
                    appearance.handleThemeColors(event.tabId, event.topColor, event.bottomColor)
                }
            }
        }
    }
}
