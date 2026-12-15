package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.components.DockCapsuleHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabStripRowAdaptiveWidthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private val testVibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val testUiState = mutableStateOf<BrowserUiState?>(null)

    private fun render(
        tabs: List<Tab>,
        activeTabId: String,
        dockWidth: Dp = 360.dp,
    ) {
        events.clear()
        val active = tabs.first { it.id == activeTabId }
        testUiState.value = BrowserUiState(
            tabs = tabs,
            activeTabId = activeTabId,
            currentUrl = active.url,
            pageTitle = active.title,
        )
        composeRule.setContent {
            val state = testUiState.value ?: return@setContent
            CompositionLocalProvider(LocalVibrationFeedback provides testVibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Box(
                        modifier = Modifier
                            .width(dockWidth)
                            .height(DockCapsuleHeight),
                    ) {
                        TabStripRow(
                            uiState = state,
                            onEvent = { events += it },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun shortTitle_adaptsWidthSnuglyAroundContent() {
        val dockWidth = 360.dp
        val maxAllowedWidth = dockWidth * 0.45f // 162.dp

        val tabs = listOf(
            Tab(id = "tab1", title = "Home", url = "", isActive = true),
            Tab(id = "tab2", title = "Tab 2", url = "https://example.com", isActive = false),
        )
        render(tabs = tabs, activeTabId = "tab1", dockWidth = dockWidth)

        val pillNode = composeRule.onNodeWithTag("tab_tab1", useUnmergedTree = true)
        val bounds = pillNode.fetchSemanticsNode().boundsInRoot
        val pillWidthDp = bounds.width / 3f // density 3.0

        // Adaptive width for "Home" should be compact: >= 80.dp and significantly less than max 162.dp
        assertThat(pillWidthDp).isAtLeast(80f)
        assertThat(pillWidthDp).isLessThan(maxAllowedWidth.value - 20f)
    }

    @Test
    fun webTabWithConciseTitleAndDomain_adaptsWidthSnuglyAroundContent() {
        val dockWidth = 360.dp
        val maxAllowedWidthDp = (dockWidth * 0.45f).value // 162.dp

        // VK with concise title "VK" and concise domain "vk.com"
        val tabs = listOf(
            Tab(id = "tab1", title = "VK", url = "https://vk.com", isActive = true),
            Tab(id = "tab2", title = "Tab 2", url = "https://example.com", isActive = false),
        )
        render(tabs = tabs, activeTabId = "tab1", dockWidth = dockWidth)

        val pillNode = composeRule.onNodeWithTag("tab_tab1", useUnmergedTree = true)
        val bounds = pillNode.fetchSemanticsNode().boundsInRoot
        val pillWidthDp = bounds.width / 3f

        // Should adapt to concise content and be well below maxAllowedWidthDp (162.dp), around 110-120 dp
        assertThat(pillWidthDp).isAtLeast(80f)
        assertThat(pillWidthDp).isLessThan(maxAllowedWidthDp - 30f)
    }

    @Test
    fun webTabWithLongTitle_expandsUpToMaximumWidth() {
        val dockWidth = 360.dp
        val maxAllowedWidthDp = ActiveTabMaxWidth.value // 120.dp, below 45% of the strip (162.dp)

        // X.com with long page title "X. It’s what’s happening / X"
        val fullTitle = "X. It’s what’s happening / X"
        val tabs = listOf(
            Tab(id = "tab1", title = fullTitle, url = "https://x.com", isActive = true),
            Tab(id = "tab2", title = "Tab 2", url = "https://example.com", isActive = false),
        )
        render(tabs = tabs, activeTabId = "tab1", dockWidth = dockWidth)

        val pillNode = composeRule.onNodeWithTag("tab_tab1", useUnmergedTree = true)
        val bounds = pillNode.fetchSemanticsNode().boundsInRoot
        val pillWidthDp = bounds.width / 3f

        // When title is long, the active tab must use available space up to the 120.dp maximum
        assertThat(pillWidthDp).isWithin(2f).of(maxAllowedWidthDp)
    }

    @Test
    fun longTitle_clampedAtMaximumWidth() {
        val dockWidth = 360.dp
        val maxAllowedWidthDp = ActiveTabMaxWidth.value // 120.dp, below 45% of the strip (162.dp)

        val longTitle = "A Very Long Page Title That Definitely Exceeds The Maximum Allowed Tab Width Capsule Limit In Prosto Browser"
        val tabs = listOf(
            Tab(id = "tab1", title = longTitle, url = "https://very-long-domain-name-that-also-exceeds-the-width.example.com", isActive = true),
            Tab(id = "tab2", title = "Tab 2", url = "https://example.com", isActive = false),
        )
        render(tabs = tabs, activeTabId = "tab1", dockWidth = dockWidth)

        val pillNode = composeRule.onNodeWithTag("tab_tab1", useUnmergedTree = true)
        val bounds = pillNode.fetchSemanticsNode().boundsInRoot
        val pillWidthDp = bounds.width / 3f

        // Long title must be capped at the 120.dp maximum
        assertThat(pillWidthDp).isWithin(2f).of(maxAllowedWidthDp)
    }

    @Test
    fun closeButton_isDedicatedVisibleAndClickable() {
        val tabs = listOf(
            Tab(id = "tab1", title = "Short", url = "https://short.com", isActive = true),
            Tab(id = "tab2", title = "Tab 2", url = "https://example.com", isActive = false),
        )
        render(tabs = tabs, activeTabId = "tab1")

        val pillBounds = composeRule.onNodeWithTag("tab_tab1", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val closeBtn = composeRule.onNodeWithContentDescription("Close tab", useUnmergedTree = true)
        val closeBtnBounds = closeBtn.fetchSemanticsNode().boundsInRoot

        // Close button must be placed inside the pill and towards the right edge
        assertThat(closeBtnBounds.right).isAtMost(pillBounds.right)
        assertThat(closeBtnBounds.left).isGreaterThan(pillBounds.left + pillBounds.width * 0.5f)

        // Close button must be clickable and trigger CloseTab event
        closeBtn.performClick()
        assertThat(events).contains(BrowserUiEvent.CloseTab("tab1"))
    }

    @Test
    fun tabSwitch_updatesActiveTabWidthDynamically() {
        val dockWidth = 360.dp
        val longTitle = "A Very Long Page Title That Definitely Exceeds The Maximum Allowed Tab Width Capsule Limit In Prosto Browser"
        val tabLong = Tab(id = "tab1", title = longTitle, url = "https://very-long-domain.example.com", isActive = true)
        val tabShort = Tab(id = "tab2", title = "VK", url = "https://vk.com", isActive = false)
        val tabs = listOf(tabLong, tabShort)

        render(tabs = tabs, activeTabId = "tab1", dockWidth = dockWidth)

        val longPillNode = composeRule.onNodeWithTag("tab_tab1", useUnmergedTree = true)
        val initialLongWidthDp = longPillNode.fetchSemanticsNode().boundsInRoot.width / 3f
        assertThat(initialLongWidthDp).isWithin(2f).of(ActiveTabMaxWidth.value)

        // Switch to short tab
        testUiState.value = BrowserUiState(
            tabs = listOf(tabLong.copy(isActive = false), tabShort.copy(isActive = true)),
            activeTabId = "tab2",
            currentUrl = tabShort.url,
            pageTitle = tabShort.title,
        )
        composeRule.waitForIdle()

        val shortPillNode = composeRule.onNodeWithTag("tab_tab2", useUnmergedTree = true)
        val newShortWidthDp = shortPillNode.fetchSemanticsNode().boundsInRoot.width / 3f

        // The newly selected tab gets the capsule, never wider than the cap
        assertThat(newShortWidthDp).isAtMost(initialLongWidthDp + 1f)
        assertThat(newShortWidthDp).isAtLeast(80f)
    }
}
