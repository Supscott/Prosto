package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.MotionMode

/** "Animations" in Settings, Appearance. */
data class SetMotionMode(val mode: MotionMode) : SettingsUiEvent
