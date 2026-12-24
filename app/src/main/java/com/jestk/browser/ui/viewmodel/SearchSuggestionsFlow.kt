package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.domain.model.suggestUrl
import com.jestk.browser.engine.SearchSuggestionClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TYPING_PAUSE_MS = 200L
private const val MAX_QUERY_LENGTH = 100

/**
 * What the search page may ask suggestions for, null for nothing: not in an incognito tab, not for
 * an address or the history filter, and not for an engine that has no suggestions.
 */
internal fun BrowserUiState.suggestableQuery(): String? {
    if (activeOverlay != OverlayType.SEARCH || isSearchHistoryExpanded) return null
    if (!settings.isLoaded || activeTab?.isIncognito == true) return null
    val query = searchQuery.trim()
    if (query.isEmpty() || query.length > MAX_QUERY_LENGTH) return null
    if ("://" in query || query.startsWith("about:") || query.startsWith("data:") || looksLikeUrlInput(query)) return null
    return query.takeIf { settings.searchEngine.suggestUrl(it) != null }
}

/** The address to ask now; null unless the user turned suggestions on. */
private fun BrowserUiState.suggestRequest(): String? {
    if (settings.searchSuggestions != SearchSuggestionsMode.ON) return null
    return suggestableQuery()?.let { settings.searchEngine.suggestUrl(it) }
}

/**
 * Keeps [BrowserUiState.webSuggestions] up to date. The last answer stays while the next one is on
 * its way, so the list does not blink on every letter.
 */
internal fun CoroutineScope.launchSearchSuggestions(
    state: MutableStateFlow<BrowserUiState>,
    dispatcher: CoroutineDispatcher,
    fetch: suspend (String) -> List<String> = SearchSuggestionClient()::fetch,
) = launch(dispatcher) {
    state.map { it.suggestRequest() }
        .distinctUntilChanged()
        .collectLatest { url ->
            if (url == null) {
                state.update { it.copy(webSuggestions = emptyList()) }
                return@collectLatest
            }
            delay(TYPING_PAUSE_MS)
            val suggestions = fetch(url)
            state.update { it.copy(webSuggestions = suggestions) }
        }
}
