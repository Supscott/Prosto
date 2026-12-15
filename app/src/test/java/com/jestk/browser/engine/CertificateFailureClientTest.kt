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
    private val faults = mutableListOf<CertificateFault>()
    private val backSteps = mutableListOf<FailedBackStep?>()
    private val loadFailures = mutableListOf<String?>()
    private val finished = mutableListOf<String>()
    private val client = JestkWebViewClient(
        tabId = "t",
        hooks = WebViewClientHooks(
            isAdBlockerEnabled = { false },
            onPageStarted = { _, _ -> },
            onPageFinished = { _, url, _ -> finished.add(url) },
            onNavigationStateChanged = { _, _, _ -> },
            onSnapshotReady = { _, _ -> },
        ),
    ).apply {
        onCertificateError = { url, page, backStep, fault ->
            failures.add(url to page)
            faults.add(fault)
            backSteps.add(backStep)
        }
        onLoadFailureChanged = { url, _ -> loadFailures.add(url) }
    }
    private lateinit var webView: NestedWebView

    private val page = "https://example.com/"
    private val bad = "https://wrong.host.example/?c=1"
    private val image = "https://untrusted.example/favicon.ico"

    @Before
    fun setUp() {
        webView = NestedWebView(Robolectric.buildActivity(Activity::class.java).setup().get())
    }

    private fun rejectCertificate(url: String, error: Int = SslError.SSL_UNTRUSTED, issuer: String = "CN=issuer") {
        val certificate = SslCertificate("CN=site", issuer, Date(0), Date(0))
        client.onReceivedSslError(
            webView,
            Shadow.newInstanceOf(SslErrorHandler::class.java),
            SslError(error, certificate, url),
        )
    }

    /**
     * History [entries] and [page], then a Back step to the last of [entries] that is refused: the
     * shadow moves at once, a real WebView stays on the entry it started from.
     */
    private fun refusedBackStep(vararg entries: String, before: () -> Unit = {}) {
        (entries.toList() + page).forEach { shadowOf(webView).pushEntryToHistory(it) }
        webView.stepBack(-1)
        webView.goBackOrForward(1)
        before()
        rejectCertificate(bad)
        client.onPageFinished(webView, bad)
    }

    @Test
    fun refusedBackStepNamesTheEntryBeforeTheFailedOne() {
        refusedBackStep("https://first.example/", bad)

        assertThat(backSteps).containsExactly(FailedBackStep(pastIndex = 0))
    }

    @Test
    fun refusedBackStepToTheOldestEntryHasNothingBeforeIt() {
        refusedBackStep(bad)

        assertThat(backSteps).containsExactly(FailedBackStep(pastIndex = null))
    }

    /** A link or a typed address can lead to the very URL of the previous entry. */
    @Test
    fun forwardLoadOfThePreviousEntrysUrlIsNotABackStep() {
        shadowOf(webView).pushEntryToHistory(bad)
        shadowOf(webView).pushEntryToHistory(page)

        rejectCertificate(bad)
        client.onPageFinished(webView, bad)

        assertThat(backSteps).containsExactly(null)
    }

    @Test
    fun anotherLoadOrANewDocumentEndsTheBackStep() {
        refusedBackStep(bad, before = { webView.loadUrl(bad) })
        refusedBackStep(bad, before = { client.onPageStarted(webView, page, null) })

        assertThat(backSteps).containsExactly(null, null)
    }

    @Test
    fun forwardReloadAndStopEndTheBackStep() {
        refusedBackStep(bad, before = { webView.goForward() })
        refusedBackStep(bad, before = { webView.reload() })
        refusedBackStep(bad, before = { webView.stopLoading() })

        assertThat(backSteps).containsExactly(null, null, null)
    }

    /** A fragment or pushState step starts no document; the page's script can then go forward. */
    @Test
    fun historyUpdateAfterTheStepMovedEndsIt() {
        shadowOf(webView).pushEntryToHistory(bad)
        shadowOf(webView).pushEntryToHistory("$bad#next")
        webView.stepBack(-1)
        client.doUpdateVisitedHistory(webView, bad, false)
        webView.goBackOrForward(1)

        rejectCertificate(bad)
        client.onPageFinished(webView, bad)

        assertThat(backSteps).containsExactly(null)
    }

    /** replaceState by the page underneath, while the step is still loading. */
    @Test
    fun historyUpdateOfThePageKeepsAStepUnderWay() {
        refusedBackStep(bad, before = { client.doUpdateVisitedHistory(webView, page, false) })

        assertThat(backSteps).containsExactly(FailedBackStep(pastIndex = null))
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

    /** A recreated WebView whose tab shows [bad]: the history is restored, then [bad] replaces its load. */
    private fun restoreThenLoadBad() {
        val old = NestedWebView(webView.context)
        shadowOf(old).pushEntryToHistory(page)
        WebViewStateStore.save("restored", old)
        assertThat(WebViewPool(webView.context).restoreSavedState("restored", webView, bad)).isFalse()
        webView.loadUrl(bad)
    }

    @Test
    fun theReplacedRestoreIsNotFinishedAndTheEntryStaysUnshown() {
        restoreThenLoadBad()

        client.onPageFinished(webView, page)
        rejectCertificate(bad)
        client.onPageFinished(webView, bad)

        assertThat(finished).isEmpty()
        assertThat(failures.single().second?.url).isEqualTo(page)
        assertThat(webView.unshownRestoredUrl).isEqualTo(page)
        WebViewStateStore.deleteAll()
    }

    @Test
    fun aShownPageIsNoLongerAnUnshownRestore() {
        restoreThenLoadBad()
        client.onPageCommitVisible(webView, page)
        assertThat(webView.unshownRestoredUrl).isNull()

        // The restored load itself finishing, with no commit reported.
        webView.unshownRestoredUrl = page
        webView.loadedUrl = page
        client.onPageFinished(webView, page)

        assertThat(webView.unshownRestoredUrl).isNull()
        assertThat(finished).containsExactly(page)
        WebViewStateStore.deleteAll()
    }

    @Test
    fun retryingTheSameAddressReportsTheFailureAgain() {
        repeat(2) {
            rejectCertificate(bad)
            client.onPageFinished(webView, bad)
        }

        assertThat(failures.map { it.first }).containsExactly(bad, bad)
    }

    @Test
    fun theFailureCarriesWhyAndWhoIssuedTheCertificate() {
        rejectCertificate(bad, SslError.SSL_IDMISMATCH, issuer = "O=Some Filter,CN=Filter CA")
        client.onPageFinished(webView, bad)

        assertThat(faults).containsExactly(CertificateFault(CertificateFaultKind.NameMismatch, "Some Filter"))
    }

    @Test
    fun faultKindsFollowTheSslError() {
        val kinds = mapOf(
            SslError.SSL_NOTYETVALID to CertificateFaultKind.Date,
            SslError.SSL_EXPIRED to CertificateFaultKind.Date,
            SslError.SSL_DATE_INVALID to CertificateFaultKind.Date,
            SslError.SSL_UNTRUSTED to CertificateFaultKind.Untrusted,
            SslError.SSL_IDMISMATCH to CertificateFaultKind.NameMismatch,
            SslError.SSL_INVALID to CertificateFaultKind.Other,
        )
        kinds.keys.forEach { error ->
            rejectCertificate(bad, error)
            client.onPageFinished(webView, bad)
        }

        assertThat(faults.map { it.kind }).containsExactlyElementsIn(kinds.values).inOrder()
    }

    @Test
    fun theIssuerFallsBackToTheCommonNameAndMayBeMissing() {
        rejectCertificate(bad, issuer = "CN=Only Common Name")
        client.onPageFinished(webView, bad)
        rejectCertificate(bad, issuer = "")
        client.onPageFinished(webView, bad)

        assertThat(faults.map { it.issuer }).containsExactly("Only Common Name", null).inOrder()
    }
}
