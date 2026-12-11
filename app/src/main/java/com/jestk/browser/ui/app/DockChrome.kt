package com.jestk.browser.ui.app

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.AddressBarAreaHeight
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** What the dock and the address bar take from the screen's edges, the system insets not included. */
internal data class DockChrome(val top: Dp, val bottom: Dp) {
    companion object {
        val None = DockChrome(0.dp, 0.dp)
    }
}

/**
 * The chrome around a web page. The bar's room is reserved on Home too, where no bar is drawn: the
 * hidden WebView then does not change size when a page opens from Home.
 */
internal fun BrowserUiState.pageChrome(): DockChrome {
    val bar = if (settings.dockLayout.hasAddressBar) AddressBarAreaHeight else 0.dp
    return DockChrome(top = bar, bottom = DockTopAboveNavBar)
}

/** The chrome that is drawn now: Home has no address bar. */
internal fun BrowserUiState.drawnChrome(): DockChrome =
    if (isHome) pageChrome().copy(top = 0.dp) else pageChrome()

/** The dock and the address bar hide and return together: on scroll, for the keyboard, video and full screens. */
internal fun BrowserUiState.isDockShown(isImeVisible: Boolean): Boolean =
    isBottomBarVisible && !isFullscreenCustomView && !isImeVisible && !isSettingsVisible && !isDownloadsVisible
