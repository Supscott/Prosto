package com.jestk.browser.ui.viewmodel.events

import android.util.Log
import com.jestk.browser.domain.model.FeedbackPromptState
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.repository.SettingsRepository
import com.jestk.browser.ui.viewmodel.BackupEvent
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.FeatureTipEvent
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ConfirmDownloadPrompt
import com.jestk.browser.ui.viewmodel.ConfirmDuplicateDownload
import com.jestk.browser.ui.viewmodel.DismissDownloadPrompt
import com.jestk.browser.ui.viewmodel.SetAskBeforeDownloadEnabled
import com.jestk.browser.ui.viewmodel.DismissDownloadFailure
import com.jestk.browser.ui.viewmodel.DismissDuplicateDownload
import com.jestk.browser.ui.viewmodel.DismissOpenInAppExclusionPrompt
import com.jestk.browser.ui.viewmodel.ExcludeOpenInAppSite
import com.jestk.browser.ui.viewmodel.IncludeOpenInAppSite
import com.jestk.browser.ui.viewmodel.RecordOpenInAppDismissal
import com.jestk.browser.ui.viewmodel.DownloadCoordinator
import com.jestk.browser.ui.viewmodel.SearchCoordinator
import com.jestk.browser.ui.viewmodel.SetBackgroundPlaybackEnabled
import com.jestk.browser.ui.viewmodel.SetDockLayout
import com.jestk.browser.ui.viewmodel.DockSwipeOpened
import com.jestk.browser.ui.viewmodel.SetDockOptions
import com.jestk.browser.ui.viewmodel.SetPreviewsOffNotice
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled
import com.jestk.browser.ui.viewmodel.SetHintSettings
import com.jestk.browser.ui.viewmodel.SetSearchSuggestions
import com.jestk.browser.ui.viewmodel.SetPageTextZoom
import com.jestk.browser.ui.viewmodel.SetSiteDarkeningEnabled
import com.jestk.browser.ui.viewmodel.ToggleSiteDarkening
import com.jestk.browser.ui.viewmodel.allowlistSiteOf
import com.jestk.browser.ui.viewmodel.SetTabSwitchAnimation
import com.jestk.browser.ui.viewmodel.SettingsUiEvent
import com.jestk.browser.ui.viewmodel.SiteDataEvent
import com.jestk.browser.ui.viewmodel.UserScriptEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "BrowserViewModel"

