package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EdgeColorPickerTest {
    private val cream = 0xFFF5F0E1.toInt()
    private val red = 0xFFD32F2F.toInt()
    private val previous = 0xFF101820.toInt()

    @Test
    fun theMajorityColorWins() {
        val samples = intArrayOf(cream, cream, red, cream, cream, red, cream, cream, cream)

        assertThat(pickEdgeColor(samples, previous)).isEqualTo(cream)
    }

    @Test
    fun withoutAMajorityThePreviousColorIsKept() {
        val samples = IntArray(9) { 0xFF000000.toInt() or (it * 28 shl 16) }

        assertThat(pickEdgeColor(samples, previous)).isEqualTo(previous)
        assertThat(pickEdgeColor(samples)).isNull()
    }

    @Test
    fun fourOfNineIsNotAMajority() {
        val samples = IntArray(9) { if (it < 4) cream else 0xFF000000.toInt() or (it * 28 shl 8) }

        assertThat(pickEdgeColor(samples, previous)).isEqualTo(previous)
    }

    @Test
    fun nearlyEqualShadesCountTogether() {
        val shades = IntArray(9) { if (it < 5) 0xFF808080.toInt() + it else red }

        assertThat(pickEdgeColor(shades, previous)).isEqualTo(0xFF808080.toInt())
    }

    @Test
    fun undrawnSamplesDoNotVote() {
        val samples = IntArray(9) { if (it < 4) cream else 0 }

        assertThat(pickEdgeColor(samples, previous)).isEqualTo(previous)
    }

    @Test
    fun theAnswerIsOpaque() {
        val samples = IntArray(9) { 0x80F5F0E1.toInt() }

        assertThat(pickEdgeColor(samples)).isEqualTo(cream)
    }
}
