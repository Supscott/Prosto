package com.jestk.browser.engine

import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RestoredPageCheckTest {
    private var answer = "true"
    private var scripts = 0
    private var cached = 0

    private val webView = object : WebView(ApplicationProvider.getApplicationContext()) {
        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            scripts++
            resultCallback?.onReceiveValue(answer)
        }
    }

    private fun finish(url: String) = RestoredPageCheck.onPageFinished(webView, url) { cached++ }

    @Test
    fun onlyTheFirstFinishOfARestoredPageIsAsked() {
        RestoredPageCheck.expect(webView, "https://a.test/")
        finish("https://a.test/")
        finish("https://a.test/")
        assertThat(scripts).isEqualTo(1)
        assertThat(cached).isEqualTo(1)
    }

    @Test
    fun anotherPageOrAnOrdinaryLoadIsNotAsked() {
        finish("https://a.test/")
        RestoredPageCheck.expect(webView, "https://a.test/")
        finish("https://b.test/")
        finish("https://a.test/")
        assertThat(scripts).isEqualTo(0)
    }

    @Test
    fun aPageFromTheNetworkIsNotReported() {
        answer = "false"
        RestoredPageCheck.expect(webView, "https://a.test/")
        finish("https://a.test/")
        assertThat(cached).isEqualTo(0)
    }
}
