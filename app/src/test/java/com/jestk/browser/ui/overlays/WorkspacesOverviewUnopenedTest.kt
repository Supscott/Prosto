package com.jestk.browser.ui.overlays

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.ui.app.AppOverlays
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The dock composes the overview at the pull's threshold, and the pull may still end without opening it. A touch
 * meanwhile used to leave the page a small card with no dock and no carousel around it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkspacesOverviewUnopenedTest {
    @get:Rule
    val rule = createComposeRule()

    private val switcher = WorkspaceSwitcherState()
    private var prepared by mutableStateOf(true)
    private var state by mutableStateOf(BrowserUiState())
    private var pageTaps = 0

    private fun show() {
        rule.setContent {
            JestkBrowserTheme {
                // As in JestkApp: any close leaves the page at full screen.
                LaunchedEffect(state.isWorkspacesOverviewVisible) {
                    if (!state.isWorkspacesOverviewVisible) switcher.reset()
                }
                Box(Modifier.fillMaxSize().testTag("root")) {
                    Box(Modifier.fillMaxSize().clickable { pageTaps++ })
                    AppOverlays(state, {}, switcher) { prepared }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun shortSwipeOverThePreparedOverviewLeavesThePageFullScreen() {
        show()
        rule.onNodeWithTag("root").performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, 12f), delayMillis = 50) }
            up()
        }
        rule.waitForIdle()
        prepared = false
        rule.waitForIdle()

        assertThat(switcher.progress.value).isEqualTo(0f)
    }

    @Test
    fun overviewLeavingUnderTheFingerLeavesThePageFullScreen() {
        show()
        rule.onNodeWithTag("root").performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(0f, 12f), delayMillis = 50) }
        }
        prepared = false
        rule.waitForIdle()

        assertThat(switcher.progress.value).isEqualTo(0f)
    }

    @Test
    fun preparedOverviewLetsTouchesThrough() {
        show()
        rule.onNodeWithTag("root").performTouchInput { click(center) }
        rule.waitForIdle()

        assertThat(pageTaps).isEqualTo(1)
    }

    @Test
    fun dragThatOutlivesTheOpenOverviewLeavesThePageFullScreen() {
        prepared = false
        state = BrowserUiState(activeOverlay = OverlayType.WORKSPACES)
        show()
        assertThat(switcher.progress.value).isEqualTo(1f)
        rule.onNodeWithTag("root").performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(0f, 12f), delayMillis = 50) }
        }
        rule.waitForIdle()
        assertThat(switcher.progress.value).isLessThan(1f)

        // Something else closes it (a link from another app), and the finger moves on while the screen fades.
        rule.mainClock.autoAdvance = false
        state = BrowserUiState()
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithTag("root").performTouchInput {
            repeat(2) { moveBy(Offset(0f, 12f), delayMillis = 16) }
            up()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertThat(switcher.progress.value).isEqualTo(0f)
    }
}
