package com.jestk.browser.ui.festive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * PRO-181: the whole festive tree (dock snow, home snow, garland) ticks on ONE 20 Hz clock. Every
 * clock loop reads its time source from [LocalFestiveUptime] exactly once at the start and once per
 * tick, so the number of reads in a simulated second counts the ticks of every loop in the tree: two
 * unsynchronised loops (the dock clock plus a home snow clock, ~38 fps on the phone) read twice as often.
 */
@RunWith(RobolectricTestRunner::class)
class FestiveTickRateTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var reads = 0

    private val countingUptime: () -> Long = { 7L * ++reads }

    @Composable
    private fun FestiveTree(state: FestiveState, homeShown: Boolean) {
        CompositionLocalProvider(LocalFestiveUptime provides countingUptime, LocalFestiveState provides state) {
            CompositionLocalProvider(LocalFestiveClock provides rememberFestiveClock(state)) {
                Box(Modifier.size(300.dp, 600.dp)) {
                    if (homeShown) FestiveHomeSnow()
                    FestiveDockSnow(Modifier.align(Alignment.TopStart))
                    Box(Modifier.align(Alignment.BottomCenter).size(200.dp, 40.dp).festiveGarland())
                }
            }
        }
    }

    private fun ticksPerSecond(state: FestiveState, homeShown: Boolean): Int {
        reads = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { FestiveTree(state, homeShown) }
        composeRule.mainClock.advanceTimeBy(1_000)
        // The first read of a loop is its origin, not a tick.
        return reads - 1
    }

    private val active = FestiveState(inSeason = true, enabled = true, motionAllowed = true)

    @Test
    fun pageShownTicksAtMostTwentyOneTimesPerSecond() {
        val ticks = ticksPerSecond(active, homeShown = false)

        assertThat(ticks).isAtLeast(18)
        assertThat(ticks).isAtMost(21)
    }

    @Test
    fun homeShownTicksAtMostTwentyOneTimesPerSecond() {
        val ticks = ticksPerSecond(active, homeShown = true)

        assertThat(ticks).isAtLeast(18)
        assertThat(ticks).isAtMost(21)
    }

    @Test
    fun noClockRunsWhileTheThemeIsOff() {
        assertThat(ticksPerSecond(FestiveState(inSeason = true, enabled = false, motionAllowed = true), homeShown = true)).isEqualTo(-1)
    }

    @Test
    fun noClockRunsWhileMotionIsReduced() {
        assertThat(ticksPerSecond(FestiveState(inSeason = true, enabled = true, motionAllowed = false), homeShown = true)).isEqualTo(-1)
    }
}
