package com.jestk.browser.domain.repository

import com.jestk.browser.domain.model.ClearOnExit
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.TabSwitchAnimation
import com.jestk.browser.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun getSettings(): Flow<BrowserSettings>

    suspend fun getCurrentSettings(): BrowserSettings

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setSearchEngine(engine: SearchEngine)

    suspend fun setAdBlockerEnabled(enabled: Boolean)

    suspend fun setAdRedirectProtectionEnabled(enabled: Boolean)

    suspend fun setAutoConsentEnabled(enabled: Boolean) {}

    suspend fun setCleanYouTubePlayerEnabled(enabled: Boolean) {}

    suspend fun setTrackingProtectionEnabled(enabled: Boolean)

    suspend fun setHiddenSearchPageEngineIds(hiddenIds: Set<String>)

    suspend fun setOpenInAppsEnabled(enabled: Boolean)

    suspend fun setOpenInAppExcludedSites(sites: Set<String>) {}

    suspend fun setOpenInAppDismissCounts(counts: Map<String, Int>) {}


    suspend fun setVibrationEnabled(enabled: Boolean)

    suspend fun setGrayUnloadedTabsEnabled(enabled: Boolean)


    suspend fun setFeedbackPromptState(state: com.jestk.browser.domain.model.FeedbackPromptState) {}

    suspend fun snoozeFeedbackPrompt(snoozedUntil: Long) {}

    suspend fun setHomePrivacyCardEnabled(enabled: Boolean) {}

    suspend fun setFeatureTips(tips: com.jestk.browser.domain.model.FeatureTips) {}

    suspend fun setHomeSearchFieldEnabled(enabled: Boolean) {}

    suspend fun setTutorialCompleted(completed: Boolean) {}

    suspend fun setBackgroundPlaybackEnabled(enabled: Boolean) {}

    suspend fun setAskBeforeDownloadEnabled(enabled: Boolean) {}

    suspend fun setFestiveThemeEnabled(enabled: Boolean) {}

    suspend fun setDockLayout(layout: DockLayout) {}

    suspend fun setTabSwitchAnimation(animation: TabSwitchAnimation) {}

    suspend fun setDockOptions(options: DockOptions) {}

    suspend fun setPageTextZoom(percent: Int) {}

    suspend fun setSiteDarkeningEnabled(enabled: Boolean) {}

    suspend fun setDarkeningOffSites(sites: Set<String>) {}

    suspend fun setForceZoomEnabled(enabled: Boolean) {}

    suspend fun setClearOnExit(clear: ClearOnExit) {}

    suspend fun setDockSwipeCount(count: Int) {}

    suspend fun setHintSettings(hints: HintSettings) {}

    suspend fun setSearchSuggestions(mode: com.jestk.browser.domain.model.SearchSuggestionsMode) {}

    suspend fun setHomeDownload(id: Long?) {}

    suspend fun setSeenVersion(version: String) {}

    fun getBlockedAdsCount(): Flow<Long>

    fun getBlockedTrackersCount(): Flow<Long>

    suspend fun incrementBlockedAds(count: Long = 1)

    suspend fun incrementBlockedTrackers(count: Long = 1)
}
