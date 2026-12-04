package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.ui.viewmodel.isSameDomain
import kotlinx.coroutines.launch

/**
 * The popup tab [tabId] has just been published with an empty address. Page events that came before
 * found no tab and were dropped, so the address is read from the popup's WebView and applied the way
 * the page's own events apply it. Main thread, like those events.
 */
internal fun TabCoordinatorContext.showPopupPageAfterPublish(tabId: String, pageEvents: PageEvents) {
    val webView = webViewPool?.getWebView(tabId) ?: return
    val url = webView.url
    if (url.isNullOrEmpty() || url == "about:blank") {
        // A popup that stays blank sends no later event to end the loading state it was published with.
        if (webView.progress >= 100) pageEvents.handleStopLoading(tabId)
        return
    }
    val state = getCurrentState()
    val tab = state.tabs.find { it.id == tabId } ?: return
    showCachedFavicon(tab, url)
    // A later page event, or the certificate error screen, has set the address already. The database
    // flow can list the tab's address while the active tab still shows the published empty one.
    if (tab.url.isNotEmpty() && (state.activeTabId != tabId || state.currentUrl.isNotEmpty())) return
    // The title is read only from a finished load: before that it can be the previous document's.
    if (webView.progress >= 100) {
        pageEvents.handlePageFinished(tabId, url, webView.title.orEmpty())
    } else {
        pageEvents.handlePageStarted(tabId, url)
    }
}

/** The page's icon can arrive before the tab exists: it is dropped then, but the domain cache keeps it. */
private fun TabCoordinatorContext.showCachedFavicon(tab: Tab, pageUrl: String) {
    if (tab.faviconUrl != null) return
    // Under the certificate error screen the tab's address is not that of the WebView's page.
    if (tab.url.isNotEmpty() && !isSameDomain(tab.url, pageUrl)) return
    val favicon = FaviconManager.getCachedFaviconForUrl(pageUrl) ?: return
    updateUiState { state ->
        state.copy(tabs = state.tabs.map { if (it.id == tab.id) it.copy(faviconUrl = favicon) else it })
    }
    scope.launch(ioDispatcher) { tabRepository.updateFavicon(tab.id, favicon) }
}
