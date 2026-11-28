package com.jestk.browser.ui.festive

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** PRO-245: the ornament shape picked from a tab id. Robolectric only supplies the graphics classes. */
@RunWith(RobolectricTestRunner::class)
class OrnamentShapePickTest {
    private val seeds = (0 until 1000).map { "tab-$it".hashCode() }

    @Test
    fun sameSeed_alwaysGivesTheSameShape() {
        assertThat(seeds.map(::ornamentShapeFor)).isEqualTo(seeds.map(::ornamentShapeFor))
    }

    @Test
    fun weights_coverEveryShapeAndAddUpToAHundred() {
        assertThat(OrnamentShapeWeights.keys).containsExactlyElementsIn(OrnamentShape.entries)
        assertThat(OrnamentShapeWeights.values.sum()).isEqualTo(100)
    }

    @Test
    fun shares_areWithinFourPointsOfTheWeights() {
        val counts = seeds.groupingBy(::ornamentShapeFor).eachCount()

        for ((shape, weight) in OrnamentShapeWeights) {
            val percent = counts.getOrDefault(shape, 0) / 10f
            assertThat(percent).isWithin(4f).of(weight.toFloat())
        }
    }

    @Test
    fun shape_isIndependentOfTheCapTilt() {
        val tiltsByShape = seeds.groupBy(::ornamentShapeFor, ::ornamentCapAngle)

        for (tilts in tiltsByShape.values) {
            assertThat(tilts.count { it < -10f }).isGreaterThan(tilts.size / 5)
            assertThat(tilts.count { it > 10f }).isGreaterThan(tilts.size / 5)
        }
    }
}
