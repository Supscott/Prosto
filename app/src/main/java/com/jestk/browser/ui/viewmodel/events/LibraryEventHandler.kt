package com.jestk.browser.ui.viewmodel.events

import com.jestk.browser.domain.repository.SettingsRepository
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DeleteHistoryAddress
import com.jestk.browser.ui.viewmodel.DismissClearHistoryPrompt
import com.jestk.browser.ui.viewmodel.DismissFavoriteNotice
import com.jestk.browser.ui.viewmodel.HistoryGrouping
import com.jestk.browser.ui.viewmodel.PinFrequentSite
import com.jestk.browser.ui.viewmodel.RemoveFrequentSite
import com.jestk.browser.ui.viewmodel.LibraryUiEvent
import com.jestk.browser.ui.viewmodel.RequestClearHistory
import com.jestk.browser.ui.viewmodel.SearchCoordinator
import com.jestk.browser.ui.viewmodel.SetHistoryGrouping
import com.jestk.browser.ui.viewmodel.TabCoordinator
import com.jestk.browser.ui.viewmodel.ToggleTabFavorite
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class LibraryEventHandler(
    private val tabCoordinator: TabCoordinator,
    private val searchCoordinator: SearchCoordinator,
    private val settingsRepository: SettingsRepository,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val onHistoryCleared: (workspaceId: String) -> Unit = {},
) {
    private val pageFavorite = PageFavoriteToggle(tabCoordinator, getCurrentState, updateUiState)

    fun handle(event: LibraryUiEvent) {
        when (event) {
            is ToggleTabFavorite -> pageFavorite.toggle(event.tabId)

            is DismissFavoriteNotice -> pageFavorite.dismissNotice()

            is PinFrequentSite -> tabCoordinator.frequentSites.pin(event.domain)

            is RemoveFrequentSite -> tabCoordinator.frequentSites.hide(event.domain)

            is BrowserUiEvent.ShowAddFavoritePrompt -> {
                updateUiState { it.copy(showAddFavoritePrompt = true) }
            }

            is BrowserUiEvent.DismissAddFavoritePrompt -> {
                updateUiState { it.copy(showAddFavoritePrompt = false) }
            }

            is BrowserUiEvent.AddCurrentTabToFavorites -> {
                tabCoordinator.favorites.addCurrentToFavorites()
            }

            is BrowserUiEvent.AddFavorite -> {
                tabCoordinator.favorites.addFavorite(event.title, event.url, getCurrentState().activeWorkspaceId)
            }

            is BrowserUiEvent.RemoveFavorite -> {
                tabCoordinator.favorites.deleteFavorite(event.id)
            }

            is BrowserUiEvent.MoveFavoriteToWorkspace -> {
                tabCoordinator.favorites.moveFavoriteToWorkspace(event.favoriteId, event.targetWorkspaceId)
            }

            is RequestClearHistory -> {
                updateUiState { it.copy(showClearHistoryPrompt = true) }
            }

            is DismissClearHistoryPrompt -> {
                updateUiState { it.copy(showClearHistoryPrompt = false) }
            }

            is BrowserUiEvent.ClearAllHistory -> {
                updateUiState { it.copy(showClearHistoryPrompt = false) }
                onHistoryCleared(getCurrentState().activeWorkspaceId)
                searchCoordinator.clearAllHistory()
            }

            is DeleteHistoryAddress -> {
                searchCoordinator.deleteHistoryAddress(event.url)
            }

            is BrowserUiEvent.ToggleSearchHistoryExpanded -> {
                val target = !getCurrentState().isSearchHistoryExpanded
                updateUiState {
                    it.copy(
                        isSearchHistoryExpanded = target,
                        isHistoryFromMenu = false,
                        isLoadingMoreHistory = false,
                        hasMoreHistory = true,
                    )
                }
                searchCoordinator.updateHistorySuggestions(getCurrentState().searchQuery)
            }

            is BrowserUiEvent.SetSearchHistoryExpanded -> {
                updateUiState {
                    it.copy(
                        isSearchHistoryExpanded = event.expanded,
                        isHistoryFromMenu = false,
                        isLoadingMoreHistory = false,
                        hasMoreHistory = true,
                    )
                }
                searchCoordinator.updateHistorySuggestions(getCurrentState().searchQuery)
            }

            is SetHistoryGrouping -> {
                // By day is paged: dropping the full list first keeps it from being drawn there at once.
                updateUiState {
                    it.copy(
                        historyGrouping = event.grouping,
                        searchHistorySuggestions =
                            if (event.grouping == HistoryGrouping.DAY) emptyList() else it.searchHistorySuggestions,
                    )
                }
                searchCoordinator.updateHistorySuggestions(getCurrentState().searchQuery)
            }

            is BrowserUiEvent.LoadMoreSearchHistory -> {
                searchCoordinator.loadMoreSearchHistory()
            }

            is BrowserUiEvent.ShowAddSearchEnginePrompt -> {
                updateUiState {
                    it.copy(
                        showAddEditSearchEnginePrompt = true,
                        editingSearchEngine = event.engineToEdit,
                    )
                }
            }

            is BrowserUiEvent.DismissAddSearchEnginePrompt -> {
                updateUiState {
                    it.copy(
                        showAddEditSearchEnginePrompt = false,
                        editingSearchEngine = null,
                    )
                }
            }

            is BrowserUiEvent.SaveSearchEngine -> {
                searchCoordinator.saveSearchEngine(
                    id = event.id,
                    title = event.title,
                    shortcut = event.shortcut,
                    urlTemplate = event.urlTemplate,
                )
            }

            is BrowserUiEvent.DeleteSearchEngine -> {
                searchCoordinator.deleteSearchEngine(event.id)
            }

            is BrowserUiEvent.ReorderSearchEngines -> {
                searchCoordinator.reorderSearchEngines(event.orderedEngines)
            }

            is BrowserUiEvent.ToggleSearchPageEngineVisibility -> {
                val currentHidden = getCurrentState().settings.hiddenSearchPageEngineIds
                val updatedHidden =
                    if (event.isVisible) {
                        currentHidden - event.engineId
                    } else {
                        currentHidden + event.engineId
                    }
                updateUiState { state ->
                    state.copy(settings = state.settings.copy(hiddenSearchPageEngineIds = updatedHidden))
                }
                scope.launch(ioDispatcher) {
                    settingsRepository.setHiddenSearchPageEngineIds(updatedHidden)
                }
            }

            is BrowserUiEvent.SetSearchEngineSwitcherEditExpanded -> {
                updateUiState { it.copy(isSearchEngineSwitcherEditExpanded = event.expanded) }
            }
        }
    }
}
