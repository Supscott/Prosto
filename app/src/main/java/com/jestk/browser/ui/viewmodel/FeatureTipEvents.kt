package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.FeatureTip
import com.jestk.browser.domain.model.FeatureTips
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.screens.SettingsTarget

/** A change to what Home has told about features. */
sealed interface FeatureTipEvent : HomeUiEvent {
    fun applyTo(tips: FeatureTips): FeatureTips

    /** Home put [tip] on screen on epoch day [day]. */
    data class Shown(val tip: FeatureTip, val day: Long) : FeatureTipEvent {
        override fun applyTo(tips: FeatureTips) = tips.shown(tip, day)
    }

    /** The card was closed, or its button pressed. */
    data class Answered(val tip: FeatureTip) : FeatureTipEvent {
        override fun applyTo(tips: FeatureTips) = tips.answered(tip)
    }

    data class Used(val tip: FeatureTip) : FeatureTipEvent {
        override fun applyTo(tips: FeatureTips) = tips.used(tip)
    }
}

/** Opens Settings at the control [target] names. */
data class OpenSettingsAt(val target: SettingsTarget) : OverlayUiEvent

/** Features whose use may leave nothing to read later, so it is noted as it happens. */
internal fun BrowserUiEvent.usedFeature(): FeatureTip? =
    when (this) {
        is BrowserUiEvent.CreateWorkspace -> FeatureTip.WORKSPACES
        is BrowserUiEvent.SwitchWorkspace -> FeatureTip.WORKSPACES.takeIf { workspaceId != Workspace.DEFAULT_PERSONAL_ID }
        is TabMediaControl -> FeatureTip.MINI_PLAYER
        is AddToHomeScreen -> FeatureTip.SITE_SHORTCUTS
        else -> null
    }
