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

    @Test
    fun cardUnderTheFingerGrowsMostAndNeighboursLess() {
        val under = previewScale(100f, 100f, 40f, 1f)
        val next = previewScale(144f, 100f, 40f, 1f)
        val far = previewScale(400f, 100f, 40f, 1f)
        assertEquals(2f, under, 0.001f)
        assertTrue(next > 1.1f && next < under)
        assertEquals(1f, far, 0.001f)
        assertEquals(1f, previewScale(100f, 100f, 40f, 0f), 0f)
    }

    @Test
    fun grownCardsPushTheirNeighboursApart() {
        assertEquals(0f, previewShift(100f, 100f, 40f, 1f), 0.001f)
        val right = previewShift(144f, 100f, 40f, 1f)
        val left = previewShift(56f, 100f, 40f, 1f)
        assertTrue(right > 0f)
        assertEquals(-right, left, 0.001f)
        assertEquals(0f, previewShift(144f, 100f, 40f, 0f), 0f)
        // Past the bump the whole side moves by the same amount: the row stays whole.
        assertEquals(previewShift(500f, 100f, 40f, 1f), previewShift(900f, 100f, 40f, 1f), 0.01f)
    }

    @Test
    fun neighboursNeverLieOverTheGrownCard() {
        val width = 42f
        val step = 44f
        val focus = 100f
        // The card under the finger and the next one, as the strip draws them.
        val gap = (focus + step + previewShift(focus + step, focus, 38f, 1f)) - focus -
            (width * previewScale(focus, focus, 38f, 1f) / 2f + width * previewScale(focus + step, focus, 38f, 1f) / 2f)
        assertTrue("gap $gap", gap >= 0f)
    }
}
