package com.jestk.browser.ui.festive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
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

/** PRO-261: the theme fades over 400 ms when switched, and applies at once on load or without motion. */
@RunWith(RobolectricTestRunner::class)
class FestiveFadeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val on = FestiveState(inSeason = true, enabled = true, motionAllowed = true)
    private val off = on.copy(enabled = false)

    private var input by mutableStateOf(FestiveState.Off)
    private var loaded by mutableStateOf(false)

    private var reads = 0
    private val countingUptime: () -> Long = { 7L * ++reads }

    private lateinit var fade: FestiveFade
    private lateinit var clock: FestiveClockState

    /** What each composition of the caller saw: [FestiveState.visible] and the opacity. */
    private val compositions = mutableListOf<Pair<Boolean, Float>>()

    private fun setContent(initial: FestiveState, initiallyLoaded: Boolean = true) {
        input = initial
        loaded = initiallyLoaded
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { CompositionLocalProvider(LocalFestiveUptime provides countingUptime) { FadingTree() } }
        composeRule.mainClock.advanceTimeByFrame()
    }

    /** The wiring of the app root: the fade, the clock behind it and one decoration reading both. */
    @Composable
    private fun FadingTree() {
        val result = rememberFestiveFade(input, loaded)
        val festiveClock = rememberFestiveClock(result.state)
        SideEffect {
            fade = result
            clock = festiveClock
            compositions += result.state.visible to result.alpha.value
        }
        CompositionLocalProvider(
            LocalFestiveState provides result.state,
            LocalFestiveClock provides festiveClock,
            LocalFestiveFade provides result.alpha,
        ) {
            Box(Modifier.size(200.dp, 40.dp).festivePillLift().festiveGarland())
        }
    }

    private fun change(block: () -> Unit) {
        composeRule.runOnUiThread {
            compositions.clear()
            block()
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun advance(millis: Long) = composeRule.mainClock.advanceTimeBy(millis)

    private val alpha: Float get() = composeRule.runOnUiThread { fade.alpha.value }

    @Test
    fun firstLoadWithTheThemeOnShowsItAtOnce() {
        setContent(FestiveState.Off, initiallyLoaded = false)
        assertThat(alpha).isEqualTo(0f)

        change {
            input = on
            loaded = true
        }

        assertThat(alpha).isEqualTo(1f)
        assertThat(compositions.map { it.second }.toSet()).containsExactly(1f)
    }

    @Test
    fun firstLoadWithTheThemeOffNeverShowsIt() {
        setContent(FestiveState.Off, initiallyLoaded = false)

        change {
            input = off
            loaded = true
        }
        advance(500)

        assertThat(compositions.map { it.first }.toSet()).containsExactly(false)
        assertThat(alpha).isEqualTo(0f)
    }

    @Test
    fun switchingOnFadesIn() {
        setContent(off)

        change { input = on }
        advance(200)
        assertThat(alpha).isGreaterThan(0f)
        assertThat(alpha).isLessThan(1f)
        assertThat(fade.state.visible).isTrue()

        advance(250)
        assertThat(alpha).isEqualTo(1f)
    }

    @Test
    fun switchingOffKeepsTheDecorationsUntilTheFadeEnds() {
        setContent(on)

        change { input = off }
        // The very composition that turns the theme off still shows it, at the full value.
        assertThat(compositions.first().first).isTrue()
        advance(300)
        assertThat(fade.state.fadingOut).isTrue()
        assertThat(alpha).isGreaterThan(0f)
        assertThat(alpha).isLessThan(1f)
        assertThat(compositions.map { it.first }.toSet()).containsExactly(true)

        advance(200)
        assertThat(alpha).isEqualTo(0f)
        assertThat(fade.state.visible).isFalse()
    }

    @Test
    fun theCallerDoesNotRecomposeOnEveryFrame() {
        setContent(on)

        change { input = off }
        advance(600)

        // The switch and the end of the fade-out, against some 25 frames of animation.
        assertThat(compositions.size).isAtMost(3)
    }

    @Test
    fun aSecondSwitchContinuesFromTheCurrentValue() {
        setContent(on)
        change { input = off }
        advance(200)
        val reversedAt = alpha
        assertThat(reversedAt).isGreaterThan(0f)
        assertThat(reversedAt).isLessThan(1f)

        change { input = on }

        assertThat(alpha).isWithin(0.15f).of(reversedAt)
        assertThat(compositions.map { it.first }.toSet()).containsExactly(true)
        advance(450)
        assertThat(alpha).isEqualTo(1f)
        assertThat(fade.state.fadingOut).isFalse()
    }

    @Test
    fun theClockKeepsRunningThroughTheFadeOutAndThenStops() {
        setContent(on)
        advance(1_000)
        val before = clock.value
        assertThat(before).isGreaterThan(0L)

        change { input = off }
        advance(300)
        assertThat(clock.value).isGreaterThan(before)

        advance(200)
        val readsAfterFade = reads
        advance(1_000)
        assertThat(reads).isEqualTo(readsAfterFade)
        assertThat(clock.value).isEqualTo(0L)
    }

    @Test
    fun withoutMotionTheThemeSwitchesAtOnce() {
        setContent(on.copy(motionAllowed = false))

        change { input = off.copy(motionAllowed = false) }
        assertThat(compositions.first()).isEqualTo(false to 0f)

        change { input = on.copy(motionAllowed = false) }
        assertThat(compositions.first()).isEqualTo(true to 1f)
    }

    @Test
    fun motionComingBackAfterASwitchReplaysNoFade() {
        setContent(on.copy(motionAllowed = false))
        change { input = off.copy(motionAllowed = false) }

        change { input = off }
        advance(100)

        assertThat(alpha).isEqualTo(0f)
        assertThat(compositions.map { it.first }.toSet()).containsExactly(false)
    }

    @Test
    fun motionTurnedOffDuringAFadeEndsIt() {
        setContent(on)
        change { input = off }
        advance(150)

        change { input = off.copy(motionAllowed = false) }

        assertThat(alpha).isEqualTo(0f)
        assertThat(fade.state.visible).isFalse()
    }
}
