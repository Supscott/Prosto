package com.jestk.browser.data.repository

import com.jestk.browser.data.local.dao.SettingDao
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.data.mapper.serializeSiteCounts
import com.jestk.browser.data.mapper.serializeSiteSet
import com.jestk.browser.data.mapper.toBrowserSettings
import com.jestk.browser.domain.model.ClearOnExit
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.FeatureTips
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.domain.model.TabSwitchAnimation
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

class SettingsRepositoryImpl(
    private val settingDao: SettingDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SettingsRepository {
    override fun getSettings(): Flow<BrowserSettings> =
        settingDao
            .getAllSettingsFlow()
            .onStart { migrateCleanPlayerOnce() }
            .map { list -> list.toBrowserSettings() }
            .flowOn(ioDispatcher)

    override suspend fun getCurrentSettings(): BrowserSettings =
        withContext(ioDispatcher) {
            migrateCleanPlayerOnce()
            settingDao.getAllSettings().toBrowserSettings()
        }

    /** One-time reset: the clean player was turned off for everyone once; later opt-ins stick. */
    private suspend fun migrateCleanPlayerOnce() {
        if (settingDao.getSetting(SettingKeys.CLEAN_PLAYER_FORCED_OFF_V1) == "1") return
        settingDao.setSetting(SettingEntity(SettingKeys.CLEAN_YOUTUBE_PLAYER_ENABLED, "false"))
        settingDao.setSetting(SettingEntity(SettingKeys.CLEAN_PLAYER_FORCED_OFF_V1, "1"))
    }

    override suspend fun setThemeMode(mode: ThemeMode) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.THEME_MODE, mode.name))
        }

    override suspend fun setSearchEngine(engine: SearchEngine) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.SEARCH_ENGINE, engine.name))
        }

    override suspend fun setAdBlockerEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.AD_BLOCKER_ENABLED, enabled.toString()))
        }

    override suspend fun setAdRedirectProtectionEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.AD_REDIRECT_PROTECTION_ENABLED, enabled.toString()))
        }

    override suspend fun setAutoConsentEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.AUTO_CONSENT_ENABLED, enabled.toString()))
        }

    override suspend fun setCleanYouTubePlayerEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.CLEAN_YOUTUBE_PLAYER_ENABLED, enabled.toString()))
        }

    override suspend fun setTrackingProtectionEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.TRACKING_PROTECTION_ENABLED, enabled.toString()))
        }

    override suspend fun setHiddenSearchPageEngineIds(hiddenIds: Set<String>) =
        withContext(ioDispatcher) {
            val serialized = hiddenIds.filter { it.isNotBlank() }.joinToString(",")
            settingDao.setSetting(SettingEntity(SettingKeys.HIDDEN_SEARCH_PAGE_ENGINES, serialized))
        }

    override suspend fun setOpenInAppsEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.OPEN_IN_APPS_ENABLED, enabled.toString()))
        }

    override suspend fun setOpenInAppExcludedSites(sites: Set<String>) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.OPEN_IN_APP_EXCLUDED_SITES, serializeSiteSet(sites)))
        }

    override suspend fun setOpenInAppDismissCounts(counts: Map<String, Int>) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.OPEN_IN_APP_DISMISS_COUNTS, serializeSiteCounts(counts)))
        }

    override suspend fun setVibrationEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.VIBRATION_ENABLED, enabled.toString()))
        }

    override suspend fun setGrayUnloadedTabsEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.GRAY_UNLOADED_TABS_ENABLED, enabled.toString()))
        }

    override suspend fun setFeedbackPromptState(state: com.jestk.browser.domain.model.FeedbackPromptState) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.FEEDBACK_PROMPT_STATE, state.name))
        }

    override suspend fun snoozeFeedbackPrompt(snoozedUntil: Long) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.FEEDBACK_PROMPT_STATE, com.jestk.browser.domain.model.FeedbackPromptState.SNOOZED.name))
            settingDao.setSetting(SettingEntity(SettingKeys.FEEDBACK_PROMPT_SNOOZED_UNTIL, snoozedUntil.toString()))
        }

    override suspend fun setHomePrivacyCardEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.HOME_PRIVACY_CARD_ENABLED, enabled.toString()))
        }

    override suspend fun setHomeSearchFieldEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.HOME_SEARCH_FIELD_ENABLED, enabled.toString()))
        }

    override suspend fun setTutorialCompleted(completed: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.TUTORIAL_COMPLETED, completed.toString()))
        }

    override suspend fun setBackgroundPlaybackEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.BACKGROUND_PLAYBACK_ENABLED, enabled.toString()))
        }

    override suspend fun setAskBeforeDownloadEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.ASK_BEFORE_DOWNLOAD_ENABLED, enabled.toString()))
        }

    override suspend fun setFestiveThemeEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.FESTIVE_THEME_ENABLED, enabled.toString()))
        }

    override suspend fun setDockLayout(layout: DockLayout) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_LAYOUT, layout.name))
        }

    override suspend fun setTabSwitchAnimation(animation: TabSwitchAnimation) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.TAB_SWITCH_ANIMATION, animation.name))
        }

    override suspend fun setDockOptions(options: DockOptions) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_SEARCH_BUTTON_ENABLED, options.showSearchButton.toString()))
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_CLOSE_BUTTON_ENABLED, options.showCloseButton.toString()))
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_ADDRESS_ENABLED, options.showAddress.toString()))
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_PREVIEWS_ENABLED, options.showPreviews.toString()))
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_TABS_BUTTON_ENABLED, options.showTabsButton.toString()))
        }

    override suspend fun setPageTextZoom(percent: Int) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.PAGE_TEXT_ZOOM, percent.toString()))
        }

    override suspend fun setSiteDarkeningEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.SITE_DARKENING_ENABLED, enabled.toString()))
        }

    override suspend fun setForceZoomEnabled(enabled: Boolean) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.FORCE_ZOOM, enabled.toString()))
        }

    override suspend fun setClearOnExit(clear: ClearOnExit) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.CLEAR_SITE_DATA_ON_EXIT, clear.siteData.toString()))
            settingDao.setSetting(SettingEntity(SettingKeys.CLEAR_HISTORY_ON_EXIT, clear.history.toString()))
        }

    override suspend fun setDarkeningOffSites(sites: Set<String>) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.DARKENING_OFF_SITES, serializeSiteSet(sites)))
        }

    override suspend fun setDockSwipeCount(count: Int) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.DOCK_SWIPE_COUNT, count.toString()))
        }

    override suspend fun setHintSettings(hints: HintSettings) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.HINTS_ENABLED, hints.isEnabled.toString()))
            settingDao.setSetting(SettingEntity(SettingKeys.HIDDEN_HINTS, hints.off.joinToString(",") { it.name }))
        }

    override suspend fun setSearchSuggestions(mode: SearchSuggestionsMode) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.SEARCH_SUGGESTIONS, mode.name))
        }

    override suspend fun setHomeDownload(id: Long?) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.HOME_DOWNLOAD_ID, id?.toString().orEmpty()))
        }

    override suspend fun setSeenVersion(version: String) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.SEEN_VERSION, version))
        }

    override suspend fun setFeatureTips(tips: FeatureTips) =
        withContext(ioDispatcher) {
            settingDao.setSetting(SettingEntity(SettingKeys.FEATURE_TIPS, tips.encode()))
        }

    override fun getBlockedAdsCount(): Flow<Long> =
        settingDao
            .getSettingFlow(SettingKeys.KEY_BLOCKED_ADS_COUNT)
            .map { it?.toLongOrNull() ?: 0L }
            .flowOn(ioDispatcher)

    override fun getBlockedTrackersCount(): Flow<Long> =
        settingDao
            .getSettingFlow(SettingKeys.KEY_BLOCKED_TRACKERS_COUNT)
            .map { it?.toLongOrNull() ?: 0L }
            .flowOn(ioDispatcher)

    override suspend fun incrementBlockedAds(count: Long) =
        withContext(ioDispatcher) {
            settingDao.incrementBlockedAds(count)
        }

    override suspend fun incrementBlockedTrackers(count: Long) =
        withContext(ioDispatcher) {
            settingDao.incrementBlockedTrackers(count)
        }
}
