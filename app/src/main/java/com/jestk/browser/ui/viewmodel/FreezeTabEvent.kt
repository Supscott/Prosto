package com.jestk.browser.ui.viewmodel

/** Unloads the page of the background tab [tabId] from memory; it loads again when the tab is opened. */
data class FreezeTab(val tabId: String) : TabUiEvent
