package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test

/** The only tab, when it is Home, has no × (closing it does nothing). */
class ShowsCloseButtonTest {
    private fun state(tabCount: Int, closeOption: Boolean = true) =
        BrowserUiState(
            tabs = List(tabCount) { Tab(id = "t$it", url = "https://example.com/$it", title = "T$it") },
            settings = BrowserSettings(dockOptions = DockOptions(showCloseButton = closeOption)),
        )

    @Test
    fun lastHomeTabHasNoCross() {
        assertThat(state(tabCount = 1).showsCloseButton(tabIsHome = true)).isFalse()
        assertThat(state(tabCount = 0).showsCloseButton(tabIsHome = true)).isFalse()
    }

    @Test
    fun homeWithOtherTabsKeepsTheCross() {
        assertThat(state(tabCount = 2).showsCloseButton(tabIsHome = true)).isTrue()
    }

    @Test
    fun lastPageTabKeepsTheCross() {
        assertThat(state(tabCount = 1).showsCloseButton(tabIsHome = false)).isTrue()
    }

    @Test
    fun theSettingStillHidesTheCross() {
        assertThat(state(tabCount = 3, closeOption = false).showsCloseButton(tabIsHome = false)).isFalse()
    }
}
