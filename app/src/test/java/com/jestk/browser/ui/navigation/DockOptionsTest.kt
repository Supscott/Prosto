package com.jestk.browser.ui.navigation

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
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

    private fun state(settings: BrowserSettings) =
        BrowserUiState(
            tabs = listOf(Tab(id = "a", url = url, title = "Example", isActive = true)),
            activeTabId = "a",
            currentUrl = url,
            pageTitle = "Example",
            settings = settings,
        )

    private fun show(options: DockOptions) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                UnifiedBottomBar(uiState = state(BrowserSettings(dockOptions = options)), onEvent = { events += it })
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
        composeRule.onNodeWithTag("dock_bar").assertExists()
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
    fun theAddressBarFollowsTheSameSwitches() {
        val settings =
            BrowserSettings(
                dockLayout = DockLayout.ADDRESS_TOP,
                dockOptions = DockOptions(showCloseButton = false, showAddress = true),
            )
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                AddressBar(uiState = state(settings), onEvent = {})
            }
        }

        composeRule.onNodeWithText("example.com/docs").assertExists()
        closeButtons().assertCountEquals(0)
    }

    @Test
    fun theAddressReplacesTitleAndDomain() {
        show(DockOptions(showAddress = true))

        composeRule.onNodeWithText("example.com/docs").assertExists()
        composeRule.onNodeWithText("Example").assertDoesNotExist()
        composeRule.onNodeWithText("example.com").assertDoesNotExist()
    }

    @Test
    fun aSwipeOnTheAddressBarGoesToTheNeighbourTab() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val base = state(BrowserSettings(dockLayout = DockLayout.ADDRESS_TOP))
                val other = base.tabs.first().copy(id = "next", isActive = false)
                AddressBar(uiState = base.copy(tabs = base.tabs.take(1) + other), onEvent = { events += it })
            }
        }

        composeRule.onNodeWithTag("address_bar").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertThat(events).containsExactly(BrowserUiEvent.SwipeNextTab)

        // No tab before the first one: the swipe the other way does nothing, and is no tap.
        events.clear()
        composeRule.onNodeWithTag("address_bar").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertThat(events).isEmpty()
    }

    @Test
    fun theNextPillComesToRestAfterTheSwipe() {
        val base = state(BrowserSettings(dockLayout = DockLayout.ADDRESS_TOP))
        val other = base.tabs.first().copy(id = "next", isActive = false)
        var uiState by mutableStateOf(base.copy(tabs = base.tabs.take(1) + other))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                AddressBar(uiState = uiState, onEvent = { uiState = uiState.copy(activeTabId = "next") })
            }
        }
        val rest = composeRule.onNodeWithTag("address_bar").fetchSemanticsNode().positionInRoot.x

        composeRule.onNodeWithTag("address_bar").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertThat(composeRule.onNodeWithTag("address_bar").fetchSemanticsNode().positionInRoot.x).isEqualTo(rest)
    }
}
