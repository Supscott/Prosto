package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.engine.SnapshotEngine
import com.jestk.browser.engine.WebViewPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** The tab whose page is on screen, null while something else is shown in its place. */
private val BrowserUiState.shownPageTabId: String?
    get() = activeTabId.takeIf {
        activeOverlay == OverlayType.NONE && activeScreen == ScreenType.NONE && !isFullscreenCustomView
    }

/** The tab whose page the change from [before] to [after] takes off the screen, if it stays open. */
internal fun leftTabId(before: BrowserUiState, after: BrowserUiState): String? {
    val id = before.shownPageTabId ?: return null
    val isLeft = after.activeTabId != id || after.activeOverlay == OverlayType.TAB_GRID
    val isOpen = after.activeWorkspaceId != before.activeWorkspaceId || after.tabs.any { it.id == id }
    return id.takeIf { isLeft && isOpen }
}

/** Calls [capture] once for each tab left, before the next frame swaps its page away. */
internal fun CoroutineScope.launchLeavingTabSnapshots(
    states: Flow<BrowserUiState>,
    capture: (tabId: String) -> Unit,
) = launch(Dispatchers.Main.immediate) {
    var previous: BrowserUiState? = null
    states.collect { state ->
        previous?.let { leftTabId(it, state) }?.let(capture)
        previous = state
    }
}

/** Stores a thumbnail of [tabId]'s page as it is now. */
internal fun captureTabThumbnail(pool: WebViewPool, tabId: String, onEvent: (BrowserUiEvent) -> Unit) {
    val view = pool.getWebView(tabId) ?: return
    SnapshotEngine.captureLeaving(view, tabId) { path ->
        if (path != null) onEvent(BrowserUiEvent.OnSnapshotCaptured(tabId, path))
    }
}

/** The dock starts to rise: its tab preview shows the page as it is now, and a switch from there has nothing left to capture. */
internal fun captureUncoveredThumbnail(state: BrowserUiState, pool: WebViewPool, onEvent: (BrowserUiEvent) -> Unit) {
    val tabId = state.shownPageTabId ?: return
    val view = pool.getWebView(tabId) ?: return
    SnapshotEngine.captureUncovered(view, tabId) { path ->
        if (path != null) onEvent(BrowserUiEvent.OnSnapshotCaptured(tabId, path))
    }
}

/** The app leaves the screen: the shown page is stored as the user last saw it. */
internal fun captureShownTabThumbnail(state: BrowserUiState, pool: WebViewPool, onEvent: (BrowserUiEvent) -> Unit) {
    state.shownPageTabId?.let { captureTabThumbnail(pool, it, onEvent) }
}
