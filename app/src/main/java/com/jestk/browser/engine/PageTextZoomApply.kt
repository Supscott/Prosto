package com.jestk.browser.engine

import android.webkit.WebView

/**
 * Gives [webView] [percent] of its own text size. A WebView follows the system font scale until
 * `textZoom` is set, so the scale is part of the value: 100 percent stays what it was.
 */
internal fun applyTextZoom(
    webView: WebView,
    percent: Int,
) {
    val zoom = (webView.resources.configuration.fontScale * percent).toInt()
    if (webView.settings.textZoom != zoom) webView.settings.textZoom = zoom
}

/** The page text size of every WebView, the open tabs and the ones made later. */
fun WebViewPool.updateTextZoom(percent: Int) {
    textZoomPercent = percent
    pool.values.forEach { applyTextZoom(it, percent) }
}
