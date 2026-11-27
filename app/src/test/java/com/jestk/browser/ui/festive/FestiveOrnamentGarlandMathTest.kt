package com.jestk.browser.ui.festive

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/** Pure math of the ornament tilt and the garland; Robolectric only supplies the graphics `Path`. */
@RunWith(RobolectricTestRunner::class)
class FestiveOrnamentGarlandMathTest {
    @Test
    fun capAngle_staysWithinFortyFiveDegrees() {
        val seeds = (0 until 2000).map { UUID.nameUUIDFromBytes("tab$it".toByteArray()).toString().hashCode() }

        val angles = seeds.map(::ornamentCapAngle)

        assertThat(angles.all { it in -45f..45f }).isTrue()
    }

    @Test
    fun capAngle_isStablePerSeedAndSpreadAcrossBothSides() {
        val angles = (0 until 200).map { ornamentCapAngle("tab-$it".hashCode()) }

        assertThat(ornamentCapAngle("abc".hashCode())).isEqualTo(ornamentCapAngle("abc".hashCode()))
        assertThat(angles.count { it < -10f }).isGreaterThan(40)
        assertThat(angles.count { it > 10f }).isGreaterThan(40)
        assertThat(angles.distinct().size).isGreaterThan(150)
    }

    @Test
    fun bulbBrightness_staysBetweenAQuarterAndFull_andActuallyMoves() {
        for (bulb in 0 until 8) {
            val samples = (0L..6000L step 50L).map { bulbBrightness(bulb, it) }

            assertThat(samples.all { it in 0.249f..1.001f }).isTrue()
            assertThat(samples.max()).isGreaterThan(0.95f)
            assertThat(samples.min()).isLessThan(0.3f)
        }
    }

    @Test
    fun bulbBrightness_periodsAreBetweenOneAndAHalfAndThreeSeconds() {
        for (bulb in 0 until 8) {
            val period = (1500L..3000L step 250L).first { bulbBrightness(bulb, 0L) == bulbBrightness(bulb, it) }

            assertThat(period).isIn(1500L..3000L)
        }
    }

    @Test
    fun bulbBrightness_neighboursAreNotInStep() {
        val atSameTime = (0 until 6).map { bulbBrightness(it, 1000L) }

        assertThat(atSameTime.distinct().size).isEqualTo(6)
    }

    @Test
    fun bulbColor_isFixedPerBulbAndFollowsThePalette() {
        assertThat(FestiveColors.bulbColor(0)).isEqualTo(FestiveColors.bulbColor(5))
        assertThat((0 until 5).map { FestiveColors.bulbColor(it) }.distinct()).hasSize(5)
    }

    @Test
    fun geometry_hooksOnTheLowerCornersAndSwagsBetween() {
        val unit = 2.6f
        val width = 128f * unit
        val height = 42f * unit

        val geometry = GarlandGeometry(width, height, unit)

        assertThat(geometry.swags).isEqualTo(3)
        assertThat(geometry.bulbCount).isEqualTo(6)
        // Ends sit on the rounded corners, in the lower half, symmetric about the pill's centre.
        assertThat(geometry.anchorX.first() + geometry.anchorX.last()).isWithin(0.01f).of(width)
        assertThat(geometry.anchorX.first()).isLessThan(21f * unit * 0.5f)
        assertThat(geometry.anchorY.first()).isGreaterThan(height * 0.75f)
        assertThat(geometry.anchorY.first()).isLessThan(height)
        // Bulbs hang over the pill's width, under the top half.
        assertThat(geometry.bulbX.all { it in 0f..width }).isTrue()
        assertThat(geometry.bulbY.all { it > height * 0.75f }).isTrue()
    }

    @Test
    fun geometry_narrowPillGetsTwoSwags() {
        val geometry = GarlandGeometry(90f * 2.6f, 38f * 2.6f, 2.6f)

        assertThat(geometry.swags).isEqualTo(2)
        assertThat(geometry.bulbCount).isEqualTo(4)
    }
}
