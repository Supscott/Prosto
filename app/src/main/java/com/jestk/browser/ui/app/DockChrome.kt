package com.jestk.browser.ui.app

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.AddressBarAreaHeight
import com.jestk.browser.ui.components.DockNoticeBottom
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.skin.ActiveSkin
import com.jestk.browser.ui.skin.SkinDock
import com.jestk.browser.ui.skin.pageExtra
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** The bar of a window without a dock, and its form on a scrolled page. */
internal val SimpleBarHeight = 56.dp
internal val SimpleBarSlimHeight = 28.dp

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
internal fun BrowserUiState.pageChrome(skin: SkinDock? = ActiveSkin.current?.dock): DockChrome =
    if (isSimpleWindow) simpleWindowChrome() else chrome(hasBar = settings.dockLayout.hasAddressBar, skin)

/** The chrome that is drawn now: Home has no address bar. */
internal fun BrowserUiState.drawnChrome(): DockChrome =
    if (isSimpleWindow) simpleWindowChrome() else chrome(hasBar = settings.dockLayout.hasAddressBar && !isHomeDrawn, ActiveSkin.current?.dock)

/** A window without a dock has its bar at the top, the domain alone once the page is scrolled down. */
private fun BrowserUiState.simpleWindowChrome(): DockChrome {
    val top =
        when {
            !hasSimpleBar -> 0.dp
            isBottomBarVisible -> SimpleBarHeight
            else -> SimpleBarSlimHeight
        }
    return DockChrome(top = top, bottom = 0.dp)
}

private fun BrowserUiState.chrome(hasBar: Boolean, skin: SkinDock?): DockChrome {
    // A skin's panel reaches as far behind the address bar as behind the dock.
    val dock = DockTopAboveNavBar + skin.pageExtra
    val bar = if (hasBar) AddressBarAreaHeight + skin.pageExtra else 0.dp
    return if (settings.dockLayout.isDockAtTop) {
        DockChrome(top = dock, bottom = bar)
    } else {
        DockChrome(top = bar, bottom = dock)
    }
}

/** From the navigation bar inset to the notification pills, over whatever stands at the bottom. */
internal fun noticeBottom(bottomChrome: Dp, isDockShown: Boolean): Dp =
    if (isDockShown && bottomChrome > 0.dp) bottomChrome + (DockNoticeBottom - DockTopAboveNavBar) else 16.dp

/** The dock and the address bar hide and return together: on scroll, for video and full screens. */
internal fun BrowserUiState.isDockShown(): Boolean =
    isBottomBarVisible && !isSimpleWindow && !isFullscreenCustomView && !isSettingsVisible && !isDownloadsVisible &&
        findInPageTabId == null && builderTabId == null
