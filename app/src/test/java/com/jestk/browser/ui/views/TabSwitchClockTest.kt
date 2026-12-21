package com.jestk.browser.ui.views

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.TabSwitchAnimation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

/** PRO-399: the exit animation shows its whole motion. */
@RunWith(RobolectricTestRunner::class)
class TabSwitchClockTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun firstMotionFractions(): List<Float> = ShadowLog.getLogsForTag(TAB_SWITCH_LOG_TAG)
        .mapNotNull { it.msg.substringAfter("first motion at fraction=", "").toFloatOrNull() }

    @Test
    fun theClockWaitsForTheCardToBeDrawnAndStartsFromTheBeginning() {
        ShadowLog.clear()
        composeRule.mainClock.autoAdvance = false
        val state = TabSwitchPageTransitionState()
        state.frame = TabSwitchExitFrame(
            Bitmap.createBitmap(10, 20, Bitmap.Config.ARGB_8888),
            TabSwitchExitDirection.SlideLeft,
            TabSwitchAnimation.CARD,
        )
        composeRule.setContent {
            TabSwitchPageOverlay(state, rememberGraphicsLayer(), homeVisible = false, homeOffset = { Offset.Zero })
        }

        // Two frames for the card to reach the screen and one that starts the clock at 0.
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        assertThat(firstMotionFractions()).isEmpty()

        composeRule.mainClock.advanceTimeBy(TabSwitchTransitionSpec.DURATION_MS * 2L)
        assertThat(firstMotionFractions()).hasSize(1)
        assertThat(firstMotionFractions().single()).isAtMost(0.15f)
        assertThat(state.frame).isNull()
    }

    @Test
    fun theFadeRunsItsOwnDurationAndThenDropsTheFrame() {
        ShadowLog.clear()
        composeRule.mainClock.autoAdvance = false
        val state = TabSwitchPageTransitionState()
        state.frame = TabSwitchExitFrame(
            Bitmap.createBitmap(10, 20, Bitmap.Config.ARGB_8888),
            TabSwitchExitDirection.InPlace,
            TabSwitchAnimation.FADE,
        )
        composeRule.setContent {
            TabSwitchPageOverlay(state, rememberGraphicsLayer(), homeVisible = false, homeOffset = { Offset.Zero })
        }

        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.mainClock.advanceTimeBy(TabSwitchTransitionSpec.FADE_DURATION_MS * 2L)
        assertThat(firstMotionFractions()).hasSize(1)
        assertThat(state.frame).isNull()
    }

    @Test
    fun aTickOfTheAnimationRecomposesNothing() {
        var progress by mutableFloatStateOf(0f)
        var pageCompositions = 0
        composeRule.setContent {
            TabSwitchPageOverlayFrame({ progress }, TabSwitchExitDirection.SlideLeft) { pageModifier ->
                pageCompositions++
                Box(pageModifier)
            }
        }
        composeRule.waitForIdle()

        progress = 0.5f
        composeRule.waitForIdle()

        assertThat(pageCompositions).isEqualTo(1)
    }
}
