package com.jestk.browser.ui.viewmodel

import androidx.compose.ui.geometry.Offset
import com.jestk.browser.domain.model.SimpleWindow
import com.jestk.browser.domain.model.SiteDataState
import com.jestk.browser.domain.model.BlockedAdNavigationPrompt
import com.jestk.browser.domain.model.PopupBlockedPrompt
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.InsecureHttpPrompt
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.domain.model.siteName
import com.jestk.browser.engine.download.DownloadProgressInfo

data class BrowserUiState(
    // Workspaces
    val workspaces: List<Workspace> = Workspace.DEFAULT_WORKSPACES,
    val activeWorkspaceId: String = Workspace.DEFAULT_PERSONAL_ID,
    // Scripts the user added in Settings
    val userScripts: List<UserScript> = emptyList(),
    /** The export or import that runs or just ended; null while its dialog is closed. */
    val backupStatus: BackupStatus? = null,
    val siteData: SiteDataState = SiteDataState(),
    // Tabs & Sessions
    val tabs: List<Tab> = emptyList(),
    val allTabs: List<Tab> = emptyList(),
    val folders: List<TabFolder> = emptyList(),
    /** Per workspace and site: the ungrouped tab count when its folder suggestion was dismissed. Not persisted. */
    val domainGroupDismissals: Map<com.jestk.browser.domain.model.DomainGroupKey, Int> = emptyMap(),
    /** The "create a folder for these tabs" chip; derived from tabs by [launchDomainGroupSuggestions]. */
    val domainGroupSuggestion: com.jestk.browser.domain.model.DomainGroupSuggestion? = null,
    /** The tab whose page is being searched: the find bar replaces the dock. */
    val findInPageTabId: String? = null,
    val activeTabId: String? = null,
    val loadedTabIds: Set<String> = emptySet(),
    /** Mirrors `WebViewPool.awaitingFirstPaintTabIds`: tabs whose WebView shows no page yet. */
    val awaitingFirstPaintTabIds: Set<String> = emptySet(),
    /** Tabs whose load started from Home; each shows Home until its first frame. */
    val homeHoldTabIds: Set<String> = emptySet(),
    /** Tabs whose load, submitted from Home, has had no page callback yet. */
    val awaitingResponseTabIds: Set<String> = emptySet(),
    /** Tabs opened by a link from another app; Back at their history start returns to it. */
    val externalAppTabIds: Set<String> = emptySet(),
    /** Tabs shown without the dock (APP-650); at most one window, popups of its page included. */
    val simpleWindows: Map<String, SimpleWindow> = emptyMap(),
    /** A window was asked for and its tab is not there yet: nothing of the browser shows meanwhile. */
    val isSimpleWindowOpening: Boolean = false,
    /** The tab "Open in Background" added last; the dock strip scrolls once to show it. Not persisted. */
    val backgroundOpenedTabId: String? = null,
    /** The "Last tab" pill offered after the app opened a Home tab on return. Not persisted. */
    val lastTabPrompt: LastTabPrompt? = null,
    val recentlyClosedTab: Tab? = null,
    val showUndoTabCloseSnackbar: Boolean = false,
    val externalAppPrompt: ExternalAppPrompt? = null,
    /** The camera / microphone / location request a page of the active tab waits on; see [SitePermissionController]. */
    val sitePermissionPrompt: com.jestk.browser.domain.model.SitePermissionPrompt? = null,
    /** The HTTP sign-in a server of the active tab waits for. */
    val httpAuthPrompt: com.jestk.browser.domain.model.HttpAuthPrompt? = null,
    /** Origins with a remembered camera / microphone grant ("Allow always"), for Settings. */
    val sitePermissionGrants: Map<String, Set<com.jestk.browser.domain.model.SiteResource>> = emptyMap(),
    val openInAppExclusionPrompt: OpenInAppExclusionPrompt? = null,
    // Active Viewport / Overlay
    val activeOverlay: OverlayType = OverlayType.NONE,
    val activeScreen: ScreenType = ScreenType.NONE,
    // Web Navigation & Progress (for active tab; isolated per tab by TabCoordinator)
    val currentUrl: String = "",
    val pageTitle: String = "",
    val isLoading: Boolean = false,
    val loadingProgress: Float = 0f,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    // Search Overlay State
    val searchQuery: String = "",
    val searchHistorySuggestions: List<HistoryItem> = emptyList(),
    /** The search engine's suggestions for what is typed; filled by [launchSearchSuggestions]. */
    val webSuggestions: List<String> = emptyList(),
    val isSearchHistoryExpanded: Boolean = false,
    /** The expanded history was opened from the menu: Back closes it instead of collapsing. */
    val isHistoryFromMenu: Boolean = false,
    /** Kept while the app runs, so the history reopens as it was left. */
    val historyGrouping: HistoryGrouping = HistoryGrouping.DAY,
    val isLoadingMoreHistory: Boolean = false,
    val hasMoreHistory: Boolean = true,
    // Favorites & Recents
    val favorites: List<FavoriteItem> = emptyList(),

    /** Domains of Home's "Frequently visited" row in the active workspace, in order (APP-585). */
    val frequentSites: List<String> = emptyList(),
    val workspaceHomeData: Map<String, com.jestk.browser.domain.model.WorkspaceHomeData> = emptyMap(),
    val favoriteNotice: FavoriteNotice? = null,
    // Downloads
    val downloads: List<DownloadItem> = emptyList(),
    val lastDownloadNotification: DownloadItem? = null,
    val showDownloadSnackbar: Boolean = false,
    val downloadFailure: DownloadFailure? = null,
    val duplicateDownloadPrompt: DownloadItem? = null,
    val downloadConfirmPrompt: com.jestk.browser.domain.model.DownloadConfirmRequest? = null,
    val activeDownloadIds: Set<Long> = emptySet(),
    val downloadProgressMap: Map<Long, DownloadProgressInfo> = emptyMap(),
    /** Tabs whose page is an old copy from the HTTP cache, and the address of that copy. */
    val cachedPageUrls: Map<String, String> = emptyMap(),
    // Settings
    val settings: BrowserSettings = BrowserSettings(),
    val isPreviewsOffNoticeShown: Boolean = false,
    /** The wallpaper file each Home tab shows (PRO-579); chosen when the tab first appears. */
    val homeWallpapers: Map<String, String> = emptyMap(),
    // Update
    // UI Dynamics & Gestures
    val isBottomBarVisible: Boolean = true,
    val activeThemeColor: Int? = null,
    val activeBottomThemeColor: Int? = null,
    val isMenuExpanded: Boolean = false,
    // Media & Fullscreen
    val isVideoPlaying: Boolean = false,
    /** Hidden tabs that keep playing audible media (Background playback on): the dock marks them. */
    val playingTabIds: Set<String> = emptySet(),
    /** The tab the dock's player button belongs to; null while there is none. */
    val dockAudio: com.jestk.browser.domain.model.DockAudio? = null,
    /** What the tab whose menu or mini-player is open plays; null until the first probe has answered. */
    val tabMedia: com.jestk.browser.domain.model.TabMediaProbe? = null,
    val isFullscreenCustomView: Boolean = false,
    val fullscreenCustomView: android.view.View? = null,
    val linkContextMenuUrl: String? = null,
    val selectedImageUrl: String? = null,
    val imageContextMenuLinkUrl: String? = null,
    val contextMenuAnchor: Offset? = null,
    val isDefaultBrowser: Boolean = true,
    val isFeedbackCardVisible: Boolean = true,
    val installedVersion: com.jestk.browser.domain.model.InstalledVersion? = null,
    /** What the last opening of Settings was for; null for its list of categories. */
    val settingsTarget: com.jestk.browser.ui.screens.SettingsTarget? = null,
    val isFeedbackSheetVisible: Boolean = false,
    val isTutorialVisible: Boolean = false,
    val isFolderSheetVisible: Boolean = false,
    val folderSheetTargetTabId: String? = null,
    val folderSheetEditingFolderId: String? = null,
    val showAddFavoritePrompt: Boolean = false,
    val showClearHistoryPrompt: Boolean = false,
    val searchEngines: List<SearchEngine> = SearchEngine.DEFAULT_ENGINES,
    val showAddEditSearchEnginePrompt: Boolean = false,
    val editingSearchEngine: SearchEngine? = null,
    val isSearchEngineSwitcherEditExpanded: Boolean = false,
    val blockedAdsCount: Long = 0L,
    val blockedTrackersCount: Long = 0L,
    val cleanPlayerVideoId: String? = null,
    val cleanPlayerOriginalUrl: String? = null,
    val cleanPlayerStartSeconds: Int = 0,
    /** Unanswered "Site is not secure" cards by the tab each waits on; "" for one raised before any tab was there. */
    val insecureHttpPrompts: Map<String, InsecureHttpPrompt> = emptyMap(),
    val blockedAdNavigation: BlockedAdNavigationPrompt? = null,
    val allowedAdNavigationUrls: Set<String> = emptySet(),
    /** Hosts allowed through a `$document` block page, per tab id; see [allowsDocument]. */
    val documentAllowedHostsByTab: Map<String, Set<String>> = emptyMap(),
    /** Tabs whose last main page was refused for its certificate, per tab id. */
    val certificateErrorsByTab: Map<String, CertificateError> = emptyMap(),
    /** Tabs whose page keeps crashing: they show the crash screen and do not load by themselves. */
    val crashedTabIds: Set<String> = emptySet(),
    val popupBlocked: PopupBlockedPrompt? = null,
    val allowedInsecureHosts: Set<String> = emptySet(),
    /** Every persisted per-site blocking switch-off, for all workspaces (CB-14). */
    val siteAllowlist: List<com.jestk.browser.domain.model.SiteAllowlistEntry> = emptyList(),
    /** Protection level and filter-list state for the settings screen (CB-15). */
    val contentBlocking: com.jestk.browser.engine.adblock.ContentBlockingStatus = com.jestk.browser.engine.adblock.ContentBlockingStatus(),
    /** The site the "Disable blocking" prompt is asking about; null while it is closed. */
    val siteBlockingPromptHost: String? = null,
    /** The workspace of the tab that opened the prompt: a "this workspace" switch-off is scoped to it. */
    val siteBlockingPromptWorkspaceId: String? = null,
) {
    val visibleSearchPageEngines: List<SearchEngine>
        get() = searchEngines.filter { it.id !in settings.hiddenSearchPageEngineIds }

    val activeWorkspace: Workspace?
        get() = workspaces.find { it.id == activeWorkspaceId } ?: workspaces.firstOrNull()

    val activeTab: Tab?
        get() = tabs.find { it.id == activeTabId }

    /** The wallpaper file behind the active Home tab, if its workspace still has it. */
    val activeHomeWallpaper: String?
        get() = homeWallpapers[activeTabId]?.takeIf { activeWorkspace?.wallpapers?.contains(it) == true }

    /** The card of the tab in front: another tab's card waits for that tab. */
    val insecureHttpPrompt: InsecureHttpPrompt?
        get() = insecureHttpPrompts[activeTabId.orEmpty()] ?: insecureHttpPrompts[""]

    val simpleWindow: SimpleWindow?
        get() = simpleWindows[activeTabId]

    val isSimpleWindow: Boolean
        get() = simpleWindow != null || isSimpleWindowOpening

    /** The blank surface between a link and its window covers the whole screen. */
    val isSimpleWindowCoverShown: Boolean
        get() = isSimpleWindowOpening && simpleWindow == null

    /** A shortcut's window has no bar while its page stays on the shortcut's own site. */
    val hasSimpleBar: Boolean
        get() {
            val ownSite = (simpleWindow ?: return false).ownSite ?: return true
            return (siteName(currentUrl) ?: return false) != ownSite
        }

    val activeTabIndex: Int
        get() = if (tabs.isEmpty()) 0 else tabs.indexOfFirst { it.id == activeTabId }.coerceIn(0, tabs.lastIndex)

    val autoConsentEnabled: Boolean
        get() = settings.autoConsentEnabled

    val isHome: Boolean
        get() =
            activeOverlay == OverlayType.HOME ||
                (
                    !isLoading &&
                        activeOverlay == OverlayType.NONE &&
                        currentUrl.isEmpty() &&
                        (activeTab?.url.isNullOrEmpty() || activeTab?.url == "about:blank")
                )

    /**
     * Whether the main viewport renders the Home page. Opening the workspace switcher replaces the
     * overlay with [OverlayType.WORKSPACES], which makes [isHome] false; the live app is the active
     * workspace card there, so a home tab must keep drawing Home instead of an empty background.
     */
    val isHomeContentVisible: Boolean
        get() = isHome ||
            (isWorkspacesOverviewVisible && activeTab?.isHomeTab != false) ||
            firstPaintPlaceholder == FirstPaintPlaceholder.HOME

    /**
     * Search opened over a tab that is still Home. [isHome] is false while an overlay is open, so
     * without this Home would vanish and the overlay would open over a blank page; the Home field
     * flies into the overlay's pill only if Home is still drawn under it.
     */
    val isHomeBehindSearch: Boolean
        get() =
            activeOverlay == OverlayType.SEARCH &&
                (currentUrl.isEmpty() || currentUrl == "about:blank") &&
                (activeTab?.url.isNullOrEmpty() || activeTab?.url == "about:blank")

    /** Home is on screen, which [isHome] alone does not tell: a load submitted from Home keeps it until first paint. */
    val isHomeDrawn: Boolean
        get() = isHomeContentVisible || isHomeBehindSearch

    /** The certificate error screen on show: the active tab has one and Home is not drawn instead. */
    val shownCertificateError: CertificateError?
        get() = activeTabId?.let { certificateErrorsByTab[it] }?.takeUnless { isHomeContentVisible }

    /** The crash screen is on show; a certificate error that came later covers it. */
    val isPageCrashShown: Boolean
        get() = activeTabId in crashedTabIds && activeTabId !in certificateErrorsByTab && !isHomeContentVisible

    /** A full-page screen of the app stands in for the active tab's page. */
    val isPageErrorShown: Boolean
        get() = shownCertificateError != null || isPageCrashShown

    /** The active tab's load has had no answer from the network yet: the pill's fill runs back and forth. */
    val isAwaitingResponse: Boolean
        get() {
            val tabId = activeTabId ?: return false
            return isLoading && tabId in awaitingResponseTabIds && tabId !in certificateErrorsByTab
        }

    /**
     * What covers the active tab until its WebView paints the page, or null when the WebView
     * already shows it. Same-WebView navigations need none: Chromium keeps the old page painted
     * until the new one commits.
     */
    val firstPaintPlaceholder: FirstPaintPlaceholder?
        get() {
            val tab = activeTab ?: return null
            if (tab.id !in awaitingFirstPaintTabIds) return null
            if (tab.id in homeHoldTabIds) return FirstPaintPlaceholder.HOME
            val hasPage = tab.url.isNotEmpty() && tab.url != "about:blank"
            return if (hasPage && !tab.snapshotPath.isNullOrBlank()) FirstPaintPlaceholder.SNAPSHOT else null
        }

    /**
     * Settings/Downloads are opened by [com.jestk.browser.ui.navigation.ActionDock] via
     * `activeScreen`, and the UI renders them from this predicate. Keeping the check here
     * prevents the screen state and the render condition from drifting apart again.
     */
    val isSettingsVisible: Boolean
        get() = activeScreen == ScreenType.SETTINGS || activeOverlay == OverlayType.SETTINGS

    val activeTopThemeColor: Int?
        get() = activeThemeColor

    val isDownloadsVisible: Boolean
        get() = activeScreen == ScreenType.DOWNLOADS || activeOverlay == OverlayType.DOWNLOADS

    val isWorkspacesOverviewVisible: Boolean
        get() = activeOverlay == OverlayType.WORKSPACES

    val searchPageMatch: Pair<SearchEngine, String>?
        get() {
            if (isHome) return null
            val activeTabUrl = activeTab?.url.orEmpty()
            val candidate = currentUrl.ifEmpty { activeTabUrl }
            return SearchEngine.findMatchingEngineAndQuery(candidate, searchEngines)
        }

    fun isTabLoaded(tabId: String): Boolean = tabId in loadedTabIds || tabId == activeTabId

    /** Applies the pool's awaiting set; a Home hold ends with the first frame of its tab. */
    fun withAwaitingFirstPaint(awaiting: Set<String>): BrowserUiState =
        copy(
            awaitingFirstPaintTabIds = awaiting,
            homeHoldTabIds = homeHoldTabIds.intersect(awaiting),
        )

    fun getFolder(folderId: String): TabFolder? = folders.find { it.id == folderId }

    fun getTabsInFolder(folderId: String): List<Tab> = tabs.filter { it.folderId == folderId }
}
