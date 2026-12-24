package com.jestk.browser.domain.model

import java.net.URLEncoder

/** Whether what is typed on the search page goes to the search engine for suggestions. */
enum class SearchSuggestionsMode {
    /** Not chosen yet: nothing is sent, the search page offers to turn them on. */
    ASK,
    ON,
    OFF,
}

private val SUGGEST_ADDRESSES = mapOf(
    SearchEngine.GOOGLE.id to "https://suggestqueries.google.com/complete/search?client=firefox&ie=utf-8&oe=utf-8&q=",
    SearchEngine.DUCKDUCKGO.id to "https://duckduckgo.com/ac/?type=list&q=",
    SearchEngine.BRAVE.id to "https://search.brave.com/api/suggest?q=",
    SearchEngine.KAGI.id to "https://kagisuggest.com/api/autosuggest?q=",
    SearchEngine.ECOSIA.id to "https://ac.ecosia.org/autocomplete?type=list&q=",
    SearchEngine.STARTPAGE.id to "https://www.startpage.com/suggestions?format=opensearch&segment=startpage.defaultffx&q=",
)

/**
 * The address that answers [query] with this engine's suggestions, in the OpenSearch format.
 * Null for an engine the user added, or a built-in one moved to another host: what is typed
 * goes to nobody but the engine that gets the search.
 */
fun SearchEngine.suggestUrl(query: String): String? {
    val address = SUGGEST_ADDRESSES[id] ?: return null
    val builtIn = SearchEngine.DEFAULT_ENGINES.first { it.id == id }
    if (SearchEngineHosts.hostOf(buildSearchUrl("q")) != SearchEngineHosts.hostOf(builtIn.buildSearchUrl("q"))) return null
    return address + URLEncoder.encode(query, "UTF-8")
}
