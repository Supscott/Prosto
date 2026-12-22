package com.jestk.browser.ui.overlays

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeSearchField
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchOpenTransitionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val homeField = Rect(16f, 900f, 704f, 996f)

    @Test
    fun origin_isFreshOnlyRightAfterTheTap() {
        var clock = 1_000L
        val origin = SearchOpenOrigin { clock }
        assertThat(origin.fresh()).isNull()

        origin.publish(homeField)
        clock += 500
        assertThat(origin.fresh()).isEqualTo(homeField)

        clock += 2_000
        assertThat(origin.fresh()).isNull()
    }

    @Test
    fun origin_clearForgetsTheTap() {
        val origin = SearchOpenOrigin { 0L }
        origin.publish(homeField)

        origin.clear()

        assertThat(origin.fresh()).isNull()
    }

    @Test
    fun capsuleAlpha_fadesInWhileTheFieldNarrows() {
        assertThat(capsuleAlpha(0f)).isEqualTo(0f)
        assertThat(capsuleAlpha(0.15f)).isEqualTo(0f)
        assertThat(capsuleAlpha(0.45f)).isWithin(1e-4f).of(0.5f)
        assertThat(capsuleAlpha(0.75f)).isEqualTo(1f)
        assertThat(capsuleAlpha(1f)).isEqualTo(1f)
    }

    @Test
    fun shrinkFirstStep_continuesTheSameSpringOneFrameLater() {
        val spec = spring(dampingRatio = 0.8f, stiffness = 300f, visibilityThreshold = 0.002f)
        val (value, velocity) = shrinkFirstStep()
        val whole = TargetBasedAnimation(spec, Float.VectorConverter, 0f, 1f)
        val continued = TargetBasedAnimation(spec, Float.VectorConverter, value, 1f, velocity)

        assertThat(value).isGreaterThan(0.01f)
        assertThat(value).isLessThan(0.1f)
        for (frame in 0..40) {
            val nanos = frame * 16_000_000L
            assertThat(continued.getValueFromNanos(nanos)).isWithin(1e-3f).of(whole.getValueFromNanos(nanos + 16_000_000L))
        }
    }

    // The overlay's capsule rests at the bottom (80 px tall) and holds a 48 px field 12 px below its top.
    private val restingCapsule = Rect(16f, 1250f, 704f, 1330f)
    private val restingPill = Rect(150f, 1262f, 690f, 1310f)

    private fun animation(
        keyboardRise: Float = 0f,
        shrunk: Float = 0f,
    ): SearchOpenAnimation =
        SearchOpenAnimation(homeField).apply {
            val bottomCapsule = this@SearchOpenTransitionTest.restingCapsule
            restingCapsule = bottomCapsule
            capsule = bottomCapsule.translate(0f, -keyboardRise)
            pill = this@SearchOpenTransitionTest.restingPill.translate(0f, -keyboardRise)
            runBlocking { shrink.snapTo(shrunk) }
        }

    @Test
    fun startsOnTheHomeField_beforeAnythingMoves() {
        val open = animation()

        assertThat(open.pillRect()).isEqualTo(homeField)
    }

    @Test
    fun firstStep_narrowsInPlaceAndTheCapsuleSitsOnTheHomeFieldsCentreLine() {
        val open = animation(shrunk = 1f)

        // The capsule is centred on the Home field (centre line 948) and the field sits in it.
        assertThat(open.capsuleRect()).isEqualTo(Rect(16f, 908f, 704f, 988f))
        assertThat(open.pillRect()).isEqualTo(restingPill.translate(0f, 908f - 1250f))
    }

    @Test
    fun secondStep_followsTheKeyboardAndLandsOnTheRealCapsule() {
        // The keyboard is 350 px tall: the capsule rises from 1250 to 900 with it.
        fun capsuleTop(keyboard: Float): Float {
            val open = animation(keyboardRise = 350f * keyboard, shrunk = 1f)
            open.keyboard = keyboard
            return open.capsuleRect()!!.top
        }

        val start = capsuleTop(0f)
        val middle = capsuleTop(0.5f)
        val end = capsuleTop(1f)

        assertThat(start).isEqualTo(908f)
        assertThat(end).isEqualTo(900f)
        assertThat(middle).isAtMost(start)
        assertThat(middle).isAtLeast(end)
    }

    @Test
    fun atTheEnd_theGhostFieldIsTheRealFieldExactly() {
        val open = animation(keyboardRise = 350f, shrunk = 1f)
        open.keyboard = 1f

        assertThat(open.pillRect()).isEqualTo(restingPill.translate(0f, -350f))
    }

    @Test
    fun atTheEnd_theGhostsHintIsWhereTheRealOneIs() {
        val engine = BrowserUiState().searchEngines.first()
        composeRule.setContent {
            Box {
                HomeSearchField(engineName = engine.displayName, onClick = null, modifier = Modifier.size(300.dp, 48.dp), toPill = 1f)
                HeroSearchInputField(
                    textFieldValue = TextFieldValue(""),
                    onValueChange = {},
                    searchEngine = engine,
                    focusRequester = remember { FocusRequester() },
                    onSubmit = {},
                    onClear = {},
                    onVoiceResult = {},
                    modifier = Modifier.size(300.dp, 48.dp),
                )
            }
        }

        val (ghost, real) =
            composeRule
                .onAllNodesWithText(engine.displayName, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .map { it.boundsInRoot }

        assertThat(ghost.left).isEqualTo(real.left)
        assertThat(ghost.center.y).isWithin(1f).of(real.center.y)
    }

    @Test
    fun noFreshTap_meansNoAnimation() {
        var open: SearchOpenAnimation? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalSearchOpenOrigin provides SearchOpenOrigin()) {
                open = rememberSearchOpenAnimation()
            }
        }

        assertThat(open).isNull()
    }

    @Test
    fun freshTap_flies_thenLandsAndIsForgottenOnLeaving() {
        val origin = SearchOpenOrigin()
        origin.publish(homeField)
        var open: SearchOpenAnimation? = null
        var shown by mutableStateOf(true)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalSearchOpenOrigin provides origin) {
                if (shown) open = rememberSearchOpenAnimation()
            }
        }

        composeRule.mainClock.advanceTimeBy(100)
        assertThat(open).isNotNull()
        assertThat(open!!.landed).isFalse()
        assertThat(open!!.pillRect()).isEqualTo(homeField)

        composeRule.mainClock.advanceTimeBy(3_000)
        assertThat(open!!.landed).isTrue()

        composeRule.mainClock.autoAdvance = true
        composeRule.runOnIdle { shown = false }
        composeRule.waitForIdle()
        assertThat(origin.fresh()).isNull()
    }
}
