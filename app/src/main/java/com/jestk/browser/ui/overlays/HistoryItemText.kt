package com.jestk.browser.ui.overlays

import android.net.Uri
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.SearchEngine

/** The address under a history title: no scheme, user info, "www." or final slash; the host is first. */
internal fun historyAddress(url: String): String {
    val rest = url.substringAfter("://")
    val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }
    val host = authority.substringAfterLast('@').removePrefix("www.")
    return (host + rest.substring(authority.length)).removeSuffix("/")
}

/** What "Insert in search" puts in the field: a results page gives its query, a page its URL. */
internal fun historyInsertText(item: HistoryItem, engines: List<SearchEngine>): String =
    SearchEngine.findMatchingEngineAndQuery(item.url, engines)?.second
        // Bing is not a built-in engine, but its results pages still give their query.
        ?: item.url.takeIf { "bing.com/search?q=" in it }?.let { Uri.parse(it).getQueryParameter("q") }
        ?: item.url
