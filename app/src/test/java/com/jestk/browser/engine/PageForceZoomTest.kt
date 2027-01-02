package com.jestk.browser.engine

import android.webkit.WebView
import androidx.webkit.ScriptHandler
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PageForceZoomTest {
    private var added = 0
    private var removed = 0

    private val register: (WebView) -> ScriptHandler? = {
        added++
        ScriptHandler { removed++ }
    }

    @Test
    fun theScriptIsAddedOnceAndRemovedWhenSwitchedOff() {
        val webView = WebView(RuntimeEnvironment.getApplication())

        applyForceZoom(webView, enabled = false, register = register)
        assertThat(added to removed).isEqualTo(0 to 0)

        applyForceZoom(webView, enabled = true, register = register)
        applyForceZoom(webView, enabled = true, register = register)
        assertThat(added to removed).isEqualTo(1 to 0)

        applyForceZoom(webView, enabled = false, register = register)
        applyForceZoom(webView, enabled = true, register = register)
        assertThat(added to removed).isEqualTo(2 to 1)
    }
}
