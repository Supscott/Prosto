package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.app.AppOverlays
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The open overview while a finger, the back button or the state changes under its transition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkspacesOverviewInterruptedTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val switcher = WorkspaceSwitcherState()
    private val events = mutableListOf<BrowserUiEvent>()
    private var state by mutableStateOf(
        BrowserUiState(
            workspaces = Workspace.DEFAULT_WORKSPACES,
            activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
            activeOverlay = OverlayType.WORKSPACES,
        ),
    )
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
                    AppOverlays(state, ::onEvent, switcher)
                }
            }
        }
    }

    private fun onEvent(event: BrowserUiEvent) {
        events += event
        if (event == BrowserUiEvent.CloseWorkspacesOverview) state = state.copy(activeOverlay = OverlayType.NONE)
    }

    @Test
    fun backWhileAFingerHoldsTheCarouselStillCloses() {
        show()
        rule.waitForIdle()
        rule.onNodeWithTag("root").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-width * 0.07f, 0f), delayMillis = 32) }
        }
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        assertThat(events).containsExactly(BrowserUiEvent.CloseWorkspacesOverview)
        assertThat(switcher.progress.value).isEqualTo(0f)
    }

    @Test
    fun pickedWorkspaceThatBecomesActiveMeanwhileCloses() {
        show()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("workspace_card_${Workspace.DEFAULT_WORK_ID}").performTouchInput {
            click(Offset(3f, centerY))
        }
        rule.mainClock.advanceTimeBy(100)
        state = state.copy(activeWorkspaceId = Workspace.DEFAULT_WORK_ID)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertThat(events).containsExactly(BrowserUiEvent.CloseWorkspacesOverview)
    }

    @Test
    fun swipeDownDuringTheOpeningGoesOnFromWhereThePageIs() {
        rule.mainClock.autoAdvance = false
        show()
        rule.mainClock.advanceTimeBy(96)
        val opened = switcher.progress.value
        assertThat(opened).isGreaterThan(0f)
        assertThat(opened).isLessThan(0.8f)
        rule.onNodeWithTag("root").performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(0f, 12f), delayMillis = 0) }
        }
        rule.mainClock.advanceTimeByFrame()

        assertThat(switcher.progress.value).isAtMost(opened)
    }

    @Test
    fun touchRightAfterTheCloseReachesThePage() {
        show()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeUntil { events.isNotEmpty() }
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithTag("root").performTouchInput { click(center) }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertThat(pageTaps).isEqualTo(1)
    }

    @Test
    fun overviewReopenedBeforeItsExitEndsClosesAgain() {
        show()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeUntil { events.isNotEmpty() }
        rule.mainClock.advanceTimeBy(48)
        state = state.copy(activeOverlay = OverlayType.WORKSPACES)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertThat(switcher.progress.value).isEqualTo(1f)
        events.clear()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        assertThat(events).containsExactly(BrowserUiEvent.CloseWorkspacesOverview)
    }
}
