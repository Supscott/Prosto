package com.jestk.browser.ui.app

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.components.AddressBarAreaHeight
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test

class DockChromeTest {
    private fun state(layout: DockLayout) =
        BrowserUiState(currentUrl = "https://example.com", settings = BrowserSettings(dockLayout = layout))

    private fun home(layout: DockLayout) = state(layout).copy(activeOverlay = OverlayType.HOME)

    @Test
    fun `the dock and the bar are shown on a page`() {
        assertThat(state(DockLayout.ADDRESS_TOP).isDockShown()).isTrue()
    }

    @Test
    fun `scroll, keyboard, fullscreen video and full screens hide them`() {
        val page = state(DockLayout.ADDRESS_TOP)
        assertThat(page.copy(isBottomBarVisible = false).isDockShown()).isFalse()
        assertThat(page.copy(isFullscreenCustomView = true).isDockShown()).isFalse()
        assertThat(page.copy(activeScreen = ScreenType.SETTINGS).isDockShown()).isFalse()
        assertThat(page.copy(activeScreen = ScreenType.DOWNLOADS).isDockShown()).isFalse()
    }

    @Test
    fun `the default layout takes only the dock's room`() {
        assertThat(state(DockLayout.TAB_PILL).pageChrome()).isEqualTo(DockChrome(0.dp, DockTopAboveNavBar))
    }

    @Test
    fun `the address bar takes room above the page`() {
        assertThat(state(DockLayout.ADDRESS_TOP).pageChrome()).isEqualTo(DockChrome(AddressBarAreaHeight, DockTopAboveNavBar))
    }

    @Test
    fun `Home draws no bar but keeps the page's size`() {
        val home = home(DockLayout.ADDRESS_TOP)
        assertThat(home.drawnChrome()).isEqualTo(DockChrome(0.dp, DockTopAboveNavBar))
        assertThat(home.pageChrome().top).isEqualTo(AddressBarAreaHeight)
    }

    @Test
    fun `Home held for a load submitted from it draws no bar over its head`() {
        val tab = Tab(id = "a", url = "https://example.com", title = "")
        val held =
            state(DockLayout.ADDRESS_TOP).copy(
                tabs = listOf(tab),
                activeTabId = tab.id,
                isLoading = true,
                awaitingFirstPaintTabIds = setOf(tab.id),
                homeHoldTabIds = setOf(tab.id),
            )
        assertThat(held.isHomeDrawn).isTrue()
        assertThat(held.drawnChrome().top).isEqualTo(0.dp)
    }
}
