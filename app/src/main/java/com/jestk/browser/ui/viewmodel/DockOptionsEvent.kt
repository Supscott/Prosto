package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.DockOptions

/** A dock switch in Settings changed. */
data class SetDockOptions(val options: DockOptions) : SettingsUiEvent
