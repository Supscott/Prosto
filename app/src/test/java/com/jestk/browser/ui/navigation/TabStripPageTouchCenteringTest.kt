package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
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

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabStripPageTouchCenteringTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val pagePresses = mutableIntStateOf(0)

    private var pageClicks = 0

    private val uiState = BrowserUiState(
        tabs = (1..20).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") },
        activeTabId = "tab10",
        currentUrl = "https://example10.com",
        pageTitle = "Tab 10",
    )

    private fun render() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                    Column(Modifier.width(360.dp)) {
                        // Stands in for the page: it must still get its own taps.
                        Box(Modifier.fillMaxWidth().height(200.dp).onPagePress { pagePresses.intValue++ }) {
                            Box(Modifier.fillMaxWidth().height(200.dp).testTag("page").clickable { pageClicks++ })
                        }
                        Box(Modifier.fillMaxWidth().height(50.dp)) {
                            TabStripRow(uiState = uiState, onEvent = {}, pagePressCount = { pagePresses.intValue })
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun activeLeft() = composeRule.onNodeWithTag("tab_tab10").fetchSemanticsNode().positionInRoot.x

    private fun pressPage() {
        composeRule.onNodeWithTag("page").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun aPagePressAfterTheUserScrolledTheStrip_centresTheActiveTabAgain() {
        render()
        val centred = activeLeft()
        // Slow and short: no fling, so the active tab stays laid out.
        composeRule.onNodeWithTag("dock_tab_strip").performTouchInput {
            swipeRight(startX = 20.dp.toPx(), endX = 80.dp.toPx(), durationMillis = 1000)
        }
        composeRule.waitForIdle()
        assertThat(activeLeft()).isGreaterThan(centred + 10f)

        pressPage()

        assertThat(activeLeft()).isWithin(1f).of(centred)
        assertThat(pageClicks).isEqualTo(1)
    }

    @Test
    fun aPagePressAfterTheActiveTabWasScrolledOutOfTheStrip_bringsItBack() {
        render()
        val centred = activeLeft()
        repeat(3) {
            composeRule.onNodeWithTag("dock_tab_strip").performTouchInput { swipeRight() }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("tab_tab10").assertDoesNotExist()

        pressPage()

        assertThat(activeLeft()).isWithin(1f).of(centred)
    }

    @Test
    fun aPagePressWithoutAUserScroll_leavesTheStripWhereItIs() {
        render()
        // A programmatic scroll, as the reveal of a background tab is.
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(8)
        composeRule.waitForIdle()
        val before = activeLeft()

        pressPage()

        assertThat(activeLeft()).isEqualTo(before)
    }
}
