package com.jestk.browser.ui.viewmodel.events

import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.repository.TabRepository
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.ui.viewmodel.SearchCoordinator
import com.jestk.browser.ui.viewmodel.TabCoordinator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class BackPressHandler(
    private val tabCoordinator: TabCoordinator,
    private val searchCoordinator: SearchCoordinator,
    private val tabRepository: TabRepository,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val emitNavigation: (NavigationCommand) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val dispatch: (BrowserUiEvent) -> Unit,
) {
    fun handle() {
        when (val action = resolveBackPress(getCurrentState())) {
            is BackAction.Dispatch -> dispatch(action.event)
            BackAction.CloseSearchEngineSwitcherEdit ->
                updateUiState { it.copy(isSearchEngineSwitcherEditExpanded = false) }
            BackAction.CloseAddEditSearchEnginePrompt ->
                updateUiState { it.copy(showAddEditSearchEnginePrompt = false, editingSearchEngine = null) }
            BackAction.CloseAddFavoritePrompt -> updateUiState { it.copy(showAddFavoritePrompt = false) }
            BackAction.CloseImageContextMenu -> updateUiState {
                it.copy(
                    selectedImageUrl = null,
                    imageContextMenuLinkUrl = null,
                    contextMenuAnchor = null,
                )
            }
            BackAction.CloseScreen -> updateUiState { it.copy(activeScreen = ScreenType.NONE) }
            BackAction.CloseLinkContextMenu -> updateUiState {
                it.copy(
                    linkContextMenuUrl = null,
                    contextMenuAnchor = null,
                )
            }
            BackAction.CollapseMenu -> updateUiState { it.copy(isMenuExpanded = false) }
            BackAction.CollapseSearchHistory -> {
                val query = getCurrentState().searchQuery
                updateUiState {
                    it.copy(
                        isSearchHistoryExpanded = false,
                        isLoadingMoreHistory = false,
                        hasMoreHistory = true,
                    )
                }
                searchCoordinator.updateHistorySuggestions(query)
            }
            BackAction.CloseOverlay -> updateUiState {
                it.copy(
                    activeOverlay = OverlayType.NONE,
                    isSearchHistoryExpanded = false,
                    isLoadingMoreHistory = false,
                    hasMoreHistory = true,
                )
            }
            is BackAction.DismissCertificateError -> tabCoordinator.pageEvents.certificateErrors.dismiss(action.tabId)
            is BackAction.SkipFailedBackEntry ->
                tabCoordinator.pageEvents.certificateErrors.skipFailedEntry(action.tabId, action.toIndex)
            BackAction.GoBack -> emitNavigation(NavigationCommand.GoBack)
            is BackAction.ReturnToCallerApp -> {
                tabCoordinator.closing.closeTab(action.tabId)
                emitNavigation(NavigationCommand.ReturnToCallerApp)
            }
            is BackAction.CloseTab -> tabCoordinator.closing.closeTab(action.tabId)
            is BackAction.ResetToHome -> {
                tabCoordinator.pageEvents.certificateErrors.clear(action.tabId)
                updateUiState {
                    it.copy(
                        currentUrl = "",
                        pageTitle = "",
                        canGoBack = false,
                        canGoForward = false,
                        activeOverlay = OverlayType.HOME,
                    )
                }
                scope.launch(ioDispatcher) {
                    tabRepository.updateTabDetails(action.tabId, "", "", canGoBack = false, canGoForward = false)
                }
            }
            BackAction.ExitApp -> emitNavigation(NavigationCommand.ExitApp)
            BackAction.Nothing -> Unit
        }
    }
}
