package com.jestk.browser.ui.overlays

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.homeFrequentSites
import org.junit.Test

/** The two switches that hide visited sites, from Home and from the search page. */
class HiddenVisitedSitesTest {
    private val off = BrowserSettings(isSearchRecentHistoryEnabled = false, isHomeFrequentSitesEnabled = false)
    private val page = "https://example.org/page"

    @Test
    fun `recent pages are hidden while nothing is typed`() {
        assertThat(BrowserUiState(settings = off).isRecentHistoryHidden()).isTrue()
        assertThat(BrowserUiState(settings = off, currentUrl = page, searchQuery = page).isRecentHistoryHidden()).isTrue()
    }

    @Test
    fun `a typed query and the history screen still show pages`() {
        assertThat(BrowserUiState(settings = off, currentUrl = page, searchQuery = "exa").isRecentHistoryHidden()).isFalse()
        assertThat(BrowserUiState(settings = off, isSearchHistoryExpanded = true).isRecentHistoryHidden()).isFalse()
    }

    @Test
    fun `both lists show by default`() {
        val state = BrowserUiState(frequentSites = listOf("example.org"))

        assertThat(state.isRecentHistoryHidden()).isFalse()
        assertThat(state.homeFrequentSites()).containsExactly("example.org")
    }

    @Test
    fun `Home drops the frequent sites when switched off`() {
        assertThat(BrowserUiState(settings = off, frequentSites = listOf("example.org")).homeFrequentSites()).isEmpty()
    }
}
