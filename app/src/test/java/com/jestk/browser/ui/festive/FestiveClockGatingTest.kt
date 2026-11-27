package com.jestk.browser.ui.festive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** PRO-225: the app-wide festive clock ticks only while a festive layer is in composition and the app is visible. */
@RunWith(RobolectricTestRunner::class)
class FestiveClockGatingTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var reads = 0
    private var layerShown by mutableStateOf(false)
    private var appVisible by mutableStateOf(true)

    private val countingUptime: () -> Long = { 7L * ++reads }
    private val active = FestiveState(inSeason = true, enabled = true, motionAllowed = true)

    private fun setContent() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalFestiveUptime provides countingUptime, LocalFestiveState provides active) {
                CompositionLocalProvider(LocalFestiveClock provides rememberFestiveClock(active, appVisible)) {
                    if (layerShown) Box(Modifier.size(200.dp, 40.dp).festiveGarland())
                }
            }
        }
    }

    private fun change(block: () -> Unit) {
        composeRule.runOnUiThread {
            block()
            Snapshot.sendApplyNotifications()
        }
    }

    private fun readsDuring(millis: Long): Int {
        val before = reads
        composeRule.mainClock.advanceTimeBy(millis)
        return reads - before
    }

    @Test
    fun clockIdlesWhileNoFestiveLayerIsComposed() {
        setContent()

        assertThat(readsDuring(1_000)).isEqualTo(0)
    }

    @Test
    fun clockTicksOnceALayerAppearsAndIdlesAgainWhenItLeaves() {
        setContent()
        change { layerShown = true }
        assertThat(readsDuring(1_000)).isAtLeast(18)

        change { layerShown = false }
        readsDuring(100)
        assertThat(readsDuring(1_000)).isEqualTo(0)
    }

    @Test
    fun clockIdlesWhileTheAppIsCoveredEvenWithALayerComposed() {
        layerShown = true
        appVisible = false
        setContent()
        assertThat(readsDuring(1_000)).isEqualTo(0)

        change { appVisible = true }
        assertThat(readsDuring(1_000)).isAtLeast(18)
    }
}
