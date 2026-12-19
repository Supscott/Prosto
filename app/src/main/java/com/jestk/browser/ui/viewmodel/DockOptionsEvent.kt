package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.DockOptions

/** A dock switch in Settings changed. */
data class SetDockOptions(val options: DockOptions) : SettingsUiEvent

/** The pill that says where to turn the tab previews on again, after their off button. */
data class SetPreviewsOffNotice(val isShown: Boolean) : SettingsUiEvent
