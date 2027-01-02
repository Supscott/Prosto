package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AddressBarSwipeStepTest {
    private fun step(drag: Float, velocity: Float = 0f) =
        addressBarSwipeStep(drag, velocity, switchPx = 150f, flingPx = 1000f, flingMinPx = 40f)

    @Test
    fun aLongDragSwitchesAgainstTheFingersWay() {
        assertThat(step(-200f)).isEqualTo(1)
        assertThat(step(200f)).isEqualTo(-1)
        assertThat(step(-100f)).isEqualTo(0)
    }

    @Test
    fun aFlingNeedsLessWay() {
        assertThat(step(-60f, velocity = -2000f)).isEqualTo(1)
        assertThat(step(-20f, velocity = -2000f)).isEqualTo(0)
    }

    @Test
    fun aFlingBackTakesTheSwipeBack() {
        assertThat(step(-200f, velocity = 2000f)).isEqualTo(0)
    }
}
