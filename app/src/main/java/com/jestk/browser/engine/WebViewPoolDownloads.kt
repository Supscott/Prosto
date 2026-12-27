package com.jestk.browser.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView

fun WebViewPool.handleDownload(
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    contentLength: Long,
    context: Context,
    webView: WebView? = null
) {
    downloads.handleDownload(url, userAgent, contentDisposition, mimeType, contentLength, webView)
}

internal fun WebViewPool.handleBlobDownload(
    blobUrl: String,
    contentDisposition: String?,
    mimeType: String?,
    context: Context,
    webView: WebView?
) = downloads.handleBlobDownload(blobUrl, contentDisposition, mimeType, webView)

internal fun WebViewPool.setupDownloadListener(webView: WebView) {
    webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
        // First the download: it reads the referer from the WebView, which ending the hold may reload.
        handleDownload(url, userAgent, contentDisposition, mimeType, contentLength, webView.context, webView)
        endFirstPaintHoldForDownload(webView)
        reportDownloadWithoutPage(webView)
    }
}

/** A link that is a download commits nothing, so its tab would stay empty. */
private fun WebViewPool.reportDownloadWithoutPage(webView: WebView) {
    val tabId = webView.tag as? String ?: return
    val page = webView.copyBackForwardList().currentItem?.url
    if (page != null && page != "about:blank") return
    // Posted: closing the tab destroys the WebView that is calling.
    Handler(Looper.getMainLooper()).post { onDownloadWithoutPage?.invoke(tabId) }
}

/** A download commits no page and gets no finish, so a first-paint hold must not wait for either. */
private fun WebViewPool.endFirstPaintHoldForDownload(webView: WebView) {
    val tabId = webView.tag as? String ?: return
    if (tabId !in awaitingFirstPaintTabIds.value) return
    if (onHomeHoldDownload?.invoke(tabId) == true) return
    val nested = webView as? NestedWebView
    val unshown = nested?.unshownRestoredUrl
    // Another load replaced the restore: show the restored page instead, and hold until it commits.
    // Once it is the requested load, a download does not reload it again.
    if (unshown != null && nested.loadedUrl != unshown) {
        nested.loadUnshownRestoredPage()
    } else {
        markFirstPaint(tabId)
    }
}
