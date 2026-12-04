package com.jestk.browser.util

import java.net.URI

private val WEB_PREFIX = Regex("^https?://", RegexOption.IGNORE_CASE)

/**
 * The text shown for a stored tab title. Until the page sends its title, a tab's title is the typed
 * address: an http(s) one is shown as its host. Display only, any other title is returned unchanged.
 */
internal fun displayTitle(title: String): String {
    val isWebAddress = WEB_PREFIX.containsMatchIn(title) && title.none { it.isWhitespace() }
    return if (isWebAddress) extractDomain(title) else title
}

/** The host of [url] without "www.", or [url] itself when it has none. */
internal fun extractDomain(url: String): String {
    if (url.isEmpty() || url == "about:blank") return ""
    val host = runCatching { URI(url).host }.getOrNull() ?: unparsedWebHost(url)
    return host?.removePrefix("www.") ?: url
}

/** [URI] gives no host for non-ASCII names and rejects characters that addresses may carry. */
private fun unparsedWebHost(url: String): String? {
    val prefix = WEB_PREFIX.find(url) ?: return null
    return url.substring(prefix.value.length)
        .takeWhile { it != '/' && it != '?' && it != '#' }
        .substringAfterLast('@')
        .substringBefore(':')
        .ifEmpty { null }
}
