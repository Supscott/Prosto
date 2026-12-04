package com.jestk.browser.engine

import android.net.Uri
import android.net.http.SslCertificate
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow
import java.util.Date

/** The failure holds for the whole failed load, in either callback order (PRO-327). */
@RunWith(RobolectricTestRunner::class)
class LoadFailureWebViewClientTest {
    private val reports = mutableListOf<String?>()
    private val errorCodes = mutableListOf<Int?>()
    private val commits = mutableListOf<String>()
    private val client = object : LoadFailureWebViewClient() {}.apply {
        onLoadFailureChanged = { failedUrl, errorCode ->
            reports.add(failedUrl)
            errorCodes.add(errorCode)
        }
        onPageCommitted = { commits.add(it) }
    }
    private val url = "https://nowhere.invalid/"

    private fun fail(mainFrame: Boolean = true) =
        client.onReceivedError(
            null,
            object : WebResourceRequest {
                override fun getUrl(): Uri = Uri.parse(this@LoadFailureWebViewClientTest.url)
                override fun isForMainFrame() = mainFrame
                override fun isRedirect() = false
                override fun hasGesture() = false
                override fun getMethod() = "GET"
                override fun getRequestHeaders() = emptyMap<String, String>()
            },
            null,
        )

    @Test
    fun startThenError_lastsUntilTheNextStart() {
        client.onPageStarted(null, url, null)
        fail()
        client.onPageFinished(null, url)
        assertThat(reports).containsExactly(url)

        client.onPageStarted(null, url, null)
        assertThat(reports).containsExactly(url, null).inOrder()
    }

    @Test
    fun errorThenStart_keepsTheFailure() {
        fail()
        client.onPageStarted(null, url, null)
        client.onPageFinished(null, url)

        assertThat(reports).containsExactly(url)
    }

    @Test
    fun rejectedCertificate_isAFailureAndTheLoadStaysCancelled() {
        val handler = Shadow.newInstanceOf(SslErrorHandler::class.java)

        val certificate = SslCertificate("CN=site", "CN=issuer", Date(0), Date(0))

        client.onReceivedSslError(null, handler, SslError(SslError.SSL_EXPIRED, certificate, url))
        client.onPageFinished(null, url)

        assertThat(reports).containsExactly(url)
        assertThat(errorCodes).containsExactly(null as Int?)
        assertThat(shadowOf(handler).wasCancelCalled()).isTrue()
        assertThat(shadowOf(handler).wasProceedCalled()).isFalse()
    }

    @Test
    fun networkFailure_carriesAnErrorCode() {
        fail()

        assertThat(errorCodes).containsExactly(WebViewClient.ERROR_UNKNOWN)
    }

    @Test
    fun visibleCommit_isReportedExceptForTheBlankPage() {
        client.onPageCommitVisible(null, "about:blank")
        client.onPageCommitVisible(null, url)

        assertThat(commits).containsExactly(url)
    }

    @Test
    fun failedSubresource_isIgnored() {
        fail(mainFrame = false)

        assertThat(reports).isEmpty()
    }
}
