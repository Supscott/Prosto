package com.jestk.browser.ui.navigation

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TabPreviewRowTest {
    @Test
    fun cardsComeOutWithTheMenu() {
        assertEquals(1f, previewTuck(0f), 0f)
        assertEquals(0.5f, previewTuck(0.5f), 0f)
        assertEquals(0f, previewTuck(1.4f), 0f)
    }

    private val width = 42f
    private val gap = 2f

    /** Five tabs, the third one the wide active pill, as in the dock. */
    private val rest = floatArrayOf(20f, 64f, 128f, 192f, 236f)

    private fun slots(focus: Float, magnify: Float = 1f) = previewSlots(rest, focus, width, gap, magnify)

    private fun PreviewSlots.gaps() = (1..centers.lastIndex).map { centers[it] - centers[it - 1] - width * (scales[it] + scales[it - 1]) / 2f }

    @Test
    fun atRestEveryCardIsOverItsOwnTab() {
        val slots = slots(focus = 128f, magnify = 0f)
        assertArrayEquals(rest, slots.centers, 0f)
        assertTrue(slots.scales.all { it == 1f })
    }

    @Test
    fun magnifiedCardsAreExactlyTwoDpApartWhereverTheFingerIs() {
        for (finger in 0..256) {
            for (cardGap in slots(finger.toFloat()).gaps()) assertEquals("finger $finger", gap, cardGap, 0.01f)
        }
    }

    @Test
    fun cardsNeverOverlapWhileTheyGrow() {
        for (finger in 0..256 step 8) {
            for (step in 0..10) {
                assertTrue("finger $finger step $step", slots(finger.toFloat(), step / 10f).gaps().all { it >= gap - 0.01f })
            }
        }
    }

    @Test
    fun theCardUnderTheFingerIsTheDoubledOne() {
        for (finger in 0..256) {
            val slots = slots(finger.toFloat())
            val index = previewIndex(rest, finger.toFloat(), width + gap)
            assertEquals("finger $finger", 2f, slots.scales[index], 0.001f)
            assertTrue("finger $finger", abs(finger - slots.centers[index]) <= width + gap / 2f + 0.01f)
        }
        val next = slots(64f).scales[0]
        assertTrue("next $next", next > 1.1f && next < 1.8f)
    }

    @Test
    fun theRowMovesWithoutJumpsUnderASlidingFinger() {
        var before = slots(0f).centers
        for (finger in 1..256) {
            val now = slots(finger.toFloat()).centers
            for (i in now.indices) assertTrue("finger $finger card $i", abs(now[i] - before[i]) < 6f)
            before = now
        }
    }

    @Test
    fun aSingleCardGrowsUnderTheFinger() {
        val slots = previewSlots(floatArrayOf(40f), 40f, width, gap, 1f)
        assertEquals(40f, slots.centers.single(), 0.01f)
        assertEquals(2f, slots.scales.single(), 0f)
    }
}
