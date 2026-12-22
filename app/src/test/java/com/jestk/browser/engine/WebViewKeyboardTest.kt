package com.jestk.browser.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebViewKeyboardTest {
    @Test
    fun `major version is read from the package version name`() {
        assertEquals(159, webViewMajor("159.0.8154.107"))
        assertEquals(139, webViewMajor("139"))
    }

    @Test
    fun `an unknown version name gives no major`() {
        assertNull(webViewMajor(null))
        assertNull(webViewMajor(""))
        assertNull(webViewMajor("dev-build"))
    }
}
