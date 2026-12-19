package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.WatchTabMedia
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the address bar and the circle strip show, and the events their actions send (PRO-441). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DockHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private val raises = mutableListOf<Boolean>()
    private val url = "https://example.com/page"

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private fun state(layout: DockLayout = DockLayout.ADDRESS_TOP) =
        BrowserUiState(
            tabs = listOf(
                Tab(id = "a", url = url, title = "Example Domain", isActive = true),
                Tab(id = "b", url = "https://duckduckgo.com", title = "DDG"),
            ),
            activeTabId = "a",
            currentUrl = url,
            pageTitle = "Example Domain",
            settings = BrowserSettings(dockLayout = layout),
        )

    private fun show(state: BrowserUiState) {
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    val switcher = rememberWorkspaceSwitcherState()
                    Box(Modifier.fillMaxSize()) {
                        DockHost(state, { events += it }, isShown = true, workspaceSwitcher = switcher, pagePressCount = { 0 }, onRaisedChange = { raises += it })
                    }
                }
            }
        }
    }

    private fun inBar(text: String) =
        composeRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("address_bar")), useUnmergedTree = true)

    private val openSearch = BrowserUiEvent.OpenSearch(prefilledUrl = url, openInNewTab = false)

    @Test
    fun `the bar shows the domain and the title and a tap searches with the address`() {
        show(state())

        inBar("example.com").assertExists()
        inBar("Example Domain").assertExists().performClick()

        assertThat(events).containsExactly(openSearch)
    }

    @Test
    fun `a swipe reports the raise before the menu opens and the return once`() {
        show(state())

        composeRule.onNodeWithTag("dock_bar").performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f) }
        composeRule.waitForIdle()

        assertThat(events).contains(BrowserUiEvent.SetMenuExpanded(true))
        assertThat(raises.take(2)).containsExactly(false, true).inOrder()
    }

    @Test
    fun `the cross on the bar closes the active tab`() {
        show(state())
        val close = RuntimeEnvironment.getApplication().getString(R.string.a11y_close_tab)

        composeRule.onNode(hasContentDescription(close) and hasAnyAncestor(hasTestTag("address_bar"))).performClick()

        assertThat(events).containsExactly(BrowserUiEvent.CloseTab("a"))
    }

    @Test
    fun `a long press on the bar opens the tab menu`() {
        show(state())

        inBar("Example Domain").performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(400)

        composeRule.onNodeWithTag("tab_context_close").assertExists()
        assertThat(events).containsExactly(WatchTabMedia("a"))
    }

    @Test
    fun `the active circle is selected and a tap searches with the address`() {
        show(state())

        composeRule.onNodeWithTag("tab_a").performClick()
        composeRule.onNode(hasContentDescription("Example Domain") and hasAnyAncestor(hasTestTag("tab_a")))
            .assertIsSelected()

        assertThat(events).containsExactly(openSearch)
    }

    @Test
    fun `an inactive circle still switches tabs`() {
        show(state())

        composeRule.onNodeWithTag("tab_b").performClick()

        assertThat(events).containsExactly(BrowserUiEvent.SelectTab("b"))
    }

    @Test
    fun `Home has no bar`() {
        show(state().copy(activeOverlay = OverlayType.HOME))

        composeRule.onNodeWithTag("address_bar").assertDoesNotExist()
    }

    @Test
    fun `the default layout has no bar`() {
        show(state(DockLayout.TAB_PILL))

        composeRule.onNodeWithTag("address_bar").assertDoesNotExist()
    }

    @Test
    fun `the circle strip scrolls to the tab that becomes active`() {
        val tabs = List(20) { Tab(id = "t$it", url = "https://site$it.com", title = "Site $it") }
        var shown by mutableStateOf(state().copy(tabs = tabs, activeTabId = "t0", currentUrl = "https://site0.com"))
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    val switcher = rememberWorkspaceSwitcherState()
                    Box(Modifier.fillMaxSize()) {
                        DockHost(shown, {}, isShown = true, workspaceSwitcher = switcher, pagePressCount = { 0 })
                    }
                }
            }
        }
        composeRule.onNodeWithTag("tab_t15").assertDoesNotExist()

        shown = shown.copy(activeTabId = "t15", currentUrl = "https://site15.com")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_t15").assertIsDisplayed()
    }

    @Test
    fun `a hidden dock comes back as it was, and while hidden is not on screen`() {
        val tabs = List(20) { Tab(id = "t$it", url = "https://site$it.com", title = "Site $it") }
        val tabState = state().copy(tabs = tabs, activeTabId = "t0", currentUrl = "https://site0.com")
        var isShown by mutableStateOf(true)
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    val switcher = rememberWorkspaceSwitcherState()
                    Box(Modifier.fillMaxSize()) {
                        DockHost(tabState, { events += it }, isShown = isShown, workspaceSwitcher = switcher, pagePressCount = { 0 })
                    }
                }
            }
        }
        // The strip scrolled by hand away from the active tab.
        composeRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("tab_t15"))
        composeRule.onNodeWithTag("tab_t15").assertIsDisplayed()

        isShown = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("address_bar").assertIsNotDisplayed()
        composeRule.onNodeWithTag("tab_t15").assertIsNotDisplayed()

        // Rebuilt from scratch, the strip would start over from the first tab.
        isShown = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_t15").assertIsDisplayed()
        composeRule.onNodeWithTag("address_bar").assertIsDisplayed()
        assertThat(events).isEmpty()
    }
}
