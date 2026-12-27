package com.jestk.browser.ui.skin

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.festive.LocalFestiveUptime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SkinMotionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var reads = 0
    private var time: State<Long>? = null

    private val owner =
        object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }

    private fun setContent(enabled: Boolean = true) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        composeRule.setContent {
            CompositionLocalProvider(LocalFestiveUptime provides { 100L * ++reads }, LocalLifecycleOwner provides owner) {
                time = rememberSkinTime(100L, enabled)
            }
        }
    }

    private fun readsDuring(millis: Long): Int {
        val before = reads
        composeRule.mainClock.advanceTimeBy(millis)
        return reads - before
    }

    @Test
    fun runsInTheForegroundAndStopsInTheBackground() {
        setContent()
        assertThat(readsDuring(1_000)).isAtLeast(8)

        composeRule.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        readsDuring(200)
        assertThat(readsDuring(1_000)).isEqualTo(0)
    }

    @Test
    fun standsStillWithAnimationsOff() {
        Settings.Global.putFloat(composeRule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setContent()

        assertThat(readsDuring(1_000)).isEqualTo(0)
        assertThat(time?.value).isEqualTo(0L)
    }

    @Test
    fun standsStillInPowerSaving() {
        val power = composeRule.activity.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(power).setIsPowerSaveMode(true)
        setContent()

        assertThat(readsDuring(1_000)).isEqualTo(0)
    }

    @Test
    fun standsStillWhereMotionIsNotWanted() {
        setContent(enabled = false)

        assertThat(readsDuring(1_000)).isEqualTo(0)
    }

    @Test
    fun atRestStarsShineCloudsStayAndTheCursorShows() {
        assertThat(twinkleAlpha(0)).isEqualTo(1f)
        assertThat(driftUnits(0)).isEqualTo(0f)
        assertThat(isCursorShown(0)).isTrue()
    }

    @Test
    fun starsDimAndCloudsGoThereAndBack() {
        assertThat(twinkleAlpha(1_800)).isWithin(0.001f).of(0.15f)
        assertThat(driftUnits(9_000)).isEqualTo(24f)
        assertThat(driftUnits(16_500)).isEqualTo(4f)
        assertThat(driftUnits(18_000)).isEqualTo(0f)
        assertThat(isCursorShown(500)).isFalse()
        assertThat(isCursorShown(1_000)).isTrue()
    }
}
