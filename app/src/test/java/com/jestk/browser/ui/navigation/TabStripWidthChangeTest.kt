package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A rotation changes the dock's width without recreating the Activity (`configChanges`). The strip then
 * keeps its scroll offset, which the wider landscape strip clamps to the start, so the active pill must be
 * brought back into view when the width changes (PRO-491).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TabStripWidthChangeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val noVibration = object : VibrationFeedback {
        override fun tick() = Unit
        override fun confirm() = Unit
    }

    private var stripWidthDp by mutableStateOf(360)

    private fun render() {
        val tabs = (1..10).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com", isActive = it == 10) }
        val state = BrowserUiState(tabs = tabs, activeTabId = "tab10", currentUrl = "https://example10.com", pageTitle = "Tab 10")
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides noVibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.requiredWidth(stripWidthDp.dp).height(DockCapsuleHeight)) {
                        TabStripRow(uiState = state, onEvent = {})
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(2_000)
    }

    private fun assertActivePillInView() {
        val strip = composeRule.onNodeWithTag("dock_tab_strip", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val pill = composeRule.onAllNodesWithTag("tab_tab10", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
        assertThat(pill).isNotNull()
        val bounds = pill!!.boundsInRoot
        assertThat(bounds.width).isGreaterThan(0f)
        assertThat(bounds.left).isAtLeast(strip.left - 1f)
        assertThat(bounds.right).isAtMost(strip.right + 1f)
    }

    @Test
    fun activePill_staysInView_afterTheStripGrowsAndShrinksAgain() {
        render()
        assertActivePillInView()

        composeRule.runOnUiThread { stripWidthDp = 800; Snapshot.sendApplyNotifications() }
        composeRule.mainClock.advanceTimeBy(2_000)
        assertActivePillInView()

        composeRule.runOnUiThread { stripWidthDp = 360; Snapshot.sendApplyNotifications() }
        composeRule.mainClock.advanceTimeBy(2_000)
        assertActivePillInView()
    }
}
