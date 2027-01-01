package com.jestk.browser.ui.views

import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.jestk.browser.domain.model.BlockedAdNavigationPrompt
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.PopupBlockedPrompt
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.PageCover
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DownloadFailure
import com.jestk.browser.ui.viewmodel.FavoriteNotice
import com.jestk.browser.ui.viewmodel.LastTabPrompt
import com.jestk.browser.ui.viewmodel.OpenInAppExclusionPrompt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.lang.reflect.Modifier

@RunWith(RobolectricTestRunner::class)
class PageCoverTest {
    private val page = BrowserUiState(
        tabs = listOf(Tab(id = "tab", url = "https://example.com/")),
        activeTabId = "tab",
        currentUrl = "https://example.com/",
    )
    private val searchResults = page.copy(
        currentUrl = SearchEngine.DEFAULT_ENGINES.first().buildSearchUrl("tea"),
    )

    /** A state that shows [layer]; a new layer does not compile until it has one. */
    private fun stateShowing(layer: PageLayer): BrowserUiState = when (layer) {
        PageLayer.FullScreenSurface -> page.copy(activeOverlay = OverlayType.TAB_GRID)
        PageLayer.FirstPaintSnapshot -> page.copy(
            tabs = listOf(Tab(id = "tab", url = "https://example.com/", snapshotPath = "/snapshots/tab.jpg")),
            awaitingFirstPaintTabIds = setOf("tab"),
        )
        PageLayer.Menu -> page.copy(isMenuExpanded = true)
        PageLayer.SearchEngineEditor -> page.copy(isSearchEngineSwitcherEditExpanded = true)
        PageLayer.LinkContextMenu -> page.copy(linkContextMenuUrl = "https://a.com/")
        PageLayer.ImageContextMenu -> page.copy(selectedImageUrl = "https://a.com/i.png")
        PageLayer.Tutorial -> page.copy(isTutorialVisible = true)
        PageLayer.DockPrompt -> page.copy(showClearHistoryPrompt = true)
        PageLayer.FullscreenVideo -> page.copy(isFullscreenCustomView = true)
        PageLayer.MiniPlayer -> page.copy(
            isVideoPlaying = true,
            fullscreenCustomView = View(ApplicationProvider.getApplicationContext()),
        )
        PageLayer.SearchEngineSwitcher -> searchResults
        PageLayer.UndoTabClosePill ->
            page.copy(showUndoTabCloseSnackbar = true, recentlyClosedTab = Tab(id = "old", url = "https://a.com/"))
        PageLayer.DownloadPill -> page.copy(showDownloadSnackbar = true, lastDownloadNotification = DownloadItem())
        PageLayer.DownloadFailedPill -> page.copy(downloadFailure = DownloadFailure(1L, "a.zip", "failed"))
        PageLayer.FavoritePill -> page.copy(favoriteNotice = FavoriteNotice(1L, added = true))
        PageLayer.PreviewsOffPill -> page.copy(isPreviewsOffNoticeShown = true)
        PageLayer.FrequentSitesOffPill -> page.copy(isFrequentSitesOffNoticeShown = true)
        PageLayer.ExternalAppPill -> page.copy(
            externalAppPrompt = ExternalAppPrompt(
                tabId = "tab",
                appName = "App",
                intentUri = "app://a",
                domain = "a.com",
                requiresConfirmation = false,
            ),
        )
        PageLayer.OpenInAppExclusionPill -> page.copy(openInAppExclusionPrompt = OpenInAppExclusionPrompt("tab", "a.com"))
        PageLayer.PopupBlockedPill -> page.copy(popupBlocked = PopupBlockedPrompt("https://a.com/"))
        PageLayer.BlockedAdPill -> page.copy(blockedAdNavigation = BlockedAdNavigationPrompt("https://ad.com/", "tab"))
        PageLayer.LastTabPill -> page.copy(lastTabPrompt = LastTabPrompt("old", "tab"))
        PageLayer.DomainGroupChip -> page.copy(
            domainGroupSuggestion = DomainGroupSuggestion("work", "example.com", "Example", listOf("tab")),
        )
    }

    @Test
    fun aPageWithNothingOverItIsUncovered() {
        assertThat(pageCover(page, isOldPageShown = false)).isEqualTo(PageCover.None)
    }

    @Test
    fun theTabSwitchCardCoversThePage() {
        assertThat(pageCover(page, isOldPageShown = true)).isEqualTo(PageCover.Full)
    }

