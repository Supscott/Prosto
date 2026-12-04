package com.jestk.browser.ui.app

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.LastTabPrompt
import org.junit.Test

class LastTabPillVisibilityTest {
    private val withPrompt = BrowserUiState(lastTabPrompt = LastTabPrompt(previousTabId = "old", newTabId = "new"))

    @Test
    fun shownWithThePromptAndTheDock() {
        assertThat(withPrompt.shouldShowLastTabPill(isBottomBarVisible = true)).isTrue()
    }

    @Test
    fun hiddenWhileTheMenuIsOpenSoSettingsStaysReachable() {
        assertThat(withPrompt.copy(isMenuExpanded = true).shouldShowLastTabPill(isBottomBarVisible = true)).isFalse()
    }

    @Test
    fun hiddenWithoutThePromptOrTheDockOrUnderAnOverlay() {
        assertThat(BrowserUiState().shouldShowLastTabPill(isBottomBarVisible = true)).isFalse()
        assertThat(withPrompt.shouldShowLastTabPill(isBottomBarVisible = false)).isFalse()
        assertThat(withPrompt.copy(activeOverlay = OverlayType.TAB_GRID).shouldShowLastTabPill(isBottomBarVisible = true)).isFalse()
    }
}
