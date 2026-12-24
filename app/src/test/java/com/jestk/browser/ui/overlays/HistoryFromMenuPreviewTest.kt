package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.navigation.DockMenuRow
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DeleteHistoryAddress
import com.jestk.browser.ui.viewmodel.HistoryGrouping
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** History opened from the menu shows the list without taking keyboard focus (PRO-323). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ru-w412dp-h892dp-xhdpi")
class HistoryFromMenuPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val sameTitled =
        listOf("com", "org").mapIndexed { index, zone ->
            HistoryItem(id = 100L + index, title = "Example Domain", url = "https://www.example.$zone/")
        } + HistoryItem(
            id = 102,
            title = "",
            url = "https://ru.wikipedia.org/wiki/A_very_long_article_name_that_does_not_fit_in_one_row_at_all",
        )

    private val state =
        BrowserUiState(
            isSearchHistoryExpanded = true,
            isHistoryFromMenu = true,
            searchHistorySuggestions =
                (1..6).map { HistoryItem(id = it.toLong(), title = "Page $it", url = "https://site$it.com") } + sameTitled,
        )

    @Test
    fun historyScreen() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { SearchOverlay(uiState = state, onEvent = {}) }
        }

        composeRule.onNode(hasSetTextAction()).assertIsNotFocused()
        composeRule.onNodeWithText("example.com").assertIsDisplayed()
        composeRule.onNodeWithText("example.org").assertIsDisplayed()
        composeRule.capturePreview("history_from_menu.png")
    }

    /** The menu opens the screen empty; the first page must land on its newest rows (at the bottom). */
    @Test
    fun listThatArrivesAfterOpening_showsTheNewestVisit() {
        var shown by mutableStateOf(state.copy(searchHistorySuggestions = emptyList()))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { SearchOverlay(uiState = shown, onEvent = {}) }
        }
        composeRule.waitForIdle()

        shown = state.copy(
            searchHistorySuggestions =
                (1..30).map { HistoryItem(id = it.toLong(), title = "Page $it", url = "https://site$it.com") },
        )

        composeRule.onNodeWithText("Page 1").assertIsDisplayed()
        composeRule.onNodeWithText("Page 30").assertIsNotDisplayed()
    }

    /** The keyboard shrinks the screen with no change in the number of rows (PRO-462). */
    @Test
    fun screenThatShrinks_keepsTheNewestVisitInView() {
        var height by mutableStateOf(892.dp)
        val shown = state.copy(
            searchHistorySuggestions =
                (1..6).map { HistoryItem(id = it.toLong(), title = "Page $it", url = "https://site$it.com") },
        )
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Box(Modifier.height(height)) { SearchOverlay(uiState = shown, onEvent = {}) }
            }
        }
        composeRule.waitForIdle()

        height = 450.dp

        val scroll = composeRule.onNodeWithTag("search_history_scroll_container", useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertThat(scroll.maxValue()).isGreaterThan(0f)
        assertThat(scroll.value()).isEqualTo(scroll.maxValue())
    }

    private val overDays =
        System.currentTimeMillis().let { now ->
            val day = 24 * 60 * 60 * 1000L
            listOf(
                HistoryItem(id = 1, title = "Today's page", url = "https://news.example.com/a", timestamp = now),
                HistoryItem(id = 2, title = "Yesterday's page", url = "https://docs.example.org/b", timestamp = now - day),
                HistoryItem(id = 3, title = "Another news page", url = "https://news.example.com/c", timestamp = now - day),
                HistoryItem(id = 4, title = "An older page", url = "https://news.example.com/d", timestamp = now - 40 * day),
            )
        }

    @Test
    fun days_haveHeadings() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                SearchOverlay(uiState = state.copy(searchHistorySuggestions = overDays), onEvent = {})
            }
        }

        composeRule.onNodeWithText("Сегодня", ignoreCase = true).assertIsDisplayed()
        composeRule.onNodeWithText("Вчера", ignoreCase = true).assertIsDisplayed()
        composeRule.capturePreview("history_by_day.png")
    }

    @Test
    fun sites_foldTheirPages() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                SearchOverlay(
                    uiState = state.copy(searchHistorySuggestions = overDays, historyGrouping = HistoryGrouping.SITE),
                    onEvent = {},
                )
            }
        }

        composeRule.onNodeWithText("Another news page").assertDoesNotExist()
        composeRule.onNodeWithText("news.example.com").performClick()
        composeRule.onNodeWithText("Another news page").assertIsDisplayed()
        composeRule.capturePreview("history_by_site.png")
    }

    @Test
    fun longPress_offersToDeleteTheAddress() {
        val events = mutableListOf<BrowserUiEvent>()
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { SearchOverlay(uiState = state, onEvent = { events += it }) }
        }

        composeRule.onNodeWithText("example.org").performTouchInput { longClick() }
        composeRule.capturePreview("history_row_menu.png")
        composeRule.onNodeWithTag("history_row_menu", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithText("Удалить из истории").performClick()

        composeRule.onNodeWithTag("history_row_menu", useUnmergedTree = true).assertDoesNotExist()
        assertThat(events.filterIsInstance<DeleteHistoryAddress>()).containsExactly(DeleteHistoryAddress("https://www.example.org/"))
    }

    @Test
    fun menuWithHistory() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                DockMenuRow(uiState = BrowserUiState(), onEvent = {})
            }
        }

        composeRule.capturePreview("history_menu.png")
    }
}
