package com.jestk.browser.ui.views

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** PRO-211: the card shadow is soft, symmetric, and only a couple of dp lower than the card. */
class TabSwitchCardShadowTest {
    private val steps = TabSwitchTransitionSpec.SHADOW_STEPS
    private val peak = TabSwitchTransitionSpec.SHADOW_ALPHA

    @Test
    fun layersStackToThePeakAtTheCardEdge() {
        val total = (1..steps).sumOf { cardShadowLayerAlpha(it, steps, peak).toDouble() }

        assertThat(total).isWithin(1e-4).of(peak.toDouble())
    }

    @Test
    fun innerLayersAreDarkerSoTheShadowFadesOut() {
        val alphas = (1..steps).map { cardShadowLayerAlpha(it, steps, peak) }

        assertThat(alphas.all { it > 0f }).isTrue()
        assertThat(alphas).isInOrder(Comparator<Float> { a, b -> b.compareTo(a) })
    }

    @Test
    fun shadowIsOffsetDownByAtMostTwoDp() {
        assertThat(TabSwitchTransitionSpec.SHADOW_OFFSET_DP).isAtMost(2f)
    }
}
