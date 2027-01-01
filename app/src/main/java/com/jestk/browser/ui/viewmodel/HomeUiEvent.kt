package com.jestk.browser.ui.viewmodel

/** Home and search page preferences, and the Stories-style tutorial. */
sealed interface HomeUiEvent : SettingsUiEvent {
    data object OpenTutorial : HomeUiEvent

    data object CloseTutorial : HomeUiEvent

    /** The walkthrough was watched to the end: hide the Home card for good. */
    data object CompleteTutorial : HomeUiEvent

    /** The Home card was dismissed with its close button. */
    data object DismissTutorialCard : HomeUiEvent

    /** Download [id] was opened, here or elsewhere, or its Home card was dismissed: the card does not come back. */
    data class DownloadSeen(
        val id: Long,
    ) : HomeUiEvent

    /** The "Prosto was updated" card was answered: it stays away until the next version. */
    data object UpdateSeen : HomeUiEvent

    data class SetHomePrivacyCardEnabled(
        val enabled: Boolean,
    ) : HomeUiEvent

    data class SetHomeSearchFieldEnabled(
        val enabled: Boolean,
    ) : HomeUiEvent

    data class SetHomeFrequentSitesEnabled(
        val enabled: Boolean,
    ) : HomeUiEvent

    /** The pill that says where to turn the frequent sites on again, after their off button. */
    data class SetFrequentSitesOffNotice(
        val isShown: Boolean,
    ) : HomeUiEvent

    data class SetSearchRecentHistoryEnabled(
        val enabled: Boolean,
    ) : HomeUiEvent
}
