package com.jestk.browser.ui.viewmodel

/** Goes one step forward in the history of [tabId], active or not: the tab whose menu asked for it. */
data class GoForwardTab(val tabId: String) : PageUiEvent