    @Test
    fun aPageShrunkIntoTheDocksCardIsCovered() {
        assertThat(pageCover(page, isOldPageShown = false, isPageCarded = true)).isEqualTo(PageCover.Full)
    }

    @Test
    fun everyLayerCountsAsItsOwnCover() {
        PageLayer.entries.forEach { layer ->
            val state = stateShowing(layer)

            assertWithMessage("$layer is shown").that(layer.isShown(state)).isTrue()
            assertWithMessage("$layer is absent from the bare page").that(layer.isShown(page)).isFalse()
            assertWithMessage("cover of $layer").that(pageCover(state, isOldPageShown = false)).isEqualTo(layer.cover)
        }
    }

    @Test
    fun menusTheTutorialAndTheSnapshotRuleOutEveryCopyAndTheSwitcherOnlyAWholePageOne() {
        val full = listOf(
            PageLayer.LinkContextMenu,
            PageLayer.ImageContextMenu,
            PageLayer.Tutorial,
            PageLayer.FirstPaintSnapshot,
        ).map { pageCover(stateShowing(it), isOldPageShown = false) }

        assertThat(full.distinct()).containsExactly(PageCover.Full)
        assertThat(pageCover(searchResults, isOldPageShown = false)).isEqualTo(PageCover.Pills)
    }

    @Test
    fun theSearchEngineSwitcherLeavesWithTheDock() {
        val dockHidden = searchResults.copy(isBottomBarVisible = false)

        assertThat(pageCover(dockHidden, isOldPageShown = false)).isEqualTo(PageCover.None)
    }

    /**
     * A new field of the UI state fails here. If it shows something in the main window over the
     * page, give it a [PageLayer] first; then add its name.
     */
    @Test
    fun everyFieldOfTheUiStateWasCheckedForALayer() {
        val checked = """
            workspaces activeWorkspaceId tabs allTabs folders domainGroupDismissals domainGroupSuggestion
            activeTabId findInPageTabId loadedTabIds awaitingFirstPaintTabIds homeHoldTabIds awaitingResponseTabIds
            externalAppTabIds backgroundOpenedTabId lastTabPrompt recentlyClosedTab showUndoTabCloseSnackbar
            externalAppPrompt sitePermissionPrompt httpAuthPrompt sitePermissionGrants openInAppExclusionPrompt activeOverlay
            activeScreen currentUrl pageTitle isLoading loadingProgress canGoBack canGoForward searchQuery
            searchHistorySuggestions webSuggestions isSearchHistoryExpanded isHistoryFromMenu historyGrouping isLoadingMoreHistory hasMoreHistory
            favorites frequentSites workspaceHomeData favoriteNotice downloads lastDownloadNotification
            showDownloadSnackbar downloadFailure duplicateDownloadPrompt downloadConfirmPrompt activeDownloadIds
            downloadProgressMap settings isPreviewsOffNoticeShown isFrequentSitesOffNoticeShown isBottomBarVisible activeThemeColor activeBottomThemeColor
            isMenuExpanded isVideoPlaying playingTabIds dockAudio tabMedia isFullscreenCustomView fullscreenCustomView
            linkContextMenuUrl selectedImageUrl imageContextMenuLinkUrl contextMenuAnchor isDefaultBrowser
            isFeedbackCardVisible installedVersion settingsTarget isFeedbackSheetVisible isTutorialVisible isFolderSheetVisible folderSheetTargetTabId
            folderSheetEditingFolderId showAddFavoritePrompt showClearHistoryPrompt searchEngines
            showAddEditSearchEnginePrompt editingSearchEngine isSearchEngineSwitcherEditExpanded blockedAdsCount
            blockedTrackersCount cleanPlayerVideoId cleanPlayerOriginalUrl cleanPlayerStartSeconds insecureHttpPrompts
            blockedAdNavigation allowedAdNavigationUrls documentAllowedHostsByTab certificateErrorsByTab crashedTabIds popupBlocked
            allowedInsecureHosts siteAllowlist contentBlocking siteBlockingPromptHost siteBlockingPromptWorkspaceId userScripts
            backupStatus siteData homeWallpapers simpleWindows isSimpleWindowOpening
        """.trim().split(Regex("\\s+"))
        val fields = BrowserUiState::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.name }

        assertThat(fields).containsExactlyElementsIn(checked)
    }
}
