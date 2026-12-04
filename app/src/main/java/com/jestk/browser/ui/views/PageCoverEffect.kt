package com.jestk.browser.ui.views

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import com.jestk.browser.domain.model.isVisible
import com.jestk.browser.engine.PageCover
import com.jestk.browser.engine.WebViewCapture
import com.jestk.browser.ui.app.hasDockPrompt
import com.jestk.browser.ui.app.shouldShowDomainGroupChip
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.delay

/** Longer than the exit animation of any layer over the page (the slowest slides for 250 ms). */
internal const val PAGE_UNCOVER_DELAY_MS = 350L

/**
 * What of ours is drawn over the page viewport, from the state the layers are shown by. A new layer
 * of the main window that can lie over the page belongs here, or it ends up in screen copies.
 */
internal fun pageCover(uiState: BrowserUiState, isExitCardShown: Boolean): PageCover = when {
    isExitCardShown || hasLayerOverPage(uiState) -> PageCover.Full
    hasNotificationPill(uiState) -> PageCover.Pills
    else -> PageCover.None
}

/** The full-screen surfaces of [isPageCoveredByOverlay], and the layers that cover only a part. */
private fun hasLayerOverPage(uiState: BrowserUiState): Boolean =
    isPageCoveredByOverlay(uiState) ||
        uiState.isMenuExpanded ||
        uiState.isSearchEngineSwitcherEditExpanded ||
        uiState.isFullscreenCustomView ||
        // The floating mini player.
        (uiState.isVideoPlaying && uiState.fullscreenCustomView != null) ||
        hasDockPrompt(uiState)

private fun hasNotificationPill(uiState: BrowserUiState): Boolean =
    (uiState.showUndoTabCloseSnackbar && uiState.recentlyClosedTab != null) ||
        (uiState.showDownloadSnackbar && uiState.lastDownloadNotification != null) ||
        uiState.downloadFailure != null ||
        uiState.favoriteNotice != null ||
        uiState.externalAppPrompt != null ||
        uiState.openInAppExclusionPrompt != null ||
        uiState.updateState.isVisible ||
        uiState.popupBlocked != null ||
        uiState.blockedAdNavigation != null ||
        uiState.lastTabPrompt != null ||
        uiState.shouldShowDomainGroupChip(uiState.isBottomBarVisible)

/**
 * Keeps [WebViewCapture] told what covers the page. A new layer counts at once; a layer that left
 * the state counts until its exit animation has ended. A capture made while a composition runs
 * therefore sees what was on the screen before it.
 */
@Composable
internal fun PageCoverEffect(uiState: BrowserUiState, isExitCardShown: Boolean) {
    val view = LocalView.current
    val cover = pageCover(uiState, isExitCardShown)
    SideEffect {
        if (cover > WebViewCapture.pageCover(view.rootView)) WebViewCapture.setPageCover(view.rootView, cover)
    }
    LaunchedEffect(view, cover) {
        delay(PAGE_UNCOVER_DELAY_MS)
        WebViewCapture.setPageCover(view.rootView, cover)
    }
}
