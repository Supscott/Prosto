package com.jestk.browser.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** APP-605: the shape of the motion specs, and that nothing of them is left with the system's animations turned off. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class MotionTest {
    private object AnimationsOff : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule
    val composeRule = createComposeRule(effectContext = AnimationsOff)

    private fun TweenSpec<Float>.progressAtHalfTime() = easing.transform(0.5f)

    @Test
    fun whatComesSlowsDownAndWhatGoesSpeedsUpAndIsShorter() {
        for ((enter, exit) in listOf(Motion.enter<Float>() to Motion.exit<Float>(), Motion.enterScreen<Float>() to Motion.exitScreen<Float>())) {
            assertThat(enter.progressAtHalfTime()).isGreaterThan(0.75f)
            assertThat(exit.progressAtHalfTime()).isLessThan(0.5f)
            assertThat(exit.durationMillis).isLessThan(enter.durationMillis)
        }
    }

    @Test
    fun withAnimationsOffEveryTransitionEndsAtOnce() {
        val transitions: List<Pair<EnterTransition, ExitTransition>> = listOf(
            Motion.PillEnter to Motion.PillExit,
            Motion.CardEnter to Motion.CardExit,
            Motion.HintEnter to Motion.HintExit,
            Motion.screenEnter() to Motion.screenExit(),
        )
        var shown by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            transitions.forEachIndexed { index, (enter, exit) ->
                AnimatedVisibility(shown, enter = enter, exit = exit) { Box(Modifier.size(40.dp).testTag("box$index")) }
            }
        }

        composeRule.runOnIdle { shown = true }
        runFrames()
        transitions.indices.forEach { composeRule.onNodeWithTag("box$it").assertTopPositionInRootIsEqualTo(0.dp) }

        composeRule.runOnIdle { shown = false }
        runFrames()
        transitions.indices.forEach { composeRule.onNodeWithTag("box$it").assertDoesNotExist() }
    }

    /** Composition, the animation's start, its end, and the removal of what has left: 64 ms, less than any of the transitions. */
    private fun runFrames() = repeat(4) {
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
    }
}
