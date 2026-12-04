package com.jestk.browser.ui.viewmodel.tabs

/**
 * [tabId] has no load any more, because it is reset to Home or closed: no running fill, no Home
 * hold and nothing left to paint. Stopping the WebView itself is up to the caller.
 */
internal fun TabCoordinatorContext.endTabLoad(tabId: String) {
    tabLoadingProgress[tabId] = 100
    webViewPool?.markFirstPaint(tabId)
    updateUiState {
        val ended = it.copy(
            awaitingResponseTabIds = it.awaitingResponseTabIds - tabId,
            awaitingFirstPaintTabIds = it.awaitingFirstPaintTabIds - tabId,
            homeHoldTabIds = it.homeHoldTabIds - tabId,
        )
        if (it.activeTabId == tabId) ended.copy(isLoading = false, loadingProgress = 0f) else ended
    }
}
