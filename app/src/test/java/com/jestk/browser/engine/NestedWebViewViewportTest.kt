package com.jestk.browser.engine

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class NestedWebViewViewportTest {
    private val webView = NestedWebView(ApplicationProvider.getApplicationContext())

    @Test
    fun aScrolledPageScrollsAsFarAsItsViewportMoves() {
        webView.scrollTo(0, 500)

        webView.followViewportTop(-100)

        assertEquals(400, webView.scrollY)
        // The renderer's late echo of an older position does not toggle the dock either.
        assertTrue(webView.isUnaskedScroll(100))
        ShadowSystemClock.advanceBy(Duration.ofMillis(NestedWebView.VIEWPORT_ECHO_MS))
        assertFalse(webView.isUnaskedScroll(100))
    }

    @Test
    fun aPageAtItsTopMovesWithTheEdge() {
        webView.followViewportTop(100)

        assertEquals(0, webView.scrollY)
    }
}
