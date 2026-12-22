package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.DockCapsuleHeight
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
class TabStripNewTabShotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testVibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val uiState = mutableStateOf(BrowserUiState())

    private fun render(siteTabs: Int, layout: DockLayout = DockLayout.TAB_PILL) {
        val tabs = (1..siteTabs).map { Tab(id = "tab$it", title = "Site $it", url = "https://site$it.example") }
        uiState.value = BrowserUiState(
            tabs = tabs,
            activeTabId = tabs.last().id,
            currentUrl = tabs.last().url,
            pageTitle = tabs.last().title,
            settings = BrowserSettings(dockLayout = layout),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides testVibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.width(345.dp).height(DockCapsuleHeight).testTag("row")) {
                        TabStripRow(uiState = uiState.value, onEvent = ::onEvent)
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** What the view model does with "+": a new Home tab at the end, active. */
    private fun onEvent(event: BrowserUiEvent) {
        if (event !is BrowserUiEvent.OpenNewTab) return
        val state = uiState.value
        uiState.value = state.copy(
            tabs = state.tabs + Tab(id = "new", title = "", url = ""),
            activeTabId = "new",
            currentUrl = "",
            pageTitle = "",
        )
    }

    private fun backdrops() = composeRule.onAllNodes(hasTestTag("new_tab_shot")).fetchSemanticsNodes().size

    private fun shoot(siteTabs: Int, layout: DockLayout = DockLayout.TAB_PILL) {
        render(siteTabs, layout)
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("dock_add_tab_button").performClick()
        composeRule.mainClock.advanceTimeBy(160)
        assertThat(backdrops()).isEqualTo(1)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun plusShootsABackdropThatIsGoneOnceTheHomePillStandsBeforeThePlus() {
        shoot(siteTabs = 8)

        assertThat(backdrops()).isEqualTo(0)
        val pill = composeRule.onNodeWithTag("tab_new", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val plus = composeRule.onNodeWithTag("dock_add_tab_button").fetchSemanticsNode().boundsInRoot
        assertThat(pill.right).isWithin(3f).of(plus.left - 4 * 3f)
    }

    @Test
    fun withFewTabsTheShotLandsRightAfterThem() {
        shoot(siteTabs = 1)

        assertThat(backdrops()).isEqualTo(0)
        val pill = composeRule.onNodeWithTag("tab_new", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(pill.left).isWithin(3f).of((40 + 4) * 3f)
    }

    @Test
    fun withAnAddressBarTheShotLandsAsACircle() {
        shoot(siteTabs = 1, layout = DockLayout.ADDRESS_TOP)

        assertThat(backdrops()).isEqualTo(0)
        val circle = composeRule.onNodeWithTag("tab_new", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(circle.width).isWithin(1f).of(40 * 3f)
    }

    @Test
    fun anOverflowingStripLandsTheShotBeforeThePlus() {
        assertThat(shotTargetStart(itemStartPx = 900, stripWidthPx = 900f, pinnedWidthPx = 132f, targetWidthPx = 360f))
            .isEqualTo(408f)
        assertThat(shotTargetStart(itemStartPx = null, stripWidthPx = 900f, pinnedWidthPx = 132f, targetWidthPx = 360f))
            .isEqualTo(408f)
        assertThat(shotTargetStart(itemStartPx = 132, stripWidthPx = 900f, pinnedWidthPx = 132f, targetWidthPx = 360f))
            .isEqualTo(132f)
    }
}
