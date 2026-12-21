package com.jestk.browser.ui.overlays

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.truth.Truth.assertThat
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
    fun capsuleAlpha_waitsForTheFieldThenFadesIn() {
        assertThat(capsuleAlpha(0f)).isEqualTo(0f)
        assertThat(capsuleAlpha(0.3f)).isEqualTo(0f)
        assertThat(capsuleAlpha(0.65f)).isWithin(1e-4f).of(0.5f)
        assertThat(capsuleAlpha(1f)).isEqualTo(1f)
    }

    @Test
    fun flight_startsOnTheHomeFieldAndEndsOnThePill() {
        val pill = Rect(150f, 1300f, 690f, 1348f)
        val first = lerp(homeField, pill, 0f)
        val last = lerp(homeField, pill, 1f)

        assertThat(first).isEqualTo(homeField)
        assertThat(last).isEqualTo(pill)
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
        assertThat(open!!.current()).isEqualTo(homeField)

        composeRule.mainClock.advanceTimeBy(SearchOpenMillis.toLong() + 100)
        assertThat(open!!.landed).isTrue()

        composeRule.mainClock.autoAdvance = true
        composeRule.runOnIdle { shown = false }
        composeRule.waitForIdle()
        assertThat(origin.fresh()).isNull()
    }
}
