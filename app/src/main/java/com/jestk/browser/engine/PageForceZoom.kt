package com.jestk.browser.engine

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.jestk.browser.R

private const val TAG = "PageForceZoom"
private const val ASSET = "scripts/force_zoom.js"

@SuppressLint("RequiresFeature")
private fun registerAtDocumentStart(webView: WebView): ScriptHandler? {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return null
    val script = webView.context.assets.open(ASSET).bufferedReader().use { it.readText() }
    return WebViewCompat.addDocumentStartJavaScript(webView, script, setOf("*"))
}

/** Makes the documents [webView] loads from now on allow pinch zoom, or leaves them as their sites made them. */
@SuppressLint("RequiresFeature")
internal fun applyForceZoom(
    webView: WebView,
    enabled: Boolean,
    register: (WebView) -> ScriptHandler? = ::registerAtDocumentStart,
) {
    val installed = webView.getTag(R.id.force_zoom) as? ScriptHandler
    if (enabled == (installed != null)) return
    val handler =
        runCatching {
            if (enabled) {
                register(webView)
            } else {
                installed?.remove()
                null
            }
        }.onFailure { Log.w(TAG, "Failed to switch forced zoom", it) }.getOrNull()
    webView.setTag(R.id.force_zoom, handler)
}

/** The switch reaches every WebView, the open tabs and the ones made later. */
fun WebViewPool.updateForceZoom(enabled: Boolean) {
    forceZoom = enabled
    pool.values.forEach { applyForceZoom(it, enabled) }
}
