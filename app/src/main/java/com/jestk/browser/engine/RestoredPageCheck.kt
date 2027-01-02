package com.jestk.browser.engine

import android.webkit.WebView
import com.jestk.browser.R

/**
 * Finds out whether a tab's restored page is the copy from the HTTP cache. `WebView.restoreState` is a history
 * navigation, which takes the document from the cache without asking the site, so what the user sees can be old.
 * WebView has no API for this; the page's own navigation timing says it: a response with a body and nothing
 * transferred. Reading it leaves no trace in the page. A service worker's answer says nothing either way.
 */
internal object RestoredPageCheck {
    private const val SCRIPT = "(function(){var n=performance.getEntriesByType('navigation')[0];" +
        "return !!n&&/^https?:$/.test(location.protocol)&&!n.workerStart&&n.transferSize===0&&n.decodedBodySize>0})()"

    /** [webView] has just restored [url] and does not reload it. */
    fun expect(webView: WebView, url: String) = webView.setTag(R.id.restored_url, url)

    /** [url] finished loading in [webView]; [onCached] comes when it is the restored page and came from the cache. */
    fun onPageFinished(webView: WebView, url: String, onCached: () -> Unit) {
        val restored = webView.getTag(R.id.restored_url) as? String ?: return
        webView.setTag(R.id.restored_url, null)
        if (restored != url) return
        webView.evaluateJavascript(SCRIPT) { result -> if (result == "true") onCached() }
    }
}
