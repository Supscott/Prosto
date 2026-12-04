package com.jestk.browser.ui.viewmodel.tabs

/**
 * The popup tab [tabId] has just been published with an empty address. Page events that came before
 * found no tab and were dropped, so the address is read from the popup's WebView and applied the way
 * the page's own events apply it. Main thread, like those events.
 */
internal fun TabCoordinatorContext.showPopupPageAfterPublish(tabId: String, pageEvents: PageEvents) {
    val webView = webViewPool?.getWebView(tabId) ?: return
    val url = webView.url
    if (url.isNullOrEmpty() || url == "about:blank") return
    val state = getCurrentState()
    val tab = state.tabs.find { it.id == tabId } ?: return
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
