package com.jestk.browser.ui.navigation

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The dock switches of Settings (PRO-447): search button, × and address on the active tab. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DockOptionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private val url = "https://www.example.com/docs"

    private fun show(options: DockOptions) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                UnifiedBottomBar(
                    uiState =
                        BrowserUiState(
                            tabs = listOf(Tab(id = "a", url = url, title = "Example", isActive = true)),
                            activeTabId = "a",
                            currentUrl = url,
                            pageTitle = "Example",
                            settings = BrowserSettings(dockOptions = options),
                        ),
                    onEvent = { events += it },
                )
            }
        }
    }

    private fun closeButtons() = composeRule.onAllNodesWithContentDescription("Close tab")

    private fun searchButtons() = composeRule.onAllNodesWithContentDescription("Search")

    @Test
    fun byDefaultTheDockHasSearchCloseAndTheTitle() {
        show(DockOptions())

        searchButtons().assertCountEquals(1)
        closeButtons().assertCountEquals(1)
        composeRule.onNodeWithText("Example").assertExists()
        composeRule.onNodeWithText("example.com").assertExists()
    }

    @Test
    fun withoutTheSearchButtonATapOnTheActiveTabStillSearches() {
        show(DockOptions(showSearchButton = false))

        searchButtons().assertCountEquals(0)
        composeRule.onNodeWithTag("dock_menu_button").assertExists()
        composeRule.onNodeWithText("Example").performClick()
        assertThat(events).contains(BrowserUiEvent.OpenSearch(prefilledUrl = url, openInNewTab = false))
    }

    @Test
    fun theCloseButtonCanBeHidden() {
        show(DockOptions(showCloseButton = false))

        closeButtons().assertCountEquals(0)
        composeRule.onNodeWithText("Example").assertExists()
    }

    @Test
    fun theAddressReplacesTitleAndDomain() {
        show(DockOptions(showAddress = true))

        composeRule.onNodeWithText("example.com/docs").assertExists()
        composeRule.onNodeWithText("Example").assertDoesNotExist()
        composeRule.onNodeWithText("example.com").assertDoesNotExist()
    }
}
