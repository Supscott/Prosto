package com.jestk.browser.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LightIconDetectorTest {
    private val white = 0xFFFFFFFF.toInt()
    private val dark = 0xFF202020.toInt()
    private val clear = 0x00000000

    private fun pixels(vararg runs: Pair<Int, Int>): IntArray =
        runs.flatMap { (color, count) -> List(count) { color } }.toIntArray()

    @Test
    fun whiteWithTransparentParts_isWhite() {
        // Faint dark edge pixels are below the alpha cut and do not count.
        assertThat(isAlmostWhiteIcon(pixels(white to 40, clear to 50, 0x7F000000 to 10))).isTrue()
    }

    @Test
    fun opaqueWhiteWithADarkLogo_isNotWhite() {
        assertThat(isAlmostWhiteIcon(pixels(white to 70, dark to 30))).isFalse()
    }

    @Test
    fun coloured_isNotWhite() {
        // One low channel is enough to be a colour.
        assertThat(isAlmostWhiteIcon(pixels(0xFFFFFF00.toInt() to 10))).isFalse()
        assertThat(isAlmostWhiteIcon(pixels(0xFF1E88E5.toInt() to 10))).isFalse()
    }

    @Test
    fun fullyTransparentOrEmpty_isNotWhite() {
        assertThat(isAlmostWhiteIcon(pixels(0x00FFFFFF to 10))).isFalse()
        assertThat(isAlmostWhiteIcon(IntArray(0))).isFalse()
    }

    @Test
    fun shareThreshold_is95Percent() {
        assertThat(isAlmostWhiteIcon(pixels(white to 95, dark to 5))).isTrue()
        assertThat(isAlmostWhiteIcon(pixels(white to 94, dark to 6))).isFalse()
    }

    @Test
    fun channelAndAlphaThresholds() {
        assertThat(isAlmostWhiteIcon(pixels(0xFFE6E6E6.toInt() to 10))).isTrue()
        assertThat(isAlmostWhiteIcon(pixels(0xFFE6E5E6.toInt() to 10))).isFalse()
        assertThat(isAlmostWhiteIcon(pixels(0x80FFFFFF.toInt() to 10))).isTrue()
        assertThat(isAlmostWhiteIcon(pixels(0x7FFFFFFF to 10))).isFalse()
    }
}
