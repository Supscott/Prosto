package com.jestk.browser.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TabPreviewRowTest {
    @Test
    fun cardsComeOutWithTheMenu() {
        assertEquals(1f, previewTuck(0f), 0f)
        assertEquals(0.5f, previewTuck(0.5f), 0f)
        assertEquals(0f, previewTuck(1.4f), 0f)
    }
}
