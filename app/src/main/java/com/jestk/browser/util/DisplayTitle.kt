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

/**
 * [url] as address text: no "https://", "www.", user info or lone trailing slash. Other schemes,
 * "http://" included, stay visible. Cut short, since a data: URL can be megabytes.
 */
internal fun displayAddress(url: String): String {
    if (url.isEmpty() || url == "about:blank") return ""
    val prefix = WEB_PREFIX.find(url) ?: return url.take(MAX_ADDRESS_LENGTH)
    // The host is never cut: its end says whose page it is.
    val authority = url.substring(prefix.value.length).takeWhile { it !in AUTHORITY_END }
    val tail = url.substring(prefix.value.length + authority.length).take(MAX_ADDRESS_LENGTH).takeUnless { it == "/" }.orEmpty()
    val scheme = prefix.value.takeUnless { it.startsWith("https", ignoreCase = true) }.orEmpty()
    return scheme + authority.substringAfterLast('@').removePrefix("www.") + tail
}

/** How many first characters of [displayAddress] of [url] are its host and port; 0 for an address without "https://". */
internal fun displayAddressHostLength(url: String): Int =
    if (url.startsWith("https://", ignoreCase = true)) displayAddress(url).takeWhile { it !in AUTHORITY_END }.length else 0

private const val MAX_ADDRESS_LENGTH = 200

private const val AUTHORITY_END = "/?#"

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
