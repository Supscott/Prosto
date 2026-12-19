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
}
