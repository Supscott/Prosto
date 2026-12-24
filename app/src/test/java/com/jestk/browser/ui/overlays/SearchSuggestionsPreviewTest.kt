package com.jestk.browser.ui.overlays

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.CoilPreviewRule
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetSearchSuggestions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchSuggestionsPreviewTest {
    @get:Rule(order = 0)
    val coil = CoilPreviewRule()

    @get:Rule(order = 1)
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()

    private fun state(mode: SearchSuggestionsMode) = BrowserUiState(
        activeOverlay = OverlayType.SEARCH,
        searchQuery = "weather",
        settings = BrowserSettings(isLoaded = true, searchSuggestions = mode),
        webSuggestions = listOf("weather today", "weather tomorrow", "weather radar", "weather in a very long place name that does not fit"),
        searchHistorySuggestions = listOf(HistoryItem(1L, "https://weather.com", "The Weather Channel", 0L)),
    )

    private fun show(mode: SearchSuggestionsMode) = composeTestRule.setContent {
        JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { SearchOverlay(uiState = state(mode), onEvent = { events += it }) }
    }

    @Test
    fun aSuggestionSearchesForItsPhrase() {
        show(SearchSuggestionsMode.ON)

        composeTestRule.onNodeWithText("weather radar").assertIsDisplayed().performClick()

        assertThat(events).contains(BrowserUiEvent.LoadUrl("https://duckduckgo.com/?q=weather+radar"))
    }

    @Test
    fun theOfferTurnsSuggestionsOn() {
        show(SearchSuggestionsMode.ASK)

        composeTestRule.onNodeWithText("Turn on").performClick()

        assertThat(events).contains(SetSearchSuggestions(SearchSuggestionsMode.ON))
    }

    @Test
    fun renderSearchSuggestions() {
        val cases = listOf(
            Triple("on_light", ThemeMode.LIGHT, SearchSuggestionsMode.ON),
            Triple("on_dark", ThemeMode.DARK, SearchSuggestionsMode.ON),
            Triple("offer_light", ThemeMode.LIGHT, SearchSuggestionsMode.ASK),
            Triple("offer_large_text_dark", ThemeMode.DARK, SearchSuggestionsMode.ASK),
        )
        cases.forEach { (name, theme, mode) ->
            renderComposePreview("search_suggestions_$name.png", width = 360, height = 480, coil = coil) {
                val density = LocalDensity.current
                val fontScale = if ("large" in name) 1.3f else 1f
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    JestkBrowserTheme(themeMode = theme) { SearchOverlay(uiState = state(mode), onEvent = {}) }
                }
            }
        }
    }
}
