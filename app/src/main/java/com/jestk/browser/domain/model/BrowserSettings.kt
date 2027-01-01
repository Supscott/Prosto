package com.jestk.browser.domain.model

data class BrowserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val isAdBlockerEnabled: Boolean = true,
    val isAdRedirectProtectionEnabled: Boolean = true,
    val autoConsentEnabled: Boolean = true,
    val isCleanYouTubePlayerEnabled: Boolean = false,
    val isTrackingProtectionEnabled: Boolean = true,
    val hiddenSearchPageEngineIds: Set<String> = emptySet(),
    val isOpenInAppsEnabled: Boolean = true,
    /** Sites the user chose never to be offered in an app (passive pill only). */
    val openInAppExcludedSites: Set<String> = emptySet(),
    /** Explicit (swipe) dismissals of the open-in-app pill per site, toward the "don't offer" question. */
    val openInAppDismissCounts: Map<String, Int> = emptyMap(),
    val isVibrationEnabled: Boolean = true,
    val isGrayUnloadedTabsEnabled: Boolean = true,
    val feedbackPromptState: FeedbackPromptState = FeedbackPromptState.VISIBLE,
    val feedbackPromptSnoozedUntil: Long = 0L,
    val isHomePrivacyCardEnabled: Boolean = true,
    val isHomeSearchFieldEnabled: Boolean = true,
    /** Home's row of frequently visited sites. Visits are counted either way. */
    val isHomeFrequentSitesEnabled: Boolean = true,
    /** The last visited pages on the search page before anything is typed. History is kept either way. */
    val isSearchRecentHistoryEnabled: Boolean = true,
    val isTutorialCompleted: Boolean = false,
    val isBackgroundPlaybackEnabled: Boolean = true,
    val isAskBeforeDownloadEnabled: Boolean = true,
    /** The user's winter theme switch (PRO-181); null = never chosen, so the season decides (PRO-308). */
    val festiveThemeChoice: Boolean? = null,
    val dockLayout: DockLayout = DockLayout.TAB_PILL,
    val tabSwitchAnimation: TabSwitchAnimation = TabSwitchAnimation.NONE,
    val dockOptions: DockOptions = DockOptions(),
    val hints: HintSettings = HintSettings(),
    val searchSuggestions: SearchSuggestionsMode = SearchSuggestionsMode.ASK,
    val pageTextZoom: Int = PageTextZoom.DEFAULT,
    /** In the dark theme, pages without a dark theme of their own are darkened by the WebView. */
    val isSiteDarkeningEnabled: Boolean = true,
    /** Sites (registrable domains) the user switched that darkening off for. */
    val darkeningOffSites: Set<String> = emptySet(),
    /** Times the menu or the workspaces were opened by swiping the dock, up to [SWIPES_TO_LEARN] (PRO-492). */
    val dockSwipeCount: Int = 0,
    /** The finished download that Home still shows as a card; null once it was opened or dismissed (APP-598). */
    val homeDownloadId: Long? = null,
    /** The version whose "Prosto was updated" card was answered (APP-598). */
    val seenVersion: String? = null,
    val featureTips: FeatureTips = FeatureTips(),
    /** False for the in-memory default; true once the stored settings were read from the database. */
    val isLoaded: Boolean = false,
) {
    val isAutoConsentEnabled: Boolean
        get() = autoConsentEnabled

    /** The dock swipe has been learned, so its hint is gone for good. */
    val isDockSwipeLearned: Boolean
        get() = dockSwipeCount >= SWIPES_TO_LEARN

    companion object {
        const val SWIPES_TO_LEARN = 2
    }
}
