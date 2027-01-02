package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.ClearOnExit

/** The "Zoom on every page" switch in Settings. */
data class SetForceZoomEnabled(val enabled: Boolean) : SettingsUiEvent

/** The switches for what is deleted after the app was closed. */
data class SetClearOnExit(val clear: ClearOnExit) : SettingsUiEvent
