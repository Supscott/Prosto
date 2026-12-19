package com.jestk.browser.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabPreviewRowTest {
    @Test
    fun cardsComeOutWithTheMenu() {
        assertEquals(1f, previewTuck(0f), 0f)
        assertEquals(0.5f, previewTuck(0.5f), 0f)
        assertEquals(0f, previewTuck(1.4f), 0f)
    }

    private val half = 21f
    private val sigma = 21f

    @Test
    fun cardUnderTheFingerIsExactlyDoubledNeighboursLess() {
        // Anywhere on the card: its own width, 2x.
        assertEquals(2f, previewScale(100f, 100f, sigma, half, 1f), 0.001f)
        assertEquals(2f, previewScale(100f, 100f + half, sigma, half, 1f), 0.001f)
        val next = previewScale(144f, 100f, sigma, half, 1f)
        assertTrue("next $next", next > 1.1f && next < 1.8f)
        assertEquals(1f, previewScale(400f, 100f, sigma, half, 1f), 0.001f)
        assertEquals(1f, previewScale(100f, 100f, sigma, half, 0f), 0f)
    }

    @Test
    fun grownCardsPushTheirNeighboursApart() {
        assertEquals(0f, previewShift(100f, 100f, sigma, half, 1f), 0.001f)
        val right = previewShift(144f, 100f, sigma, half, 1f)
        val left = previewShift(56f, 100f, sigma, half, 1f)
        assertTrue(right > 0f)
        assertEquals(-right, left, 0.001f)
        assertEquals(0f, previewShift(144f, 100f, sigma, half, 0f), 0f)
        // Past the bump the whole side moves by the same amount: the row stays whole.
        assertEquals(previewShift(500f, 100f, sigma, half, 1f), previewShift(900f, 100f, sigma, half, 1f), 0.01f)
    }

    @Test
    fun neighboursNeverLieOverEachOther() {
        val width = 42f
        val step = 44f
        for (finger in 0..88 step 4) {
            for (i in 0..3) {
                val c1 = i * step
                val c2 = c1 + step
                val focus = finger.toFloat()
                val gap = (c2 + previewShift(c2, focus, sigma, half, 1f)) - (c1 + previewShift(c1, focus, sigma, half, 1f)) -
                    (width * previewScale(c1, focus, sigma, half, 1f) / 2f + width * previewScale(c2, focus, sigma, half, 1f) / 2f)
                // The neighbours may touch by a dp or so where the bump turns into its tail.
                assertTrue("finger $finger cards $i: gap $gap", gap >= -1.5f)
            }
        }
    }
}
