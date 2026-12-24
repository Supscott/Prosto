package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.SearchSuggestionsMode

/** The user's answer about suggestions, from the search page or from Settings. */
data class SetSearchSuggestions(
    val mode: SearchSuggestionsMode,
) : SettingsUiEvent
