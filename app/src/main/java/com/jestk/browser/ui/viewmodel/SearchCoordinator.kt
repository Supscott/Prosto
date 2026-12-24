package com.jestk.browser.ui.viewmodel

import android.util.Log
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.repository.HistoryRepository
import com.jestk.browser.domain.repository.SearchEngineRepository
import com.jestk.browser.domain.repository.SettingsRepository
import com.jestk.browser.engine.FaviconManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val TAG = "SearchCoordinator"

/**
 * Coordinator for managing search engines, search history queries, and suggestions pagination.
 */
internal class SearchCoordinator(
    private val historyRepository: HistoryRepository,
    private val searchEngineRepository: SearchEngineRepository?,
    private val settingsRepository: SettingsRepository,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val onSelectTab: (String) -> Unit,
    private val onOpenNewTab: (String) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private var historyJob: Job? = null

    companion object {
        private const val HISTORY_PAGE_SIZE = 20
    }

    fun observeDatabaseFlows() {
        scope.launch(ioDispatcher) {
            settingsRepository.getSettings().collectLatest { settings ->
                updateUiState { state ->
                    val resolvedEngine = state.searchEngines.firstOrNull {
                        it.id.equals(settings.searchEngine.id, ignoreCase = true) ||
                            it.name.equals(settings.searchEngine.id, ignoreCase = true) ||
                            it.displayName.equals(settings.searchEngine.displayName, ignoreCase = true)
                    } ?: settings.searchEngine
                    state.copy(settings = settings.copy(searchEngine = resolvedEngine))
                }
            }
        }

        if (searchEngineRepository != null) {
            scope.launch(ioDispatcher) {
                searchEngineRepository.getSearchEngines().collectLatest { engines ->
                    updateUiState { state ->
                        val currentSelected = state.settings.searchEngine
                        val updatedSelected = engines.firstOrNull { it.id == currentSelected.id }
                            ?: engines.firstOrNull()
                            ?: currentSelected
                        state.copy(
                            searchEngines = engines,
                            settings = state.settings.copy(searchEngine = updatedSelected),
                        )
                    }
                }
            }
        }
    }

    fun updateHistorySuggestions(query: String) {
        historyJob?.cancel()
        historyJob = scope.launch(ioDispatcher) {
            val currentState = getCurrentState()
            val isExpanded = currentState.isSearchHistoryExpanded
            val activeWorkspaceId = currentState.activeWorkspaceId
            if (isExpanded) {
                updateUiState { it.copy(isLoadingMoreHistory = false) }
                // A site's row counts all of its pages, so that view loads the whole history.
                val pageSize = if (currentState.historyGrouping == HistoryGrouping.SITE) Int.MAX_VALUE else HISTORY_PAGE_SIZE
                val initialPage = if (query.isBlank()) {
                    historyRepository.getPagedHistory(limit = pageSize, offset = 0, workspaceId = activeWorkspaceId)
                } else {
                    historyRepository.searchHistoryPaged(query = query, limit = pageSize, offset = 0, workspaceId = activeWorkspaceId)
                }
                updateUiState {
                    it.copy(
                        searchHistorySuggestions = initialPage,
                        hasMoreHistory = initialPage.size >= pageSize,
                        isLoadingMoreHistory = false,
                    )
                }
            } else {
                val historyFlow = if (query.isBlank()) {
                    historyRepository.getRecentHistory(10, workspaceId = activeWorkspaceId)
                } else {
                    historyRepository.searchHistory(query, workspaceId = activeWorkspaceId)
                }
                historyFlow.collectLatest { results ->
                    updateUiState {
                        it.copy(
                            searchHistorySuggestions = results,
                            hasMoreHistory = true,
                            isLoadingMoreHistory = false,
                        )
                    }
                }
            }
        }
    }

    fun loadMoreSearchHistory() {
        val current = getCurrentState()
        if (!current.isSearchHistoryExpanded) return
        if (current.isLoadingMoreHistory) return
        if (!current.hasMoreHistory) return

        updateUiState { it.copy(isLoadingMoreHistory = true) }
        scope.launch(ioDispatcher) {
            try {
                val currentState = getCurrentState()
                val currentSuggestions = currentState.searchHistorySuggestions
                val query = currentState.searchQuery
                val activeWorkspaceId = currentState.activeWorkspaceId
                val offset = currentSuggestions.size
                val nextPage = if (query.isBlank()) {
                    historyRepository.getPagedHistory(limit = HISTORY_PAGE_SIZE, offset = offset, workspaceId = activeWorkspaceId)
                } else {
                    historyRepository.searchHistoryPaged(query = query, limit = HISTORY_PAGE_SIZE, offset = offset, workspaceId = activeWorkspaceId)
                }

                updateUiState { state ->
                    val combined = (state.searchHistorySuggestions + nextPage).distinctBy { it.id }
                    state.copy(
                        searchHistorySuggestions = combined,
                        isLoadingMoreHistory = false,
                        hasMoreHistory = nextPage.size >= HISTORY_PAGE_SIZE,
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load more search history", e)
                updateUiState { it.copy(isLoadingMoreHistory = false) }
            }
        }
    }

    fun clearAllHistory() {
        val activeWorkspaceId = getCurrentState().activeWorkspaceId
        updateUiState {
            it.copy(
                searchHistorySuggestions = emptyList(),
                isLoadingMoreHistory = false,
                hasMoreHistory = false,
            )
        }
        scope.launch(ioDispatcher) {
            historyRepository.clearHistory(activeWorkspaceId)
        }
    }

    /** The row leaves the list at once; the other loaded pages stay where they are. */
    fun deleteHistoryAddress(url: String) {
        val activeWorkspaceId = getCurrentState().activeWorkspaceId
        updateUiState { state ->
            state.copy(searchHistorySuggestions = state.searchHistorySuggestions.filterNot { it.url == url })
        }
        scope.launch(ioDispatcher) {
            historyRepository.deleteAddress(url, activeWorkspaceId)
        }
    }

    fun switchSearchEngineForQuery(targetEngine: SearchEngine, explicitQuery: String?) {
        val current = getCurrentState()
        val currentCandidate = current.currentUrl.ifEmpty { current.activeTab?.url.orEmpty() }
        val currentMatch = SearchEngine.findMatchingEngineAndQuery(currentCandidate, current.searchEngines)
        val query = explicitQuery ?: currentMatch?.second ?: return

        if (currentMatch?.first?.id == targetEngine.id) return

        Log.d(TAG, "Switching search engine to ${targetEngine.id} for a query of ${query.length} chars")
        val activeId = current.activeTabId
        val matchingTab = current.tabs
            .filter { tab ->
                if (tab.id == activeId) return@filter false
                val tabMatch = SearchEngine.findMatchingEngineAndQuery(tab.url, current.searchEngines)
                tabMatch != null &&
                    tabMatch.first.id == targetEngine.id &&
                    tabMatch.second.equals(query, ignoreCase = true)
            }
            .maxByOrNull { it.lastActiveTimestamp }

        if (matchingTab != null) {
            Log.d(TAG, "Reusing existing tab ${matchingTab.id} for engine ${targetEngine.id}")
            onSelectTab(matchingTab.id)
        } else {
            val targetUrl = targetEngine.buildSearchUrl(query)
            Log.d(TAG, "Opening new tab for engine ${targetEngine.id}")
            onOpenNewTab(targetUrl)
        }
    }

    fun saveSearchEngine(
        id: String?,
        title: String,
        shortcut: String?,
        urlTemplate: String,
    ) {
        val trimmedTitle = title.trim()
        val trimmedShortcut = shortcut?.trim()?.takeIf { it.isNotBlank() }
        val trimmedUrl = urlTemplate.trim()

        val normalizedUrl = when {
            trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://") -> trimmedUrl
            else -> "https://$trimmedUrl"
        }

        val finalUrl = if (normalizedUrl.contains("%s")) {
            normalizedUrl
        } else {
            "$normalizedUrl%s"
        }

        val currentEngines = getCurrentState().searchEngines
        val existing = id?.let { engineId -> currentEngines.firstOrNull { it.id == engineId } }

        val iconUrl = if (existing != null && existing.isBuiltIn && existing.searchUrlTemplate == finalUrl) {
            existing.iconUrl
        } else {
            FaviconManager.extractFallbackFaviconUrl(finalUrl)
                ?: existing?.iconUrl
                ?: "" // no public site to ask: the badge draws a letter tile
        }

        val engineToSave = if (existing != null) {
            existing.copy(
                displayName = trimmedTitle,
                searchUrlTemplate = finalUrl,
                shortcut = trimmedShortcut,
                iconUrl = iconUrl,
            )
        } else {
            SearchEngine(
                id = java.util.UUID.randomUUID().toString(),
                displayName = trimmedTitle,
                searchUrlTemplate = finalUrl,
                iconUrl = iconUrl,
                shortcut = trimmedShortcut,
                orderPosition = currentEngines.size,
                isBuiltIn = false,
            )
        }

        val updatedList = if (existing != null) {
            currentEngines.map { if (it.id == engineToSave.id) engineToSave else it }
        } else {
            currentEngines + engineToSave
        }

        updateUiState { state ->
            val updatedSettings = if (state.settings.searchEngine.id == engineToSave.id) {
                state.settings.copy(searchEngine = engineToSave)
            } else {
                state.settings
            }
            state.copy(
                searchEngines = updatedList,
                settings = updatedSettings,
                showAddEditSearchEnginePrompt = false,
                editingSearchEngine = null,
            )
        }

        scope.launch(ioDispatcher) {
            Log.d(TAG, "Saving search engine ${engineToSave.id} (${engineToSave.displayName})")
            searchEngineRepository?.saveSearchEngine(engineToSave)
            if (getCurrentState().settings.searchEngine.id == engineToSave.id) {
                settingsRepository.setSearchEngine(engineToSave)
            }
        }
    }

    fun deleteSearchEngine(id: String) {
        val currentEngines = getCurrentState().searchEngines
        if (currentEngines.size <= 1) return

        val remainingEngines = currentEngines.filterNot { it.id == id }
        val wasSelected = getCurrentState().settings.searchEngine.id == id
        val fallbackEngine = if (wasSelected) remainingEngines.first() else getCurrentState().settings.searchEngine

        updateUiState { state ->
            state.copy(
                searchEngines = remainingEngines,
                settings = state.settings.copy(searchEngine = fallbackEngine),
            )
        }

        scope.launch(ioDispatcher) {
            Log.d(TAG, "Deleting search engine $id")
            searchEngineRepository?.deleteSearchEngine(id)
            if (wasSelected) {
                settingsRepository.setSearchEngine(fallbackEngine)
            }
        }
    }

    fun reorderSearchEngines(ordered: List<SearchEngine>) {
        val updated = ordered.mapIndexed { index, engine -> engine.copy(orderPosition = index) }
        updateUiState { it.copy(searchEngines = updated) }
        scope.launch(ioDispatcher) {
            searchEngineRepository?.reorderSearchEngines(updated)
        }
    }

    fun setSearchEngine(engine: SearchEngine) {
        Log.d(TAG, "Selected search engine ${engine.id} (${engine.displayName})")
        updateUiState { it.copy(settings = it.settings.copy(searchEngine = engine)) }
        scope.launch(ioDispatcher) {
            settingsRepository.setSearchEngine(engine)
        }
    }
}
