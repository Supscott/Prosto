package com.jestk.browser.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DarkIconDetectorTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val clear = 0x00000000

    private fun pixels(vararg runs: Pair<Int, Int>): IntArray =
        runs.flatMap { (color, count) -> List(count) { color } }.toIntArray()

    @Test
    fun blackWithTransparentParts_isBlack() {
        // Faint light edge pixels are below the alpha cut and do not count.
        assertThat(isAlmostBlackIcon(pixels(black to 40, clear to 50, 0x7FFFFFFF to 10))).isTrue()
    }

    @Test
    fun blackWithAWhiteLogo_isNotBlack() {
        assertThat(isAlmostBlackIcon(pixels(black to 70, white to 30))).isFalse()
    }

    @Test
    fun coloured_isNotBlack() {
        // One high channel is enough to be a colour.
        assertThat(isAlmostBlackIcon(pixels(0xFF0000FF.toInt() to 10))).isFalse()
        assertThat(isAlmostBlackIcon(pixels(0xFF1E88E5.toInt() to 10))).isFalse()
    }

    @Test
    fun fullyTransparentOrEmpty_isNotBlack() {
        assertThat(isAlmostBlackIcon(pixels(clear to 10))).isFalse()
        assertThat(isAlmostBlackIcon(IntArray(0))).isFalse()
    }

    @Test
    fun shareThreshold_is95Percent() {
        assertThat(isAlmostBlackIcon(pixels(black to 95, white to 5))).isTrue()
        assertThat(isAlmostBlackIcon(pixels(black to 94, white to 6))).isFalse()
    }

    @Test
    fun channelAndAlphaThresholds() {
        assertThat(isAlmostBlackIcon(pixels(0xFF606060.toInt() to 10))).isTrue()
        assertThat(isAlmostBlackIcon(pixels(0xFF606160.toInt() to 10))).isFalse()
        assertThat(isAlmostBlackIcon(pixels(0x80000000.toInt() to 10))).isTrue()
        assertThat(isAlmostBlackIcon(pixels(0x7F000000 to 10))).isFalse()
    }
}
