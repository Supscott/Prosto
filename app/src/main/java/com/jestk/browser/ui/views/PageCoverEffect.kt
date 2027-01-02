package com.jestk.browser.ui.views

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import com.jestk.browser.engine.PageCover
import com.jestk.browser.engine.WebViewCapture
import com.jestk.browser.ui.app.hasDockPrompt
import com.jestk.browser.ui.app.shouldShowDomainGroupChip
import com.jestk.browser.ui.navigation.isSearchEngineSwitcherShown
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FirstPaintPlaceholder
import com.jestk.browser.ui.viewmodel.cachedPageTabId
import kotlinx.coroutines.delay

/** Longer than the exit animation of any layer over the page (the slowest slides for 250 ms). */
internal const val PAGE_UNCOVER_DELAY_MS = 350L

/**
 * Everything of ours that the main window can draw over the page viewport, each with the state it is
 * shown by. A new layer belongs here, or it ends up in screen copies (the tab-switch card and the
 * thumbnails). Dialogs, popups and modal sheets have windows of their own, which are not copied.
 * The tab-switch card and the held Home are not part of the UI state, see [pageCover].
 */
internal enum class PageLayer(val cover: PageCover, val isShown: (BrowserUiState) -> Boolean) {
    FullScreenSurface(PageCover.Full, ::isPageCoveredByOverlay),
    FirstPaintSnapshot(PageCover.Full, { it.firstPaintPlaceholder == FirstPaintPlaceholder.SNAPSHOT }),
    Menu(PageCover.Full, { it.isMenuExpanded }),
    SearchEngineEditor(PageCover.Full, { it.isSearchEngineSwitcherEditExpanded }),
    LinkContextMenu(PageCover.Full, { it.linkContextMenuUrl != null }),
    ImageContextMenu(PageCover.Full, { it.selectedImageUrl != null }),
    Tutorial(PageCover.Full, { it.isTutorialVisible }),
    DockPrompt(PageCover.Full, ::hasDockPrompt),
    FullscreenVideo(PageCover.Full, { it.isFullscreenCustomView }),
    MiniPlayer(PageCover.Full, { it.isVideoPlaying && it.fullscreenCustomView != null }),
    SearchEngineSwitcher(PageCover.Pills, { it.isBottomBarVisible && it.isSearchEngineSwitcherShown }),
    UndoTabClosePill(PageCover.Pills, { it.showUndoTabCloseSnackbar && it.recentlyClosedTab != null }),
    DownloadPill(PageCover.Pills, { it.showDownloadSnackbar && it.lastDownloadNotification != null }),
    DownloadFailedPill(PageCover.Pills, { it.downloadFailure != null }),
    FavoritePill(PageCover.Pills, { it.favoriteNotice != null }),
    PreviewsOffPill(PageCover.Pills, { it.isPreviewsOffNoticeShown }),
    CachedPagePill(PageCover.Pills, { it.cachedPageTabId != null }),
    ExternalAppPill(PageCover.Pills, { it.externalAppPrompt != null }),
    OpenInAppExclusionPill(PageCover.Pills, { it.openInAppExclusionPrompt != null }),
    PopupBlockedPill(PageCover.Pills, { it.popupBlocked != null }),
    BlockedAdPill(PageCover.Pills, { it.blockedAdNavigation != null }),
    LastTabPill(PageCover.Pills, { it.lastTabPrompt != null }),
    DomainGroupChip(PageCover.Pills, { it.shouldShowDomainGroupChip(it.isBottomBarVisible) }),
}

/**
 * What of ours is drawn over the page viewport: the most of the [PageLayer]s shown, or all of it while
 * the page before is ([TabSwitchPageTransitionState.isOldPageShown]) or while the page is shrunk into the raised
 * dock's card ([isPageCarded]): a screen copy of its place would take the backdrop too.
 */
internal fun pageCover(uiState: BrowserUiState, isOldPageShown: Boolean, isPageCarded: Boolean = false): PageCover {
    if (isOldPageShown || isPageCarded) return PageCover.Full
    return PageLayer.entries.filter { it.isShown(uiState) }.maxOfOrNull { it.cover } ?: PageCover.None
}

/**
 * Keeps [WebViewCapture] told what covers the page. A new layer counts at once; a layer that left
 * the state counts until its exit animation has ended. A capture made while a composition runs
 * therefore sees what was on the screen before it.
 */
@Composable
internal fun PageCoverEffect(uiState: BrowserUiState, isOldPageShown: Boolean, isPageCarded: Boolean = false) {
    val view = LocalView.current
    val cover = pageCover(uiState, isOldPageShown, isPageCarded)
    SideEffect {
        if (cover > WebViewCapture.pageCover(view.rootView)) WebViewCapture.setPageCover(view.rootView, cover)
    }
    LaunchedEffect(view, cover) {
        delay(PAGE_UNCOVER_DELAY_MS)
        WebViewCapture.setPageCover(view.rootView, cover)
    }
}
