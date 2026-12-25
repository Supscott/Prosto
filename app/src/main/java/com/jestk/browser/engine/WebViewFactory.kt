package com.jestk.browser.engine

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.jestk.browser.engine.WebViewPool.Companion.TAG
import com.jestk.browser.engine.adblock.ContentBlockingHooks
import com.jestk.browser.engine.adblock.ContentBlockingSetup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Creates and configures a WebView. A WebView that fails during configuration is destroyed
 * before the error propagates, so the fallback attempt never leaks a half-initialized instance.
 */
@SuppressLint("SetJavaScriptEnabled")
internal fun WebViewPool.createConfiguredWebView(context: Context, profileName: String?): WebView {
    val webView = NestedWebView(context)
    try {
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        val rawUserAgent = webView.settings.userAgentString
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            userAgentString = UserAgentSanitizer.sanitize(rawUserAgent)
            mediaPlaybackRequiresUserGesture = false
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            setSupportZoom(true)
        }
        // Back/forward cache keeps the previous page alive in memory, so Back is instant
        // instead of a reload, like Chrome.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.BACK_FORWARD_CACHE)) {
            WebSettingsCompat.setBackForwardCacheEnabled(webView.settings, true)
        }
        // Passkeys: the page's WebAuthn calls go to the phone's credential provider for any site.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)) {
            WebSettingsCompat.setWebAuthenticationSupport(
                webView.settings,
                WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER,
            )
        }
        configureProfileAndCookies(webView, profileName)
        try {
            val blobBridge = pendingBlobDownloads.createBridge(webView) { dataUrl, contentDisposition, mimeType ->
                activeScope().launch(Dispatchers.Main) {
                    downloads.handleDataUrlDownload(dataUrl, contentDisposition, mimeType)
                }
            }
            webView.addJavascriptInterface(blobBridge, ContentBlockingSetup.blobBridgeName)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to add BlobDownloadBridge interface", t)
        }
        setupDownloadListener(webView)
        setupAdBlocker(webView)
        recordWebDefaults(webView, rawUserAgent)
        return webView
    } catch (t: Throwable) {
        runCatching { webView.destroy() }
        throw t
    }
}

private fun WebViewPool.setupAdBlocker(webView: WebView) {
    ContentBlockingSetup.install(
        webView,
        ContentBlockingHooks(
            isAdsEnabled = { isAdBlockerEnabled?.invoke() ?: true },
            isTrackersEnabled = { isTrackingProtectionEnabled?.invoke() ?: true },
            isCleanPlayerEnabled = { isCleanPlayerEnabled?.invoke() ?: true },
            onCleanPlayerRequested = onCleanPlayerRequested,
        ),
    )
}

/**
 * Applies the app theme to [webView]. Pages see `prefers-color-scheme` through the hosting
 * Activity theme (see `MainActivity.applyAppNightMode`), so no script is injected here: a
 * patched `window.matchMedia` is a bot-detection signal (review finding BOT-1).
 */
fun WebViewPool.applyThemeMode(webView: WebView, isDark: Boolean, url: String? = webView.url) {
    try {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, isDark && siteDarkening.allows(url))
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Failed to apply theme mode", t)
    }
}
