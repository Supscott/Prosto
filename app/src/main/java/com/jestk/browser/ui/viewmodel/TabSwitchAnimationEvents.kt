package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.TabSwitchAnimation

/** The tab-switch animation picked in Settings, Appearance. */
data class SetTabSwitchAnimation(val animation: TabSwitchAnimation) : SettingsUiEvent
