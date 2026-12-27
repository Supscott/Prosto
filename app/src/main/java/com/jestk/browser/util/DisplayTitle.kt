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
    val head = url.take(MAX_ADDRESS_LENGTH)
    val prefix = WEB_PREFIX.find(head) ?: return head
    val rest = head.substring(prefix.value.length)
    val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }
    val tail = rest.substring(authority.length).takeUnless { it == "/" }.orEmpty()
    val scheme = prefix.value.takeUnless { it.startsWith("https", ignoreCase = true) }.orEmpty()
    return scheme + authority.substringAfterLast('@').removePrefix("www.") + tail
}

private const val MAX_ADDRESS_LENGTH = 200

/** The host of [url] without "www.", or [url] itself when it has none. */
internal fun extractDomain(url: String): String {
    if (url.isEmpty() || url == "about:blank") return ""
    val host = runCatching { URI(url).host }.getOrNull() ?: unparsedWebHost(url)
    return host?.removePrefix("www.") ?: url
}

/**
 * The host [url] leads to, with its port and without "www." or user info: what stands for the address
 * where there is no room for a path. Empty for anything that is not a web page.
 */
internal fun displayHost(url: String): String {
    val head = url.take(MAX_ADDRESS_LENGTH * 2)
    val prefix = WEB_PREFIX.find(head) ?: return ""
    return head.substring(prefix.value.length)
        .takeWhile { it != '/' && it != '?' && it != '#' }
        .substringAfterLast('@')
        .removePrefix("www.")
}

/**
 * [host] in at most [maxWidth]: cut from the start, never the end, so what is left is the end of the
 * name, where the site's own domain is. [width] measures a text.
 */
internal fun cutFromStart(
    host: String,
    maxWidth: Int,
    width: (String) -> Int,
): String {
    if (width(host) <= maxWidth) return host
    var from = 1
    while (from < host.length - 1 && width("…" + host.substring(from)) > maxWidth) from++
    return "…" + host.substring(from)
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
