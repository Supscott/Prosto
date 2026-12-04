package com.jestk.browser.engine

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Reports which URL the main frame failed to load, so that its error page is not taken for a visit.
 * The failure ends with the first page start after the failed load has finished; this holds whether
 * onReceivedError comes before or after the failed load's own onPageStarted. Main thread only.
 */
abstract class LoadFailureWebViewClient : WebViewClient() {
    var onLoadFailureChanged: ((failedUrl: String?) -> Unit)? = null
    private var failedUrl: String? = null
    private var hasFailedLoadFinished = false

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        if (request?.isForMainFrame == true) fail(request.url.toString())
    }

    /** A rejected certificate comes here, not to [onReceivedError]. */
    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        super.onReceivedSslError(view, handler, error) // the default cancels the load
        error?.url?.let { fail(it) }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (hasFailedLoadFinished) {
            hasFailedLoadFinished = false
            report(null)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (url != null && url == failedUrl) hasFailedLoadFinished = true
    }

    private fun fail(url: String) {
        hasFailedLoadFinished = false
        report(url)
    }

    private fun report(url: String?) {
        failedUrl = url
        onLoadFailureChanged?.invoke(url)
    }
}
