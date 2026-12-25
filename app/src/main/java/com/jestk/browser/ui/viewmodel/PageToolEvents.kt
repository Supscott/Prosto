package com.jestk.browser.ui.viewmodel

/** "Find in page" in the menu of [tabId]: the tab comes to the front with the find bar under it. */
data class OpenFindInPage(val tabId: String) : OverlayUiEvent

data object CloseFindInPage : OverlayUiEvent

/** "Change this site" in the menu of [tabId]: the AI builder opens over its page. */
data class OpenBuilder(val tabId: String) : OverlayUiEvent

data object CloseBuilder : OverlayUiEvent

/** "Add to Home screen": a launcher shortcut to the page of [tabId]. */
data class AddToHomeScreen(val tabId: String) : OverlayUiEvent
