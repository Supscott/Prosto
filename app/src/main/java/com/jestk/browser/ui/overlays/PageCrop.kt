package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import com.jestk.browser.ui.app.pageChrome
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** What is cut off the top and the bottom of the live content, in px of its own, unscaled size. */
data class PageCrop(val top: Float, val bottom: Float) {
    val height: Float get() = top + bottom

    operator fun times(factor: Float) = PageCrop(top * factor, bottom * factor)

    operator fun plus(other: PageCrop) = PageCrop(top + other.top, bottom + other.bottom)

    companion object {
        val None = PageCrop(0f, 0f)
    }
}

/**
 * What the workspace cards leave out of the screen. All cards are of one size, the page viewport's, so a picked
 * card grows to where its page then stands. Home has no address bar: its card starts higher than a page's.
 */
internal data class CardCrops(val page: PageCrop, val home: PageCrop) {
    fun of(isHome: Boolean): PageCrop = if (isHome) home else page
}

/** [page] is the crop of a web page, [homeTop] is what Home itself leaves at the top. */
internal fun cardCrops(page: PageCrop, homeTop: Float) = CardCrops(page, PageCrop(homeTop, page.height - homeTop))

@Composable
internal fun rememberCardCrops(uiState: BrowserUiState): CardCrops {
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density).toFloat()
    val navigationBar = WindowInsets.navigationBars.getBottom(density).toFloat()
    val chrome = uiState.pageChrome()
    return with(density) {
        val dockAtTop = if (uiState.settings.dockLayout.isDockAtTop) chrome.top.toPx() else 0f
        cardCrops(PageCrop(statusBar + chrome.top.toPx(), navigationBar + chrome.bottom.toPx()), statusBar + dockAtTop)
    }
}
