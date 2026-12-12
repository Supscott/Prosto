package com.jestk.browser.util

/**
 * A URL as it may go to logcat. Release builds keep their log lines, and query strings and
 * fragments carry signed download tokens, session ids and search words.
 */
object UrlForLog {
    /**
     * Scheme, host and path of [url]: the query, the fragment and any `user:password@` are
     * dropped. A URL without an authority (`data:`, `blob:`, `mailto:`) is content all the way,
     * so only its scheme and length remain.
     */
    fun redact(url: String?): String {
        if (url.isNullOrBlank()) return ""
        val scheme = SCHEME.find(url)?.groupValues?.get(1)
        if (scheme != null && !url.startsWith("$scheme://")) return "$scheme:(${url.length} chars)"
        val bare = url.takeWhile { it != '?' && it != '#' }
        return bare.replaceFirst(USER_INFO, "$1")
    }

    private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*):(?![0-9])")
    private val USER_INFO = Regex("^([A-Za-z][A-Za-z0-9+.-]*://)[^/]*@")
}
