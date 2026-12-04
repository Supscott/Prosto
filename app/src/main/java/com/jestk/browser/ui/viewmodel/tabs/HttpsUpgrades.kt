package com.jestk.browser.ui.viewmodel.tabs

import android.net.Uri
import android.webkit.WebViewClient
import com.jestk.browser.ui.viewmodel.NavigationCommand
import java.net.IDN
import java.util.Locale

/**
 * Per tab, the `https://` URL loading for an address typed without a scheme. Like Chrome, when that
 * very URL fails on the network before it is shown, the typed address is tried over http, once.
 * A redirect or a link fails as another URL. Main thread only.
 */
internal class HttpsUpgrades {
    /** [startedUrls] are the pages that have started since [url] was asked for. */
    private class Upgrade(val url: String, val startedUrls: MutableList<String> = mutableListOf())

    private val pending = mutableMapOf<String, Upgrade>()

    fun expect(tabId: String, url: String) {
        pending[tabId] = Upgrade(url)
    }

    fun drop(tabId: String) {
        pending.remove(tabId)
    }

    /** Back and Reload are other loads than the upgraded one. */
    fun dropFor(command: NavigationCommand, activeTabId: String?) {
        val tabId = when (command) {
            NavigationCommand.GoBack -> activeTabId
            is NavigationCommand.GoBackInTab -> command.tabId
            is NavigationCommand.ReloadTab -> command.tabId
            else -> null
        }
        tabId?.let(::drop)
    }

    fun noteStarted(tabId: String, url: String) {
        pending[tabId]?.startedUrls?.add(url)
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
            runCatching { IDN.toASCII(host) }.getOrDefault(host).lowercase(Locale.ROOT),
            uri.port.takeIf { it != HTTPS_PORT && it != -1 }?.toString(),
            uri.path.orEmpty().ifEmpty { "/" },
            uri.query,
        )
    }

    private companion object {
        const val HTTPS_PORT = 443
    }
}
