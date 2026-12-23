package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The active pill that grows after the strip has scrolled to it must not stay under the "+" button. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabStripActiveTabInViewTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val tabs = (1..12).map { Tab(id = "tab$it", title = "T", url = "https://e$it.io") }
    private val uiState = mutableStateOf(BrowserUiState(tabs = tabs, activeTabId = "tab12", currentUrl = "https://e12.io", pageTitle = "T"))
    private val collapse = mutableFloatStateOf(0f)

    private fun render() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                    Box(Modifier.width(360.dp).height(50.dp).fillMaxWidth()) {
                        TabStripRow(uiState = uiState.value, onEvent = {}, collapse = { collapse.floatValue })
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun titleArrives(id: String) {
        val title = "A page title long enough to widen the pill"
        uiState.value = uiState.value.copy(
            tabs = uiState.value.tabs.map { if (it.id == id) it.copy(title = title) else it },
            pageTitle = title,
        )
        composeRule.waitForIdle()
    }

    private fun bounds(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun assertPillClearOfTheAddButton(id: String) {
        val pill = bounds("tab_$id")
        assertThat(pill.width).isGreaterThan(bounds("dock_add_tab_button").width)
        assertThat(pill.right).isAtMost(bounds("dock_add_tab_button").left + 1f)
    }

    @Test
    fun aTitleThatArrivesLate_leavesTheLastPillClearOfTheAddButton() {
        render()

        titleArrives("tab12")

        assertPillClearOfTheAddButton("tab12")
    }

    @Test
    fun aPillThatOpensAgainAfterTheDockWasRaised_isClearOfTheAddButton() {
        render()
        titleArrives("tab12")
        collapse.floatValue = 1f
        composeRule.waitForIdle()
        uiState.value = uiState.value.copy(activeTabId = "tab11", currentUrl = "https://e11.io", pageTitle = "T")
        composeRule.waitForIdle()
        titleArrives("tab11")

        collapse.floatValue = 0f
        composeRule.waitForIdle()

        assertPillClearOfTheAddButton("tab11")
    }

    @Test
    fun aStripTheUserScrolled_staysWhereItIsWhenThePillGrows() {
        render()
        composeRule.onNodeWithTag("dock_tab_strip").performTouchInput {
            swipeRight(startX = 20.dp.toPx(), endX = 80.dp.toPx(), durationMillis = 1000)
        }
        composeRule.waitForIdle()
        val before = bounds("tab_tab12").left

        titleArrives("tab12")

        assertThat(bounds("tab_tab12").left).isWithin(1f).of(before)
    }
}
