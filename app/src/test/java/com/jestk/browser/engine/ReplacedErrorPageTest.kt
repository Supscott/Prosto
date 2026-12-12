package com.jestk.browser.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.adblock.canGoBackPastBlockPages
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The https error page an http retry replaced is no place to go Back to. */
@RunWith(RobolectricTestRunner::class)
class ReplacedErrorPageTest {
    private val webView = NestedWebView(ApplicationProvider.getApplicationContext<Context>())

    private fun visit(url: String) {
        shadowOf(webView).pushEntryToHistory(url)
        webView.noteReplacedError()
    }

    @Test
    fun backStepsOverTheReplacedErrorPage() {
        visit("https://before.example/")
        visit("https://site.example/") // the error page
        webView.replacedErrorUrl = "https://site.example/"
        webView.noteReplacedError()
        visit("http://site.example/")

        assertThat(webView.isReplacedError(1, "https://site.example/")).isTrue()
        assertThat(webView.canGoBackPastBlockPages()).isTrue()
    }

    @Test
    fun aTabThatStartedWithTheErrorPageHasNothingBehindTheHttpPage() {
        visit("https://site.example/")
        webView.replacedErrorUrl = "https://site.example/"
        visit("http://site.example/")

        assertThat(webView.canGoBackPastBlockPages()).isFalse()
    }

    @Test
    fun aPageThatTakesTheEntryLaterIsNotSkipped() {
        visit("https://site.example/")
        webView.replacedErrorUrl = "https://site.example/"
        visit("http://site.example/")
        webView.goBack()
        webView.noteReplacedError() // the user is on that entry again

        assertThat(webView.isReplacedError(0, "https://site.example/")).isFalse()
    }

    @Test
    fun withoutARetryAnErrorPageStaysInHistory() {
        visit("https://site.example/")
        visit("https://other.example/")

        assertThat(webView.canGoBackPastBlockPages()).isTrue()
    }
}