internal class SettingsEventHandler(
    private val searchCoordinator: SearchCoordinator,
    private val downloadCoordinator: DownloadCoordinator,
    private val settingsRepository: SettingsRepository,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val currentTimeProvider: () -> Long,
    private val dismissDownloadSnackbar: () -> Unit,
    private val updateDefaultBrowserStatus: (Boolean) -> Unit,
    private val userScripts: UserScriptEventHandler,
    private val backup: BackupEventHandler,
    private val siteData: SiteDataEventHandler,
) {
    private val openInAppExclusions =
        OpenInAppExclusionHandler(settingsRepository, updateUiState, scope, ioDispatcher)

    fun handle(event: SettingsUiEvent) {
        when (event) {
            is RecordOpenInAppDismissal, is ExcludeOpenInAppSite, is IncludeOpenInAppSite,
            is DismissOpenInAppExclusionPrompt -> openInAppExclusions.handle(event)

            is UserScriptEvent -> userScripts.handle(event)

            is BackupEvent -> backup.handle(event)

            is SiteDataEvent -> siteData.handle(event)

            is BrowserUiEvent.DismissDownloadSnackbar -> {
                dismissDownloadSnackbar()
            }

            is DismissDownloadFailure -> downloadCoordinator.dismissDownloadFailure()

            is ConfirmDuplicateDownload -> downloadCoordinator.confirmDuplicateDownload()

            is DismissDuplicateDownload -> downloadCoordinator.dismissDuplicateDownload()

            is ConfirmDownloadPrompt -> downloadCoordinator.confirmDownloadPrompt()

            is DismissDownloadPrompt -> downloadCoordinator.dismissDownloadPrompt()

            is SetAskBeforeDownloadEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isAskBeforeDownloadEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setAskBeforeDownloadEnabled(event.enabled)
                }
            }

            is SetDockOptions -> {
                updateUiState {
                    it.copy(
                        settings = it.settings.copy(dockOptions = event.options),
                        isPreviewsOffNoticeShown = it.isPreviewsOffNoticeShown && !event.options.showPreviews,
                    )
                }
                scope.launch(ioDispatcher) { settingsRepository.setDockOptions(event.options) }
            }

            is SetPreviewsOffNotice -> updateUiState { it.copy(isPreviewsOffNoticeShown = event.isShown) }

            is SetPageTextZoom -> {
                updateUiState { it.copy(settings = it.settings.copy(pageTextZoom = event.percent)) }
                scope.launch(ioDispatcher) { settingsRepository.setPageTextZoom(event.percent) }
            }

            is SetSiteDarkeningEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isSiteDarkeningEnabled = event.enabled)) }
                scope.launch(ioDispatcher) { settingsRepository.setSiteDarkeningEnabled(event.enabled) }
            }

            is ToggleSiteDarkening -> toggleSiteDarkening(event.url)

            DockSwipeOpened -> countDockSwipe()

            is SetHintSettings -> setHints(event.hints)

            is SetSearchSuggestions -> {
                updateUiState { it.copy(settings = it.settings.copy(searchSuggestions = event.mode)) }
                scope.launch(ioDispatcher) { settingsRepository.setSearchSuggestions(event.mode) }
            }

            is SetFestiveThemeEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(festiveThemeChoice = event.enabled)) }
                scope.launch(ioDispatcher) { settingsRepository.setFestiveThemeEnabled(event.enabled) }
            }

            is BrowserUiEvent.PauseDownload -> {
                Log.d(TAG, "Download command: pause ${event.id}")
                downloadCoordinator.pauseDownload(event.id)
            }

            is BrowserUiEvent.ResumeDownload -> {
                Log.d(TAG, "Download command: resume ${event.id}")
                downloadCoordinator.resumeDownload(event.id)
            }

            is BrowserUiEvent.CancelDownload -> {
                Log.d(TAG, "Download command: cancel ${event.id}")
                downloadCoordinator.cancelDownload(event.id)
            }

            is BrowserUiEvent.RetryDownload -> {
                Log.d(TAG, "Download command: retry ${event.id}")
                downloadCoordinator.retryDownload(event.id)
            }

            is BrowserUiEvent.DeleteDownload -> {
                Log.d(TAG, "Download command: delete ${event.id}")
                downloadCoordinator.deleteDownload(event.id, event.deleteFile)
            }

            is BrowserUiEvent.SetThemeMode -> {
                updateUiState { it.copy(settings = it.settings.copy(themeMode = event.mode)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setThemeMode(event.mode)
                }
            }

            is BrowserUiEvent.SetSearchEngine -> {
                Log.d(TAG, "Navigation command: set search engine ${event.engine.id}")
                searchCoordinator.setSearchEngine(event.engine)
            }

            is BrowserUiEvent.SetAdBlockerEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isAdBlockerEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setAdBlockerEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetAdRedirectProtectionEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isAdRedirectProtectionEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setAdRedirectProtectionEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetAutoConsentEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(autoConsentEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setAutoConsentEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetCleanYouTubePlayerEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isCleanYouTubePlayerEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setCleanYouTubePlayerEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetTrackingProtectionEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isTrackingProtectionEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setTrackingProtectionEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetOpenInAppsEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isOpenInAppsEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setOpenInAppsEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetVibrationEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isVibrationEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setVibrationEnabled(event.enabled)
                }
            }

            is BrowserUiEvent.SetGrayUnloadedTabsEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isGrayUnloadedTabsEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setGrayUnloadedTabsEnabled(event.enabled)
                }
            }

            is SetDockLayout -> {
                updateUiState { it.copy(settings = it.settings.copy(dockLayout = event.layout)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setDockLayout(event.layout)
                }
            }

            is SetTabSwitchAnimation -> {
                updateUiState { it.copy(settings = it.settings.copy(tabSwitchAnimation = event.animation)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setTabSwitchAnimation(event.animation)
                }
            }

            is SetBackgroundPlaybackEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isBackgroundPlaybackEnabled = event.enabled)) }
                scope.launch(ioDispatcher) {
                    settingsRepository.setBackgroundPlaybackEnabled(event.enabled)
                }
            }

            BrowserUiEvent.DismissFeedbackPrompt -> {
                updateUiState {
                    it.copy(
                        isFeedbackCardVisible = false,
                        settings = it.settings.copy(feedbackPromptState = FeedbackPromptState.DISMISSED),
                    )
                }
                scope.launch(ioDispatcher) {
                    settingsRepository.setFeedbackPromptState(FeedbackPromptState.DISMISSED)
                }
            }

            is BrowserUiEvent.SnoozeFeedbackPrompt -> {
                val snoozedUntil = currentTimeProvider() + event.durationMs
                updateUiState {
                    it.copy(
                        isFeedbackCardVisible = false,
                        settings =
                            it.settings.copy(
                                feedbackPromptState = FeedbackPromptState.SNOOZED,
                                feedbackPromptSnoozedUntil = snoozedUntil,
                            ),
                    )
                }
                scope.launch(ioDispatcher) {
                    settingsRepository.snoozeFeedbackPrompt(snoozedUntil)
                }
            }

            BrowserUiEvent.OpenFeedbackSheet -> {
                updateUiState { it.copy(isFeedbackSheetVisible = true) }
            }

            BrowserUiEvent.CloseFeedbackSheet -> {
                updateUiState { it.copy(isFeedbackSheetVisible = false) }
            }

            HomeUiEvent.OpenTutorial -> {
                updateUiState { it.copy(isTutorialVisible = true) }
            }

            HomeUiEvent.CloseTutorial -> {
                updateUiState { it.copy(isTutorialVisible = false) }
            }

            HomeUiEvent.CompleteTutorial -> {
                updateUiState {
                    it.copy(isTutorialVisible = false, settings = it.settings.copy(isTutorialCompleted = true))
                }
                scope.launch(ioDispatcher) { settingsRepository.setTutorialCompleted(true) }
            }

            HomeUiEvent.DismissTutorialCard -> {
                updateUiState { it.copy(settings = it.settings.copy(isTutorialCompleted = true)) }
                scope.launch(ioDispatcher) { settingsRepository.setTutorialCompleted(true) }
            }

            is HomeUiEvent.DownloadSeen -> {
                if (getCurrentState().settings.homeDownloadId == event.id) {
                    updateUiState { it.copy(settings = it.settings.copy(homeDownloadId = null)) }
                    scope.launch(ioDispatcher) { settingsRepository.setHomeDownload(null) }
                }
            }

            HomeUiEvent.UpdateSeen -> {
                getCurrentState().installedVersion?.name?.let { version ->
                    updateUiState { it.copy(settings = it.settings.copy(seenVersion = version)) }
                    scope.launch(ioDispatcher) { settingsRepository.setSeenVersion(version) }
                }
            }

            is FeatureTipEvent -> {
                val settings = getCurrentState().settings
                val tips = event.applyTo(settings.featureTips)
                // Before the stored settings are read, this would overwrite them.
                if (settings.isLoaded && tips != settings.featureTips) {
                    updateUiState { it.copy(settings = it.settings.copy(featureTips = tips)) }
                    scope.launch(ioDispatcher) { settingsRepository.setFeatureTips(tips) }
                }
            }

            is HomeUiEvent.SetHomePrivacyCardEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isHomePrivacyCardEnabled = event.enabled)) }
                scope.launch(ioDispatcher) { settingsRepository.setHomePrivacyCardEnabled(event.enabled) }
            }

            is HomeUiEvent.SetHomeSearchFieldEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isHomeSearchFieldEnabled = event.enabled)) }
                scope.launch(ioDispatcher) { settingsRepository.setHomeSearchFieldEnabled(event.enabled) }
            }

            is HomeUiEvent.SetHomeFrequentSitesEnabled -> {
                updateUiState {
                    it.copy(
                        settings = it.settings.copy(isHomeFrequentSitesEnabled = event.enabled),
                        isFrequentSitesOffNoticeShown = it.isFrequentSitesOffNoticeShown && !event.enabled,
                    )
                }
                scope.launch(ioDispatcher) { settingsRepository.setHomeFrequentSitesEnabled(event.enabled) }
            }

            is HomeUiEvent.SetFrequentSitesOffNotice ->
                updateUiState { it.copy(isFrequentSitesOffNoticeShown = event.isShown) }

            is HomeUiEvent.SetSearchRecentHistoryEnabled -> {
                updateUiState { it.copy(settings = it.settings.copy(isSearchRecentHistoryEnabled = event.enabled)) }
                scope.launch(ioDispatcher) { settingsRepository.setSearchRecentHistoryEnabled(event.enabled) }
            }

            is BrowserUiEvent.UpdateDefaultBrowserStatus -> {
                updateDefaultBrowserStatus(event.isDefault)
            }
        }
    }

    /** A hint already in the state goes with its switch; a confirmation the user asked for stays. */
    private fun setHints(hints: HintSettings) {
        updateUiState { state ->
            state.copy(
                settings = state.settings.copy(hints = hints),
                externalAppPrompt = state.externalAppPrompt
                    ?.takeIf { it.requiresConfirmation || hints.isShown(Hint.OPEN_IN_APP) },
                openInAppExclusionPrompt = state.openInAppExclusionPrompt
                    ?.takeIf { hints.isShown(Hint.OPEN_IN_APP_QUESTION) },
            )
        }
        scope.launch(ioDispatcher) { settingsRepository.setHintSettings(hints) }
    }

    /** Counts until the swipe is learned; the count is then left alone. */
    private fun toggleSiteDarkening(url: String) {
        val site = allowlistSiteOf(url) ?: return
        var sites = emptySet<String>()
        updateUiState {
            val off = it.settings.darkeningOffSites
            sites = if (site in off) off - site else off + site
            it.copy(settings = it.settings.copy(darkeningOffSites = sites))
        }
        scope.launch(ioDispatcher) { settingsRepository.setDarkeningOffSites(sites) }
    }

    private fun countDockSwipe() {
        var count = 0
        updateUiState {
            val settings = it.settings
            if (!settings.isLoaded || settings.isDockSwipeLearned) return@updateUiState it
            count = settings.dockSwipeCount + 1
            it.copy(settings = settings.copy(dockSwipeCount = count))
        }
        if (count > 0) scope.launch(ioDispatcher) { settingsRepository.setDockSwipeCount(count) }
    }
}
