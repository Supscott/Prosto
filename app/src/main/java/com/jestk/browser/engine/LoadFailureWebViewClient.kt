package com.jestk.browser.engine

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/** The committed page a WebView still holds after a failed navigation. */
data class PageUnderneath(val url: String, val title: String)

/** The page in [this] WebView's history, null when it has committed none. */
internal fun WebView.pageUnderneath(): PageUnderneath? =
    copyBackForwardList().currentItem
        ?.takeIf { !it.url.isNullOrBlank() && it.url != "about:blank" }
        ?.let { PageUnderneath(it.url, it.title.orEmpty()) }

/**
 * Reports which URL the main frame failed to load, so that its error page is not taken for a visit.
 * The failure ends with the first page start after the failed load has finished; this holds whether
 * onReceivedError comes before or after the failed load's own onPageStarted. Main thread only.
 *
 * A rejected certificate comes to onReceivedSslError for subresources too. The main frame's one is
 * the one whose URL then gets onPageFinished: nothing is committed, and there is no onPageStarted.
 */
abstract class LoadFailureWebViewClient : WebViewClient() {
    /** [errorCode] is the `ERROR_*` of a network failure, null for a rejected certificate. */
    var onLoadFailureChanged: ((failedUrl: String?, errorCode: Int?) -> Unit)? = null

    /** A new document is visible. For a failed load this is the error page, after its failure. */
    var onPageCommitted: ((url: String) -> Unit)? = null

    /**
     * The main frame's certificate was rejected; [PageUnderneath] is null when nothing is committed,
     * [FailedBackStep] unless the refused navigation was a Back step.
     */
    var onCertificateError: ((failedUrl: String, pageUnderneath: PageUnderneath?, backStep: FailedBackStep?, fault: CertificateFault) -> Unit)? = null

    /**
     * A new document started loading. A same-document history update does not come here. It can come
     * after the new page's first scripts have run, so they may already have asked for something.
     */
    var onDocumentStarted: ((url: String) -> Unit)? = null

    private var failedUrl: String? = null
    private var hasFailedLoadFinished = false

    /** URLs with a rejected certificate since the last page start, without fragments, and why. */
    private val sslFaults = mutableMapOf<String, CertificateFault>()
    private var certificateFailureUrl: String? = null

    /**
     * Whether the current finish of [url] has no page to finish: it ends a certificate failure, or
     * the load of a restored entry that another load has replaced.
     */
    protected fun isFinishWithoutPage(view: WebView?, url: String): Boolean =
        url == certificateFailureUrl || isReplacedRestore(view, url)

    private fun isReplacedRestore(view: WebView?, url: String): Boolean {
        val nested = view as? NestedWebView ?: return false
        val requested = nested.loadedUrl ?: return false
        return url == nested.unshownRestoredUrl && url != requested
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        super.onPageCommitVisible(view, url)
        if (url.isNullOrEmpty() || url == "about:blank") return
        (view as? NestedWebView)?.unshownRestoredUrl = null
        onPageCommitted?.invoke(url)
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        (view as? NestedWebView)?.endCompletedBackStep()
        (view as? NestedWebView)?.noteReplacedError()
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        if (request?.isForMainFrame == true) fail(request.url.toString(), error?.errorCode ?: ERROR_UNKNOWN)
    }

    /** A rejected certificate comes here, not to [onReceivedError]. */
    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        super.onReceivedSslError(view, handler, error) // the default cancels the load
        error?.url?.let { sslFaults.getOrPut(it.substringBefore('#')) { error.toFault() } }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        sslFaults.clear()
        certificateFailureUrl = null
        (view as? NestedWebView)?.startedBackStep = null
        // A sample still pending is of the old page and must not count for this load.
        (view as? NestedWebView)?.dropPendingEdgeSample()
        if (!url.isNullOrEmpty() && url != "about:blank") onDocumentStarted?.invoke(url)
        if (hasFailedLoadFinished) {
            hasFailedLoadFinished = false
            report(null)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        val fault = url?.let { sslFaults.remove(it.substringBefore('#')) }
        certificateFailureUrl = url?.takeIf { fault != null }
        if (url != null && fault != null) failCertificate(view, url, fault)
        // The restored load itself can finish without reporting a visible commit (a detached WebView).
        val nested = view as? NestedWebView
        if (certificateFailureUrl == null && url != null && url == nested?.unshownRestoredUrl && url == nested.loadedUrl) {
            nested.unshownRestoredUrl = null
        }
        if (url != null && url == failedUrl) hasFailedLoadFinished = true
    }

    private fun failCertificate(view: WebView?, url: String, fault: CertificateFault) {
        fail(url, errorCode = null)
        // view.url does not identify the main frame here; the history's current entry does.
        val page = view?.pageUnderneath()
        val nested = view as? NestedWebView
        nested?.let {
            // What the WebView holds; the failed URL on a blank one, so it is not loaded again and again.
            it.loadedUrl = page?.url ?: url
            it.hasOpenerUserGesture = false
        }
        onCertificateError?.invoke(url, page, nested?.takeFailedBackStep(url), fault)
    }

    private fun fail(url: String, errorCode: Int?) {
        hasFailedLoadFinished = false
        report(url, errorCode)
    }

    private fun report(url: String?, errorCode: Int? = null) {
        failedUrl = url
        onLoadFailureChanged?.invoke(url, errorCode)
    }
}
