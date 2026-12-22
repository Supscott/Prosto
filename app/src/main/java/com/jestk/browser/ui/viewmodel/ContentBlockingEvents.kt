package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.ProtectionLevel

/** The content-blocking section of the settings screen. */
sealed interface ContentBlockingUiEvent : BrowserUiEvent

/** Picking Strict also starts the download of its lists. */
data class SetProtectionLevel(val level: ProtectionLevel) : ContentBlockingUiEvent

/** "Update filter lists now" and the retry after a failed download. */
data object UpdateFilterListsNow : ContentBlockingUiEvent

/** A language in Settings, "Filters"; turning one on also starts the download of its lists. */
data class SetFilterLanguage(val id: String, val isOn: Boolean) : ContentBlockingUiEvent

/** Adds the filter list at [url], a complete https address, and downloads it. */
data class AddOwnFilterList(val url: String) : ContentBlockingUiEvent

/** Turning one on also starts its download. */
data class SetOwnFilterList(val id: String, val isOn: Boolean) : ContentBlockingUiEvent

data class RemoveOwnFilterList(val id: String) : ContentBlockingUiEvent

/** The close button of the Strict download notice: stops the download and stays on Standard. */
data object CancelStrictDownload : ContentBlockingUiEvent
