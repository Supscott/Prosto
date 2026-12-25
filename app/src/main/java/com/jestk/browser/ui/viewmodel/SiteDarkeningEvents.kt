package com.jestk.browser.ui.viewmodel

/** The "Darken sites" switch in Settings. */
data class SetSiteDarkeningEnabled(val enabled: Boolean) : SettingsUiEvent

/** The tab menu switch: darkening off, or back on, for the site of [url]. */
data class ToggleSiteDarkening(val url: String) : SettingsUiEvent
