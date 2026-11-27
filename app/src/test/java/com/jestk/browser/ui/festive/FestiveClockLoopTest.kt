package com.jestk.browser.ui.festive

import androidx.activity.ComponentActivity
import androidx.compose.runtime.State
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** PRO-181: the festive clocks tick at the dock's 20 fps, never busy-loop, and stay off when told to. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FestiveClockLoopTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun dockClockTicksAtMostTwentyOneTimesPerSecond() = runTest {
        var ticks = 0
        val job = launch { runFestiveClock(DOCK_FRAME_INTERVAL_MILLIS, 0L, { currentTime }) { ticks++ } }
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        job.cancel()

        assertThat(ticks).isAtLeast(19)
        assertThat(ticks).isAtMost(21)
    }

    @Test
    fun zeroIntervalIsFlooredSoTheLoopNeverSpins() = runTest {
        var ticks = 0
        val job = launch { runFestiveClock(0L, 0L, { currentTime }) { ticks++ } }
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        job.cancel()

        assertThat(ticks).isAtMost(1_000 / MIN_CLOCK_TICK_MILLIS.toInt() + 1)
    }

    @Test
    fun clockReportsElapsedTimeAndContinuesFromTheStartOffset() = runTest {
        val seen = mutableListOf<Long>()
        val job = launch { runFestiveClock(50L, 4_000L, { currentTime }) { seen += it } }
        runCurrent()
        advanceTimeBy(200)
        runCurrent()
        job.cancel()

        assertThat(seen).containsExactly(4_050L, 4_100L, 4_150L, 4_200L).inOrder()
    }

    @Test
    fun clockStaysAtZeroWhileNotRunning() {
        lateinit var clock: State<Long>
        composeRule.setContent {
            clock = rememberFestiveClock(frozenTimeMillis = null, frameIntervalMillis = 50L, motionAllowed = true, running = false)
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        assertThat(clock.value).isEqualTo(0L)
    }

    @Test
    fun clockStaysAtZeroWithoutMotion() {
        lateinit var clock: State<Long>
        composeRule.setContent {
            clock = rememberFestiveClock(frozenTimeMillis = null, frameIntervalMillis = 50L, motionAllowed = false, running = true)
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        assertThat(clock.value).isEqualTo(0L)
    }
}
