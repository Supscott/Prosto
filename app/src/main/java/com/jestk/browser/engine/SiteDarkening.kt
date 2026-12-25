package com.jestk.browser.engine

import android.webkit.WebView
import com.jestk.browser.util.UrlSecurityUtils

/** Which pages the WebView may darken while the app is in the dark theme. */
data class SiteDarkening(
    val isEnabled: Boolean = true,
    val offSites: Set<String> = emptySet(),
) {
    /** [url] is the page on screen; a WebView that has loaded nothing yet has none. */
    fun allows(url: String?): Boolean =
        isEnabled && (url == null || UrlSecurityUtils.getBaseDomain(UrlSecurityUtils.extractHost(url)) !in offSites)
}

/** A changed switch reaches the open tabs at once, and every page loaded later. */
fun WebViewPool.updateSiteDarkening(darkening: SiteDarkening) {
    if (siteDarkening == darkening) return
    siteDarkening = darkening
    pool.values.forEach { followSiteDarkening(it, it.url) }
}

/** [webView] is on [url] now, which may belong to a site with darkening switched off. */
fun WebViewPool.followSiteDarkening(webView: WebView, url: String?) {
    currentIsDark?.let { applyThemeMode(webView, it, url) }
}
