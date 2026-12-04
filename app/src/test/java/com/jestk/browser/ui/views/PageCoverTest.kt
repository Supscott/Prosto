package com.jestk.browser.ui.views

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.PageCover
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test

class PageCoverTest {
    private val page = BrowserUiState(
        tabs = listOf(Tab(id = "tab", url = "https://example.com/")),
        activeTabId = "tab",
    )

    @Test
    fun aPageWithNothingOverItIsUncovered() {
        assertThat(pageCover(page, isExitCardShown = false)).isEqualTo(PageCover.None)
    }

    @Test
    fun overlaysTheMenuAndTheExitCardCoverThePage() {
        val covered = listOf(
            pageCover(page.copy(activeOverlay = OverlayType.TAB_GRID), isExitCardShown = false),
            pageCover(page.copy(isMenuExpanded = true), isExitCardShown = false),
            pageCover(page, isExitCardShown = true),
        )

        assertThat(covered.distinct()).containsExactly(PageCover.Full)
    }

    @Test
    fun aNotificationPillIsToldApartFromAFullCover() {
        val withPill = page.copy(showUndoTabCloseSnackbar = true, recentlyClosedTab = Tab(id = "old", url = "https://a.com/"))

        assertThat(pageCover(withPill, isExitCardShown = false)).isEqualTo(PageCover.Pills)
    }
}
