package com.jestk.browser.engine

import android.util.Log
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

private const val TAG = "ProfileJoin"

/**
 * Puts a WebView that is no tab (the clean video player) into [profileName], the profile of the
 * tab it opened over. Without it the view uses the WebView's default profile, which no workspace
 * owns: an incognito session would leave cookies and storage there. Call it right after creating
 * the view, before any load, on the main thread. Returns false when the WebView stays in the
 * default profile (no multi-profile support, no [profileName], or a failure).
 */
internal fun joinProfile(webView: WebView, profileName: String?): Boolean {
    if (profileName == null) return false
    return try {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return false
        val profile = ProfileStore.getInstance().getOrCreateProfile(profileName)
        WebViewCompat.setProfile(webView, profileName)
        profile.cookieManager.setAcceptCookie(true)
        profile.cookieManager.setAcceptThirdPartyCookies(webView, true)
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Failed to put a WebView into profile $profileName", t)
        false
    }
}
