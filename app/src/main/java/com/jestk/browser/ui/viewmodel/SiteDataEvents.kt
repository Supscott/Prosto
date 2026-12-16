package com.jestk.browser.ui.viewmodel

/** The "Site data" list in Settings (PRO-530). */
sealed interface SiteDataEvent : SettingsUiEvent

/** The list opened: read the sizes. */
data object LoadSiteData : SiteDataEvent

/** [profileName] is a key of the sizes shown; open pages of its workspaces reload with [siteData]. */
data class ClearSiteData(
    val profileName: String,
    val siteData: Boolean,
    val cache: Boolean,
) : SiteDataEvent
