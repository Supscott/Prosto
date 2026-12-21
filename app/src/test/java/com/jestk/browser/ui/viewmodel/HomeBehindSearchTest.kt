package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import org.junit.Test

class HomeBehindSearchTest {
    private fun state(
        url: String,
        overlay: OverlayType,
    ): BrowserUiState {
        val tab = Tab(id = "t1", url = url, title = "")
        return BrowserUiState(tabs = listOf(tab), activeTabId = tab.id, currentUrl = url, activeOverlay = overlay)
    }

    @Test
    fun searchOverHomeTab_keepsHomeDrawnBehindTheOverlay() {
        val state = state(url = "", overlay = OverlayType.SEARCH)

        assertThat(state.isHome).isFalse()
        assertThat(state.isHomeBehindSearch).isTrue()
    }

    @Test
    fun searchOverBlankTab_keepsHomeDrawnBehindTheOverlay() {
        assertThat(state(url = "about:blank", overlay = OverlayType.SEARCH).isHomeBehindSearch).isTrue()
    }

    @Test
    fun searchOverAPage_doesNotDrawHome() {
        assertThat(state(url = "https://example.com/", overlay = OverlayType.SEARCH).isHomeBehindSearch).isFalse()
    }

    @Test
    fun noSearch_isNotThisCase() {
        assertThat(state(url = "", overlay = OverlayType.NONE).isHomeBehindSearch).isFalse()
    }
}
