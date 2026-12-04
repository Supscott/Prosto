package com.jestk.browser.ui.viewmodel.tabs

/**
 * Nothing is left to wait for before [tabId] shows what its WebView has: ends a Home or snapshot
 * hold now. For a load that is stopped or fails, which may report no frame at all.
 */
internal fun TabCoordinatorContext.endFirstPaintHold(tabId: String) {
    webViewPool?.markFirstPaint(tabId)
    updateUiState {
        it.copy(
            awaitingFirstPaintTabIds = it.awaitingFirstPaintTabIds - tabId,
            homeHoldTabIds = it.homeHoldTabIds - tabId,
        )
    }
}

/**
 * [tabId] has no load any more, because it is reset to Home or closed: no running fill, no Home
 * hold and nothing left to paint. Stopping the WebView itself is up to the caller.
 */
internal fun TabCoordinatorContext.endTabLoad(tabId: String) {
    tabLoadingProgress[tabId] = 100
    httpsUpgrades.drop(tabId)
    endFirstPaintHold(tabId)
    updateUiState {
        val ended = it.copy(awaitingResponseTabIds = it.awaitingResponseTabIds - tabId)
        if (it.activeTabId == tabId) ended.copy(isLoading = false, loadingProgress = 0f) else ended
    }
}
