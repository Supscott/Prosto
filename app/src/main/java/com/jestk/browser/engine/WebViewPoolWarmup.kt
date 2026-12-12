package com.jestk.browser.engine

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.webkit.Profile
import androidx.webkit.WebViewFeature
import com.jestk.browser.engine.WebViewPool.Companion.TAG
import com.jestk.browser.util.UrlForLog

/**
 * Warms the engine after the first frame: spawns the renderer process for [profileName] so
 * the first navigation from Home does not wait for it, and prepares a spare WebView for the
 * next tab. Main thread only.
 *
 * Starting Chromium in the background before the first frame was measured and rejected: in
 * release builds the first frame is ready in ~250 ms and deferring the first WebView delayed
 * the page by ~300 ms.
 */
@OptIn(markerClass = [Profile.ExperimentalWarmUpRendererProcess::class])
fun WebViewPool.warmUp(activity: Context, profileName: String?) {
    if (!IncognitoProfile.isIncognito(profileName) && WebViewFeature.isFeatureSupported(WebViewFeature.WARM_UP_RENDERER_PROCESS) && isMultiProfileSupported()) {
        try {
            profileProvider(profileName ?: Profile.DEFAULT_PROFILE_NAME)?.warmUpRendererProcess()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to warm up the renderer process", t)
        }
    }
    if (!IncognitoProfile.isIncognito(profileName)) spareWebView.schedule(activity, profileName)
}

/**
 * Opens DNS + TCP + TLS to [url]'s origin in [profileName]'s network context, so a following
 * navigation skips the handshake. No HTTP request is sent. Main thread only.
 */
@OptIn(markerClass = [Profile.ExperimentalPreconnect::class])
fun WebViewPool.preconnect(url: String, profileName: String?) {
    if (!isMultiProfileSupported() || !WebViewFeature.isFeatureSupported(WebViewFeature.PRECONNECT)) return
    try {
        profileProvider(profileName ?: Profile.DEFAULT_PROFILE_NAME)?.preconnect(url)
        Log.d(TAG, "Preconnect ${UrlForLog.redact(url)}")
    } catch (t: Throwable) {
        Log.w(TAG, "Preconnect failed for ${UrlForLog.redact(url)}", t)
    }
}
