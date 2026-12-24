package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.domain.model.Tab
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchSuggestionsFlowTest {

    private val on = BrowserUiState(
        activeOverlay = OverlayType.SEARCH,
        settings = BrowserSettings(isLoaded = true, searchSuggestions = SearchSuggestionsMode.ON),
    )

    @Test
    fun asksOnceTheTypingPauses_andClearsWithTheQuery() = runTest {
        val state = MutableStateFlow(on)
        val asked = mutableListOf<String>()
        val job = backgroundScope.launchSearchSuggestions(state, StandardTestDispatcher(testScheduler)) {
            asked += it
            listOf("cats")
        }

        state.value = state.value.copy(searchQuery = "c")
        advanceTimeBy(100)
        state.value = state.value.copy(searchQuery = "ca")
        advanceTimeBy(300)
        runCurrent()

        assertThat(asked).containsExactly("https://duckduckgo.com/ac/?type=list&q=ca")
        assertThat(state.value.webSuggestions).containsExactly("cats")

        state.value = state.value.copy(searchQuery = "")
        runCurrent()
        assertThat(state.value.webSuggestions).isEmpty()
        job.cancel()
    }

    @Test
    fun sendsNothingUnlessTurnedOn() = runTest {
        val asked = mutableListOf<String>()
        listOf(SearchSuggestionsMode.ASK, SearchSuggestionsMode.OFF).forEach { mode ->
            val state = MutableStateFlow(on.copy(searchQuery = "cats", settings = on.settings.copy(searchSuggestions = mode)))
            backgroundScope.launchSearchSuggestions(state, StandardTestDispatcher(testScheduler)) {
                asked += it
                emptyList()
            }
        }
        advanceTimeBy(1_000)
        runCurrent()

        assertThat(asked).isEmpty()
    }

    @Test
    fun incognitoTabs_addresses_andTheHistoryFilterAskForNothing() {
        val typed = on.copy(searchQuery = "cats")
        assertThat(typed.suggestableQuery()).isEqualTo("cats")

        val incognito = typed.copy(tabs = listOf(Tab(id = "1", isIncognito = true)), activeTabId = "1")
        assertThat(incognito.suggestableQuery()).isNull()
        assertThat(typed.copy(isSearchHistoryExpanded = true).suggestableQuery()).isNull()
        assertThat(typed.copy(activeOverlay = OverlayType.HOME).suggestableQuery()).isNull()
        listOf("", "example.com/page", "https://a.b/?token=1", "file:///sdcard/a", "x".repeat(101)).forEach {
            assertThat(typed.copy(searchQuery = it).suggestableQuery()).isNull()
        }
    }
}
