package com.jestk.browser.engine.media

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Mutes a whole WebView. Setting `muted` on the page's elements instead would give sound to the ones the page
 * muted itself when the tab is unmuted, and the page could see it.
 */
internal interface TabAudioMute {
    /** False on an older WebView: the menu then has no mute button. */
    val isSupported: Boolean

    fun set(webView: WebView, muted: Boolean)
}

internal object WebViewAudioMute : TabAudioMute {
    override val isSupported: Boolean
        get() = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO) }.getOrDefault(false)

    override fun set(webView: WebView, muted: Boolean) = WebViewCompat.setAudioMuted(webView, muted)
}
