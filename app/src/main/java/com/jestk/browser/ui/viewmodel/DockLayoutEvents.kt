package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.DockLayout

/** The dock layout picked in Settings. */
data class SetDockLayout(val layout: DockLayout) : SettingsUiEvent
