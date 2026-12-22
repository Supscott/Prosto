package com.jestk.browser.engine

import android.content.Context
import android.os.Build
import androidx.webkit.WebViewCompat

/** The first WebView whose keyboard shrinks only the visual viewport, as in Chrome. */
private const val VISUAL_VIEWPORT_KEYBOARD_WEBVIEW = 139

/**
 * True when WebView handles the keyboard the way Chrome does: the page keeps its layout, the visible
 * part shrinks above the keyboard, the field that has focus is scrolled into it (inner scrollers of a
 * modal too) and the rest stays reachable by scrolling. It reads the keyboard from window insets, which
 * it does from Android 11 on. An update of WebView restarts the app, so the answer is kept.
 */
object WebViewKeyboard {
    @Volatile private var resizesVisualViewport: Boolean? = null

    fun resizesVisualViewport(context: Context): Boolean =
        resizesVisualViewport ?: check(context).also { resizesVisualViewport = it }

    private fun check(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val version = runCatching { WebViewCompat.getCurrentWebViewPackage(context)?.versionName }.getOrNull()
        return webViewMajor(version)?.let { it >= VISUAL_VIEWPORT_KEYBOARD_WEBVIEW } == true
    }
}

/** The major version of a WebView package's `versionName` ("159.0.8154.107" → 159), or null. */
internal fun webViewMajor(versionName: String?): Int? = versionName?.substringBefore('.')?.toIntOrNull()
