package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.HintSettings

/** A switch of the Hints settings changed, the master one or a separate one. */
data class SetHintSettings(
    val hints: HintSettings,
) : SettingsUiEvent
