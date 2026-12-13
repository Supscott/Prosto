package com.jestk.browser.ui.viewmodel

/** "Find in page" in the menu of [tabId]: the tab comes to the front with the find bar under it. */
data class OpenFindInPage(val tabId: String) : OverlayUiEvent

data object CloseFindInPage : OverlayUiEvent

/** "Add to Home screen": a launcher shortcut to the page of [tabId]. */
data class AddToHomeScreen(val tabId: String) : OverlayUiEvent
