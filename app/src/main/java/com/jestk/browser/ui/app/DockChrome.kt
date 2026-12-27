package com.jestk.browser.ui.app

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.AddressBarAreaHeight
import com.jestk.browser.ui.components.DockNoticeBottom
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.skin.ActiveSkin
import com.jestk.browser.ui.skin.SkinDock
import com.jestk.browser.ui.skin.pageExtra
import com.jestk.browser.ui.skin.windowExtra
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

/** What a skin adds to the chrome: its panel behind the dock and the height of its address bar. */
internal data class SkinRoom(val dock: SkinDock? = null, val hasWindow: Boolean = false) {
    fun addressAreaHeight(dockAtTop: Boolean): Dp = AddressBarAreaHeight + windowExtra(hasWindow, dockAtTop) + dock.pageExtra

    companion object {
        fun active() = SkinRoom(ActiveSkin.current?.dock, ActiveSkin.current?.titleBar != null)
    }
}

/**
 * The chrome around a web page. The bar's room is reserved on Home too, where no bar is drawn: the
 * hidden WebView then does not change size when a page opens from Home.
 */
internal fun BrowserUiState.pageChrome(skin: SkinRoom = SkinRoom.active()): DockChrome =
    if (isSimpleWindow) simpleWindowChrome() else chrome(hasBar = settings.dockLayout.hasAddressBar, skin)

/** The chrome that is drawn now: Home has no address bar. */
internal fun BrowserUiState.drawnChrome(): DockChrome =
    if (isSimpleWindow) simpleWindowChrome() else chrome(hasBar = settings.dockLayout.hasAddressBar && !isHomeDrawn, SkinRoom.active())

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

private fun BrowserUiState.chrome(hasBar: Boolean, skin: SkinRoom): DockChrome {
    val dock = DockTopAboveNavBar + skin.dock.pageExtra
    val bar = if (hasBar) skin.addressAreaHeight(settings.dockLayout.isDockAtTop) else 0.dp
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
