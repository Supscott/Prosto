package com.jestk.browser.ui.viewmodel.tabs

import android.icu.text.IDNA
import android.net.Uri
import android.webkit.WebViewClient
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.NavigationCommand
import java.util.Locale

/**
 * Per tab, the `https://` URL loading for an address typed without a scheme. Like Chrome, when that
 * very URL fails on the network before it is shown, the typed address is tried over http, once.
 * A redirect or a link fails as another URL. Main thread only.
 */
internal class HttpsUpgrades {
    /** [startedUrls] are the pages that have started since [url] was asked for. */
    private class Upgrade(val url: String, val startedUrls: MutableList<String> = mutableListOf())

    private class Offer(val failedUrl: String, val httpUrl: String)

    private val pending = mutableMapOf<String, Upgrade>()

    /** Retries waiting for their tab to be on screen with nothing over it. */
    private val deferred = mutableMapOf<String, Offer>()

    fun expect(tabId: String, url: String) {
        drop(tabId)
        pending[tabId] = Upgrade(url)
    }

    fun drop(tabId: String) {
        pending.remove(tabId)
        deferred.remove(tabId)
    }

    fun defer(tabId: String, failedUrl: String, httpUrl: String) {
        deferred[tabId] = Offer(failedUrl, httpUrl)
    }

    /** The http address to offer now: the deferred one of the tab in front, once its page is visible. */
    fun takeDue(state: BrowserUiState): String? {
        val tabId = state.activeTabId ?: return null
        return if (state.isPageCovered) null else deferred.remove(tabId)?.httpUrl
    }

    /** Back, Forward and Reload are other loads than the upgraded one. */
    fun dropFor(command: NavigationCommand, activeTabId: String?) {
        val tabId = when (command) {
            NavigationCommand.GoBack -> activeTabId
            is NavigationCommand.ReloadTab -> command.tabId
            is NavigationCommand.GoForward -> command.tabId
            else -> null
        }
        tabId?.let(::drop)
    }

    fun noteStarted(tabId: String, url: String) {
        pending[tabId]?.startedUrls?.add(url)
        // The tab has moved on from the failed page, so there is nothing left to offer.
        deferred[tabId]?.let { if (!isSameAddress(it.failedUrl, url)) deferred.remove(tabId) }
    }

    /**
     * [url] is shown or finished. This ends the wait if it is the upgraded page, a redirect from it
     * or a later one. The page that was there before can still report late, and does not count.
     */
    fun dropShown(tabId: String, url: String) {
        val upgrade = pending[tabId] ?: return
        if ((upgrade.startedUrls + upgrade.url).any { isSameAddress(it, url) }) drop(tabId)
    }

    /**
     * Any failure ends the wait. Returns the http URL to try, or null: another URL failed, the
     * certificate was rejected ([errorCode] is null), the host does not exist (a typo) or Safe
     * Browsing refused the page.
     */
    fun takeHttpRetry(tabId: String, failedUrl: String, errorCode: Int?): String? {
        val upgraded = pending.remove(tabId)?.url ?: return null
        if (errorCode == null || errorCode == WebViewClient.ERROR_HOST_LOOKUP) return null
        if (errorCode == WebViewClient.ERROR_UNSAFE_RESOURCE || !isSameAddress(upgraded, failedUrl)) return null
        return "http://" + upgraded.removePrefix("https://")
    }

    /** The WebView reports a URL in its normal form: a punycode host, `/` for an empty path. */
    private fun isSameAddress(first: String, second: String): Boolean = address(first) == address(second)

    private fun address(url: String): List<String?> {
        val uri = Uri.parse(url)
        val host = uri.host.orEmpty()
        return listOf(
            uri.scheme?.lowercase(Locale.ROOT),
            punycode(host).lowercase(Locale.ROOT),
            uri.port.takeIf { it != HTTPS_PORT && it != -1 }?.toString(),
            uri.path.orEmpty().ifEmpty { "/" },
            uri.query,
        )
    }

    /** UTS46 as Chromium maps host names: IDNA2008 keeps "ß", which `java.net.IDN` turns into "ss". */
    private fun punycode(host: String): String {
        val info = IDNA.Info()
        val ascii = uts46.nameToASCII(host, StringBuilder(), info).toString()
        return if (info.hasErrors()) host else ascii
    }

    private companion object {
        const val HTTPS_PORT = 443
        val uts46: IDNA by lazy { IDNA.getUTS46Instance(IDNA.NONTRANSITIONAL_TO_ASCII) }
    }
}

/** The page, not a panel, sheet or card over it, is what the user looks at. */
private val BrowserUiState.isPageCovered: Boolean
    get() = activeOverlay != OverlayType.NONE || activeScreen != ScreenType.NONE || isMenuExpanded ||
        insecureHttpPrompt != null || blockedAdNavigation != null

/**
 * [failedUrl] of [tabId] is to be tried over [httpUrl]. Returns it when that can happen at once, or
 * keeps it until the tab is in front with nothing over it. Main thread only.
 */
internal fun TabCoordinatorContext.offerHttpRetry(tabId: String, failedUrl: String, httpUrl: String): String? {
    // The error page on screen leaves the history once the http page is there.
    (webViewPool?.getWebView(tabId) as? NestedWebView)?.replacedErrorUrl = failedUrl
    // A tab behind, or one under a panel, gets the offer when it is looked at again.
    httpsUpgrades.defer(tabId, failedUrl, httpUrl)
    return getCurrentState().takeIf { it.activeTabId == tabId }?.let(httpsUpgrades::takeDue)
}
