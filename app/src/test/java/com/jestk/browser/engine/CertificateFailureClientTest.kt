package com.jestk.browser.engine

import android.app.Activity
import android.net.http.SslCertificate
import android.net.http.SslError
import android.webkit.SslErrorHandler
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow
import java.util.Date

/**
 * Only the main frame's rejected certificate counts: onReceivedSslError comes for subresources
 * too, and the main one is the URL that then gets onPageFinished, with no page start (PRO-338).
 */
@RunWith(RobolectricTestRunner::class)
class CertificateFailureClientTest {
    private val failures = mutableListOf<Pair<String, PageUnderneath?>>()
    private val loadFailures = mutableListOf<String?>()
    private val finished = mutableListOf<String>()
    private val client = JestkWebViewClient(
        tabId = "t",
        isAdBlockerEnabled = { false },
        onPageStarted = { _, _ -> },
        onPageFinished = { _, url, _ -> finished.add(url) },
        onNavigationStateChanged = { _, _, _ -> },
        onSnapshotReady = { _, _ -> },
    ).apply {
        onCertificateError = { url, page -> failures.add(url to page) }
        onLoadFailureChanged = { loadFailures.add(it) }
    }
    private lateinit var webView: NestedWebView

    private val page = "https://example.com/"
    private val bad = "https://wrong.host.example/?c=1"
    private val image = "https://untrusted.example/favicon.ico"

    @Before
    fun setUp() {
        webView = NestedWebView(Robolectric.buildActivity(Activity::class.java).setup().get())
    }

    private fun rejectCertificate(url: String) {
        val certificate = SslCertificate("CN=site", "CN=issuer", Date(0), Date(0))
        client.onReceivedSslError(
            webView,
            Shadow.newInstanceOf(SslErrorHandler::class.java),
            SslError(SslError.SSL_UNTRUSTED, certificate, url),
        )
    }

    @Test
    fun mainFrameFailureOnABlankWebViewHasNoPageUnderneathAndIsNotFinished() {
        webView.loadedUrl = bad

        rejectCertificate(bad)
        client.onPageFinished(webView, bad)

        assertThat(failures).containsExactly(bad to null)
        assertThat(loadFailures).containsExactly(bad)
        assertThat(finished).isEmpty()
        // Not blank for the container, which would otherwise load the failed URL again and again.
        assertThat(webView.loadedUrl).isEqualTo(bad)
    }

    @Test
    fun mainFrameFailureOverAPageReportsTheCommittedPage() {
        shadowOf(webView).pushEntryToHistory(page)
        webView.loadedUrl = bad

        rejectCertificate(bad)
        client.onPageFinished(webView, bad)

        assertThat(failures.single().first).isEqualTo(bad)
        assertThat(failures.single().second?.url).isEqualTo(page)
        assertThat(webView.loadedUrl).isEqualTo(page)
        assertThat(finished).isEmpty()
    }

    @Test
    fun subresourceFailureIsNoFailureOfThePage() {
        client.onPageStarted(webView, page, null)
        rejectCertificate(image)
        client.onPageFinished(webView, page)

        assertThat(failures).isEmpty()
        assertThat(loadFailures).isEmpty()
        assertThat(finished).containsExactly(page)
    }

    @Test
    fun laterSubresourceFailureDoesNotOverwriteTheMainOne() {
        rejectCertificate(bad)
        client.onPageFinished(webView, bad)
        rejectCertificate(image)

        assertThat(loadFailures).containsExactly(bad)
        assertThat(failures).hasSize(1)
    }

    @Test
    fun aPageStartForgetsEarlierCertificateErrors() {
        rejectCertificate(image)
        client.onPageStarted(webView, image, null)
        client.onPageFinished(webView, image)

        assertThat(failures).isEmpty()
        assertThat(finished).containsExactly(image)
    }

    /** What removes the screen; a history update of the covered page must not look like it. */
    @Test
    fun onlyANewDocumentIsReportedAsStarted() {
        var documents = 0
        client.onDocumentStarted = { documents++ }

        client.doUpdateVisitedHistory(webView, "${page}#section", false)
        assertThat(documents).isEqualTo(0)

        client.onPageStarted(webView, page, null)
        assertThat(documents).isEqualTo(1)
    }

    @Test
    fun retryingTheSameAddressReportsTheFailureAgain() {
        repeat(2) {
            rejectCertificate(bad)
            client.onPageFinished(webView, bad)
        }

        assertThat(failures.map { it.first }).containsExactly(bad, bad)
    }
}
