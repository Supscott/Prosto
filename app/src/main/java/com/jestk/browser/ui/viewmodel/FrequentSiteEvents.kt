package com.jestk.browser.ui.viewmodel

/** Long press on a tile of Home's "Frequently visited" row, "Pin to favorites". */
data class PinFrequentSite(val domain: String) : LibraryUiEvent

/** Long press on a tile of Home's "Frequently visited" row, "Remove": the domain never shows there again. */
data class RemoveFrequentSite(val domain: String) : LibraryUiEvent
