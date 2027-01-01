package com.jestk.browser.ui.overlays

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.engine.SearchInputAutocompleteMatcher
import com.jestk.browser.ui.components.BottomCapsule
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DeleteHistoryAddress
import com.jestk.browser.ui.viewmodel.HistoryGrouping
import com.jestk.browser.ui.viewmodel.RequestClearHistory
import com.jestk.browser.ui.viewmodel.SetHistoryGrouping
import com.jestk.browser.ui.viewmodel.suggestableQuery
import com.jestk.browser.util.LocalVibrationFeedback
import kotlinx.coroutines.flow.filter

/**
 * Search and history overlay:
 * - upward-expanding paginated history ([InsetGroupedHistoryCard]) and favorites ([SearchFavoritesSection]);
 * - the bottom capsule with the engine picker ([SearchEngineSelectorButton], whose menu is
 *   [SearchEngineDropdownCard]) and the input field ([HeroSearchInputField]);
 * - before [isShown] it only composes, unseen: no keyboard, no focus, no touches;
 * - expanded, the history has a large title ([HistoryScreenHeader]) and the capsule holds a back
 *   button and the history filter, which is the same search query.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchOverlay(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    initialDropdownOpen: Boolean = false,
    isImeVisible: Boolean? = null,
    nestedScrollDispatcher: NestedScrollDispatcher? = null,
    isShown: Boolean = true,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val isDark = LocalIsDarkTheme.current
    val vibration = LocalVibrationFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    var isDropdownOpen by remember { mutableStateOf(initialDropdownOpen) }
    val effectiveIsImeVisible = isImeVisible ?: WindowInsets.isImeVisible
    val open = rememberSearchOpenAnimation(isShown)

    val carouselState =
        rememberSearchEngineCarouselState(
            initialEngine = uiState.settings.searchEngine,
            engines = uiState.searchEngines,
            density = density,
            coroutineScope = coroutineScope,
            vibration = vibration,
            onEngineSelected = { target ->
                onEvent(BrowserUiEvent.SetSearchEngine(target))
            },
        )

    LaunchedEffect(uiState.settings.searchEngine) {
        if (carouselState.currentEngine != uiState.settings.searchEngine && !carouselState.isScrolling) {
            carouselState.currentEngine = uiState.settings.searchEngine
        }
    }

    BackHandler(enabled = isDropdownOpen) {
        isDropdownOpen = false
    }

    var historyMenu by remember { mutableStateOf<HistoryMenuTarget?>(null) }

    val autocompleteMatcher = remember { SearchInputAutocompleteMatcher() }
    var input by remember {
        mutableStateOf(
            InlineAutocompleteInput(
                TextFieldValue(
                    text = uiState.searchQuery,
                    selection =
                        if (uiState.searchQuery.isNotEmpty()) {
                            TextRange(0, uiState.searchQuery.length)
                        } else {
                            TextRange.Zero
                        },
                ),
            ),
        )
    }
    val textFieldValue = input.value

    val activeQuery = remember(textFieldValue) {
        if (!textFieldValue.selection.collapsed) {
            textFieldValue.text.substring(0, textFieldValue.selection.min)
        } else {
            textFieldValue.text
        }
    }
    val matchingOpenTabs = remember(activeQuery, uiState.tabs) {
        val inactiveTabs = uiState.tabs.filterNot { it.isActive }
        autocompleteMatcher.findMatchingOpenTabs(activeQuery, inactiveTabs)
    }

    OpenKeyboardEffect(isShown, uiState.isSearchHistoryExpanded, focusRequester, keyboardController)

    Box(
        modifier =
            modifier
                .fillMaxSize().searchOpenRoot(open, isShown)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (isDropdownOpen) {
                            isDropdownOpen = false
                        } else if (!uiState.isSearchHistoryExpanded) {
                            onEvent(BrowserUiEvent.DismissOverlay)
                        }
                    },
                ),
    ) {
        // Layer 1: Ambient background
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
        )

        // Layer 2: Foreground content containing solid cards & input
        Column(
            modifier =
                Modifier
                    .fillMaxSize().searchOpenContent(open)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val scrollState = rememberScrollState()

            val nestedScrollConnection = rememberPullDownDismiss(
                scrollState = scrollState,
                isBlocked = effectiveIsImeVisible || uiState.isSearchHistoryExpanded,
                isDropdownOpen = isDropdownOpen,
                onCloseDropdown = { isDropdownOpen = false },
                onDismiss = {
                    keyboardController?.hide()
                    onEvent(BrowserUiEvent.DismissOverlay)
                },
            )

            var prevSize by remember { mutableIntStateOf(uiState.searchHistorySuggestions.size) }
            var prevMaxValue by remember { mutableIntStateOf(0) }

            // Scroll to bottom on initial open, expansion toggle, or query change
            LaunchedEffect(uiState.isSearchHistoryExpanded, textFieldValue.text) {
                if (scrollState.maxValue > 0) {
                    scrollState.scrollTo(scrollState.maxValue)
                }
                prevSize = uiState.searchHistorySuggestions.size
                prevMaxValue = scrollState.maxValue
            }

            // The newest rows (at the bottom) stay in view; pagination keeps the rows on screen in place.
            LaunchedEffect(scrollState.maxValue) {
                val currentSize = uiState.searchHistorySuggestions.size
                val currentMax = scrollState.maxValue
                if (prevSize == 0 || scrollState.value >= prevMaxValue) {
                    scrollState.scrollTo(currentMax)
                } else if (currentSize > prevSize && currentMax > prevMaxValue) {
                    scrollState.scrollTo(scrollState.value + currentMax - prevMaxValue)
                }
                prevSize = currentSize
                prevMaxValue = currentMax
            }

            // Pagination trigger: When user scrolls to the end of the loaded list (top of reversed list)
            val latestUiState by rememberUpdatedState(uiState)
            val latestOnEvent by rememberUpdatedState(onEvent)
            LaunchedEffect(
                uiState.isSearchHistoryExpanded,
                uiState.hasMoreHistory,
                uiState.isLoadingMoreHistory,
            ) {
                snapshotFlow { scrollState.value }
                    .filter { it <= 20 }
                    .collect {
                        val state = latestUiState
                        if (state.isSearchHistoryExpanded &&
                            state.hasMoreHistory &&
                            !state.isLoadingMoreHistory &&
                            state.searchHistorySuggestions.isNotEmpty()
                        ) {
                            latestOnEvent(BrowserUiEvent.LoadMoreSearchHistory)
                        }
                    }
            }

            val isHistory = uiState.isSearchHistoryExpanded
            if (isHistory) {
                HistoryScreenHeader(
                    showClear = uiState.searchHistorySuggestions.isNotEmpty() || uiState.searchQuery.isNotBlank(),
                    onClearHistory = { onEvent(RequestClearHistory) },
                )
                HistoryGroupingChips(
                    selected = uiState.historyGrouping,
                    onSelect = { onEvent(SetHistoryGrouping(it)) },
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
            }

            val insertQuery: (String) -> Unit = { queryText ->
                input = InlineAutocompleteInput(
                    TextFieldValue(text = queryText, selection = TextRange(queryText.length)),
                )
                onEvent(BrowserUiEvent.UpdateSearchQuery(queryText))
                focusRequester.requestFocus()
                keyboardController?.show()
            }
            val insertFromHistory: (HistoryItem) -> Unit = { insertQuery(historyInsertText(it, uiState.searchEngines)) }
            val openFromHistory: (HistoryItem) -> Unit = { item ->
                onEvent(BrowserUiEvent.LoadUrl(item.url))
                onEvent(BrowserUiEvent.DismissOverlay)
            }
            val showSites = isHistory && uiState.historyGrouping == HistoryGrouping.SITE &&
                uiState.searchHistorySuggestions.isNotEmpty()
            if (showSites) {
                HistorySiteList(
                    items = uiState.searchHistorySuggestions,
                    isFiltered = uiState.searchQuery.isNotBlank(),
                    onItemClick = openFromHistory,
                    onInsertQuery = insertFromHistory,
                    onLongPress = { historyMenu = it },
                    modifier = Modifier.weight(1f).padding(bottom = 12.dp),
                )
            }

            // Top Area: Scrollable column containing history suggestions
            if (!showSites) Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("search_history_scroll_container")
                        .nestedScroll(nestedScrollConnection)
                        .imeNestedScroll()
                        .verticalScroll(scrollState)
                        .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.Bottom,
            ) {
                // Search History Suggestions starting from the bottom
                val suggestions = uiState.searchHistorySuggestions
                if (uiState.isRecentHistoryHidden()) {
                    // Nothing in its place: the user switched the recent pages off.
                } else if (suggestions.isNotEmpty()) {
                    InsetGroupedHistoryCard(
                        items = suggestions,
                        isExpanded = isHistory,
                        isLoadingMore = uiState.isLoadingMoreHistory,
                        onToggleExpand = {
                            isDropdownOpen = false
                            // Not just hide(): the field stays focused, and its changed imeAction shows it again.
                            focusManager.clearFocus()
                            // The address the field was opened with is not a history filter.
                            if (input.value.text == uiState.currentUrl) {
                                input = InlineAutocompleteInput(TextFieldValue("", TextRange.Zero))
                                onEvent(BrowserUiEvent.UpdateSearchQuery(""))
                            }
                            onEvent(BrowserUiEvent.ToggleSearchHistoryExpanded)
                        },
                        onItemClick = openFromHistory,
                        onInsertQuery = insertFromHistory,
                        onLongPress = { historyMenu = it },
                        onClearHistory = { onEvent(RequestClearHistory) },
                    )
                } else if (isHistory && uiState.searchQuery.isNotBlank()) {
                    HistoryEmptyCard(message = stringResource(R.string.search_history_no_matches), showTitle = false)
                } else {
                    HistoryEmptyCard(showTitle = !isHistory)
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            // Favorites placed directly above the open tabs carousel and input bar
            // Suggestions take the favorites' place while a query is typed.
            if (!isHistory && uiState.favorites.isNotEmpty() && uiState.suggestableQuery() == null) {
                SearchFavoritesSection(
                    favorites = uiState.favorites,
                    onSelect = { url ->
                        onEvent(BrowserUiEvent.LoadUrl(url))
                        onEvent(BrowserUiEvent.DismissOverlay)
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            // Open Tab Switch Carousel (matching open tabs displayed directly above the input)
            if (matchingOpenTabs.isNotEmpty()) {
                OpenTabSwitchCarousel(
                    tabs = matchingOpenTabs,
                    onTabClick = { tab ->
                        vibration?.tick()
                        onEvent(BrowserUiEvent.SelectTab(tab.id))
                        onEvent(BrowserUiEvent.DismissOverlay)
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            SearchSuggestionsPanel(uiState, onEvent, insertQuery, Modifier.padding(bottom = 8.dp))

            // Bottom capsule: the engine picker (or the history's back button) and the input field
            BottomCapsule(
                modifier =
                    Modifier.searchOpenCapsule(open).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                    ),
            ) {
                if (isHistory) {
                    HistoryBackButton(
                        onClick = {
                            keyboardController?.hide()
                            // As system Back: history opened from the menu closes, else it collapses.
                            onEvent(
                                if (uiState.isHistoryFromMenu) {
                                    BrowserUiEvent.DismissOverlay
                                } else {
                                    BrowserUiEvent.ToggleSearchHistoryExpanded
                                },
                            )
                        },
                    )
                } else {
                    SearchEngineSelectorButton(
                        carouselState = carouselState,
                        isMenuOpen = isDropdownOpen,
                        isDark = isDark,
                        onClick = { isDropdownOpen = !isDropdownOpen },
                        onDoubleTap = {
                            isDropdownOpen = false
                            carouselState.scrollToFirst()
                        },
                    )
                }

                HeroSearchInputField(
                    textFieldValue = textFieldValue,
                    completionSuffix = if (isHistory) "" else input.suffix,
                    isHistoryFilter = isHistory,
                    onValueChange = { newValue ->
                        if (isHistory) {
                            // A plain filter: no engine shortcuts and no inline completion.
                            val textChanged = newValue.text != input.value.text
                            input = InlineAutocompleteInput(newValue)
                            if (textChanged) onEvent(BrowserUiEvent.UpdateSearchQuery(newValue.text))
                            return@HeroSearchInputField
                        }
                        val matchedEngine =
                            uiState.searchEngines.firstOrNull { engine ->
                                !engine.shortcut.isNullOrBlank() &&
                                    newValue.text.startsWith("${engine.shortcut} ", ignoreCase = true)
                            }
                        if (matchedEngine != null) {
                            carouselState.animateToEngine(matchedEngine)
                            val remaining = newValue.text.substring(matchedEngine.shortcut!!.length + 1)
                            input = InlineAutocompleteInput(
                                TextFieldValue(text = remaining, selection = TextRange(remaining.length)),
                            )
                            onEvent(BrowserUiEvent.UpdateSearchQuery(remaining))
                            return@HeroSearchInputField
                        }

                        val oldText = input.value.text
                        input = input.onEdit(newValue) { query ->
                            autocompleteMatcher.findInlineMatch(
                                query = query,
                                tabs = uiState.tabs,
                                favorites = uiState.favorites,
                                history = uiState.searchHistorySuggestions,
                            )
                        }
                        if (input.value.text != oldText) onEvent(BrowserUiEvent.UpdateSearchQuery(input.value.text))
                    },
                    onAcceptCompletion = {
                        input = input.accept()
                        onEvent(BrowserUiEvent.UpdateSearchQuery(input.value.text))
                    },
                    searchEngine = carouselState.currentEngine,
                    focusRequester = focusRequester,
                    onSubmit = {
                        if (isHistory) {
                            keyboardController?.hide()
                        } else {
                            onEvent(BrowserUiEvent.SubmitSearch(input.submitText))
                            onEvent(BrowserUiEvent.DismissOverlay)
                        }
                    },
                    onClear = {
                        input = InlineAutocompleteInput(TextFieldValue("", TextRange.Zero))
                        onEvent(BrowserUiEvent.UpdateSearchQuery(""))
                    },
                    onVoiceResult = insertQuery,
                    carouselState = carouselState.takeUnless { isHistory },
                    density = density,
                    nestedScrollDispatcher = nestedScrollDispatcher,
                    isKeyboardVisible = { effectiveIsImeVisible && !isDropdownOpen },
                    onSwipeDown = {
                        if (isDropdownOpen) {
                            isDropdownOpen = false
                        } else if (!isHistory) {
                            onEvent(BrowserUiEvent.DismissOverlay)
                        }
                    },
                    modifier = Modifier.weight(1f).searchOpenPill(open),
                )
            }
        }

        // Layer 3: Floating Search Engine Dropdown Menu anchored right above the selector button
        AnimatedVisibility(
            visible = isDropdownOpen && !uiState.isSearchHistoryExpanded,
            enter = fadeIn(Motion.standard(Motion.SHORT4)) + slideInVertically(Motion.enter(Motion.SHORT4)) { it / 3 },
            exit = fadeOut(Motion.standard(Motion.SHORT2)) + slideOutVertically(Motion.exit(Motion.SHORT2)) { it / 3 },
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(bottom = 72.dp),
        ) {
            SearchEngineDropdownCard(
                selectedEngine = carouselState.currentEngine,
                engines = uiState.searchEngines,
                onSelectEngine = { engine ->
                    carouselState.animateToEngine(engine)
                    isDropdownOpen = false
                },
                onAddEngineClick = {
                    isDropdownOpen = false
                    onEvent(BrowserUiEvent.ShowAddSearchEnginePrompt())
                },
                onEditEngineClick = { engine ->
                    isDropdownOpen = false
                    onEvent(BrowserUiEvent.ShowAddSearchEnginePrompt(engine))
                },
                onDeleteEngineClick = { engine ->
                    onEvent(BrowserUiEvent.DeleteSearchEngine(engine.id))
                },
                onReorderEngines = { reordered ->
                    onEvent(BrowserUiEvent.ReorderSearchEngines(reordered))
                },
                isDark = isDark,
            )
        }

        historyMenu?.let { target ->
            HistoryRowMenu(
                target = target,
                onDismiss = { historyMenu = null },
                onDelete = {
                    historyMenu = null
                    // The field may be completing the very address that goes.
                    input = InlineAutocompleteInput(input.value)
                    onEvent(DeleteHistoryAddress(target.item.url))
                },
            )
        }

        SearchOpenGhost(open, carouselState)
    }
}
