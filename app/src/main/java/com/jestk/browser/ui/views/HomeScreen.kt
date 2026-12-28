package com.jestk.browser.ui.views

import com.jestk.browser.ui.skin.SkinTheme
import com.jestk.browser.ui.skin.SkinFieldBox
import com.jestk.browser.ui.skin.SkinHeadWindow
import com.jestk.browser.ui.skin.SkinScene
import com.jestk.browser.ui.skin.currentSkin
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.FeatureTip
import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.WallpaperTone
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.components.dockSwipeHintRoom
import com.jestk.browser.ui.components.isDockSwipeHintDue
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.festive.FestiveHomeSnow
import com.jestk.browser.ui.festive.FestiveThemeToggle
import com.jestk.browser.ui.festive.festiveSnowCap
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.rememberWorkspaceColorScheme
import com.jestk.browser.ui.viewmodel.AssignHomeWallpaper
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.PinFrequentSite
import com.jestk.browser.ui.viewmodel.RemoveFrequentSite

private val ScreenGutter = 16.dp
private val CardCap = 7.dp

/** The least height of the scene layout; a larger font makes the stage and the labels taller. */
private val SceneMinHeight = 500.dp
private val SceneMinHeightPerFontScale = 160.dp

/**
 * Home Screen: a coloured scene with one live thing at a time (an event, else what the blocker has done), the
 * field that opens search, the frequent sites, and the favourites in a sheet at the bottom edge.
 */
@Composable
fun HomeScreen(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false,
) {
    val wallpaperTabId = uiState.activeTabId
    if (!isPreview && uiState.activeWorkspace?.wallpapers?.isNotEmpty() == true && wallpaperTabId != null) {
        LaunchedEffect(wallpaperTabId) { onEvent(AssignHomeWallpaper(wallpaperTabId)) }
    }
    val wallpaper = uiState.activeHomeWallpaper
    val appIsDark = LocalIsDarkTheme.current
    // Incognito keeps its own violet.
    val tone = if (wallpaper == null || uiState.activeTab?.isIncognito == true) WallpaperTone.UNKNOWN else WallpaperTone.of(wallpaper)
    val backdrop = homeLook(tone, appIsDark)
    // Only what lies right on the photo takes its colours from here; what has a surface of its own keeps the app's theme.
    val photoColors =
        if (backdrop.isBackdropDark == appIsDark) {
            MaterialTheme.colorScheme
        } else {
            rememberWorkspaceColorScheme(uiState.activeWorkspace?.color, backdrop.isBackdropDark)
        }
    HomeScreenContent(uiState, onEvent, modifier, isPreview, wallpaper, backdrop, photoColors)
}

@Composable
private fun HomeScreenContent(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier,
    isPreview: Boolean,
    wallpaper: String?,
    backdrop: HomeLook,
    photoColors: ColorScheme,
) {
    SkinTheme {
        val activeWorkspace = uiState.activeWorkspace
        val settings = uiState.settings
        val hasWallpaper = wallpaper != null
        val hasStats = settings.isHomePrivacyCardEnabled && uiState.blockedAdsCount + uiState.blockedTrackersCount > 0
        val tip = rememberDueFeatureTip(uiState)
        val stage =
            homeStage(
                showTutorial = !settings.isTutorialCompleted && settings.hints.isShown(Hint.TUTORIAL_CARD),
                showDownload = uiState.homeDownload() != null,
                showUpdate = uiState.isUpdateCardDue(),
                showFeedback = uiState.isFeedbackCardVisible && settings.hints.isShown(Hint.FEEDBACK_CARD),
                showTip = tip != null,
                hasBlockerStats = hasStats,
                hasWallpaper = hasWallpaper,
            )
        val frequentSites = FrequentSites.visibleRow(uiState.frequentSites, uiState.favorites.map { it.url })
        val isNewcomer = frequentSites.isEmpty() && uiState.favorites.isEmpty()
        val dockAtTop = settings.dockLayout.isDockAtTop
        val skin = currentSkin()
        val ink = skin?.headInk ?: if (hasWallpaper) photoColors.onSurface else MaterialTheme.colorScheme.onPrimaryContainer
        val sheetState = rememberHomeSheetState(uiState.activeTabId to uiState.activeWorkspaceId)
        val density = LocalDensity.current
        val dockRoom =
            when {
                dockAtTop -> 16.dp
                settings.isDockSwipeHintDue() -> DockTopAboveNavBar + density.dockSwipeHintRoom()
                else -> DockTopAboveNavBar + 14.dp
            }
        val bars = homeBars()
        val bottomRoom = bars.bottom + dockRoom

        val title = activeWorkspace?.let { workspaceDisplayName(it) } ?: stringResource(R.string.home_greeting)
        val frequent: @Composable (Modifier) -> Unit = { placed ->
            FrequentSitesStrip(
                domains = frequentSites,
                onSelectUrl = { url -> onEvent(BrowserUiEvent.LoadUrl(url)) },
                onPin = { domain -> onEvent(PinFrequentSite(domain)) },
                onRemove = { domain -> onEvent(RemoveFrequentSite(domain)) },
                modifier = placed,
            )
        }
        val head: @Composable (statusBar: Dp) -> Unit = { statusBar ->
            SkinHeadWindow(skin, statusBar) { topInset ->
            HomeHead(
                title = title,
                line =
                    when {
                        stage == HomeStage.BLOCKER -> HomeHeadLine.BLOCKED
                        hasStats -> HomeHeadLine.STATS
                        isNewcomer && settings.isHomeSearchFieldEnabled && settings.hints.isShown(Hint.HOME_SEARCH) -> HomeHeadLine.SEARCH_HINT
                        else -> null
                    },
                blockedAds = uiState.blockedAdsCount,
                blockedTrackers = uiState.blockedTrackersCount,
                ink = ink,
                onTitleClick = { onEvent(BrowserUiEvent.OpenWorkspacesOverview) },
                modifier = Modifier.padding(top = topInset + if (dockAtTop) DockTopAboveNavBar + 40.dp else 12.dp),
            )
            }
        }
        if (stage == HomeStage.TIP && tip != null && !isPreview && uiState.isHomeContentVisible) NoteFeatureTipShown(tip, onEvent)
        val stageContent: @Composable () -> Unit = { HomeStageContent(stage, tip, uiState, onEvent) }
        val lower: @Composable () -> Unit = {
            Column(modifier = Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (settings.isHomeSearchFieldEnabled) {
                    val openSearch = { onEvent(BrowserUiEvent.OpenSearch(prefilledUrl = null, openInNewTab = false)) }
                    SkinFieldBox(skin, Modifier.fillMaxWidth().padding(horizontal = ScreenGutter), openSearch) { fill ->
                        HomeSearchField(
                            engineName = settings.searchEngine.displayName,
                            onClick = openSearch,
                            containerColor = fill ?: MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                frequent(Modifier)
            }
        }
        val canBookmark = uiState.currentUrl.isNotEmpty() && !uiState.currentUrl.startsWith("about:")
        val favoriteActions =
            HomeFavoriteActions(
                onSelect = { url -> onEvent(BrowserUiEvent.LoadUrl(url)) },
                onDelete = { id -> onEvent(BrowserUiEvent.RemoveFavorite(id)) },
                onMoveToWorkspace = { id, workspaceId -> onEvent(BrowserUiEvent.MoveFavoriteToWorkspace(id, workspaceId)) },
                onAdd = { onEvent(BrowserUiEvent.ShowAddFavoritePrompt) },
                onBookmarkCurrent = if (canBookmark) ({ onEvent(BrowserUiEvent.AddCurrentTabToFavorites) }) else null,
            )
        val look = skin?.gen
        if (look != null) {
            val content =
                ThemedHomeContent(
                    title = title,
                    stats = if (hasStats) stringResource(R.string.home_stats_line, formatStatCount(uiState.blockedAdsCount), formatStatCount(uiState.blockedTrackersCount)) else null,
                    searchHint = if (settings.isHomeSearchFieldEnabled) stringResource(R.string.search_with_engine, settings.searchEngine.displayName) else null,
                    favorites = uiState.favorites,
                    workspaces = uiState.workspaces,
                    activeWorkspaceId = uiState.activeWorkspaceId,
                    // The heading already carries what the blocker has done.
                    event = if (stage == HomeStage.NONE || stage == HomeStage.BLOCKER) null else ({ HomeStageContent(stage, tip, uiState, onEvent, gutter = 0.dp) }),
                    frequentSites = if (frequentSites.isEmpty()) null else frequent,
                )
            ThemedHome(
                look, content, favoriteActions,
                onTitleClick = { onEvent(BrowserUiEvent.OpenWorkspacesOverview) },
                onSearch = { onEvent(BrowserUiEvent.OpenSearch(prefilledUrl = null, openInNewTab = false)) },
                bars = bars,
                topRoom = if (dockAtTop) DockTopAboveNavBar + 12.dp else 12.dp,
                bottomRoom = bottomRoom,
                isPreview = isPreview,
                modifier = modifier,
            )
            return@SkinTheme
        }
        val sheet: @Composable (HomeSheetState?) -> Unit = { pull ->
            HomeFavoritesSheet(
                favorites = uiState.favorites,
                actions = favoriteActions,
                workspaces = uiState.workspaces,
                activeWorkspaceId = uiState.activeWorkspaceId,
                pull = pull,
                bottomRoom = bottomRoom,
            )
        }

        val themeToggle: @Composable (Modifier) -> Unit = { placed ->
            CompositionLocalProvider(LocalIsDarkTheme provides backdrop.isBackdropDark) {
                FestiveThemeToggle(onEvent = onEvent, modifier = placed.padding(top = if (dockAtTop) DockTopAboveNavBar else 4.dp, end = 4.dp))
            }
        }

        // Back lowers the raised sheet first, but the raised dock over it goes before that.
        BackHandler(enabled = !isPreview && sheetState.isExpanded && uiState.isHomeContentVisible && !uiState.isMenuExpanded) {
            sheetState.moveTo(false)
        }

        val sceneColor =
            when {
                skin != null -> MaterialTheme.colorScheme.background
                hasWallpaper -> photoColors.surface
                else -> MaterialTheme.colorScheme.primaryContainer
            }
        BoxWithConstraints(modifier = modifier.fillMaxSize().background(sceneColor)) {
            if (skin != null) SkinScene(skin, animate = !isPreview) else if (wallpaper != null) HomeWallpaper(wallpaper, backdrop.veil)
            CompositionLocalProvider(LocalIsDarkTheme provides backdrop.isBackdropDark) { FestiveHomeSnow(isPreview = isPreview) }

            val isScene = maxHeight >= SceneMinHeight + SceneMinHeightPerFontScale * density.fontScale
            // The photo and the snow run to the screen's edges; what is read or tapped keeps clear of the bars there.
            Box(Modifier.fillMaxSize().absolutePadding(left = bars.left, right = bars.right)) {
                if (isScene) {
                    val hasGrid = uiState.favorites.isNotEmpty() || canBookmark
                    val heights =
                        if (hasGrid) density.homeSheetHeights(homeTileCount(uiState.favorites.size, canBookmark), bottomRoom) else null
                    HomeSceneLayout(
                        state = sheetState,
                        heights = heights,
                        head = { head(bars.top) },
                        stage = stageContent,
                        lower = lower,
                        sheet = { sheet(sheetState.takeIf { heights?.isDraggable == true }) },
                        modifier = Modifier.fillMaxSize(),
                    )
                    themeToggle(Modifier.align(Alignment.TopEnd).padding(top = bars.top))
                } else {
                    // A landscape phone or a small window: no room for a scene, so the same blocks simply scroll.
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                // Outside the scroll: what scrolls up is cut at the status bar instead of running under it.
                                .padding(top = bars.top)
                                // A miniature does not scroll: measured without a height limit, it crops the bottom instead of squeezing.
                                .then(if (isPreview) Modifier.wrapContentHeight(Alignment.Top, unbounded = true) else Modifier.verticalScroll(rememberScrollState())),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // The theme button goes with the head: fixed in the corner, it would lie over what scrolls under it.
                        Box(Modifier.fillMaxWidth()) {
                            head(0.dp)
                            themeToggle(Modifier.align(Alignment.TopEnd))
                        }
                        stageContent()
                        lower()
                        sheet(null)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeStageContent(stage: HomeStage, tip: FeatureTip?, uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit, gutter: Dp = ScreenGutter) {
    val cardModifier = Modifier.fillMaxWidth().padding(horizontal = gutter)
    HomeStageSwitcher(stage = stage, modifier = Modifier.fillMaxWidth()) { shown, turn ->
        when (shown) {
            HomeStage.TUTORIAL ->
                TutorialCard(
                    onStartClick = { onEvent(HomeUiEvent.OpenTutorial) },
                    onDismissClick = { onEvent(HomeUiEvent.DismissTutorialCard) },
                    turn = turn,
                    modifier = cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 1),
                )
            HomeStage.DOWNLOAD ->
                DownloadDoneCard(uiState.homeDownload(), onEvent, turn, cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 4))
            HomeStage.UPDATE ->
                AppUpdatedCard(
                    version = uiState.installedVersion?.name.orEmpty(),
                    onEvent = onEvent,
                    turn = turn,
                    modifier = cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 5),
                )
            HomeStage.FEEDBACK ->
                FeedbackPromptCard(
                    onRateClick = { onEvent(BrowserUiEvent.OpenFeedbackSheet) },
                    onSnoozeClick = { onEvent(BrowserUiEvent.SnoozeFeedbackPrompt()) },
                    onDismissClick = { onEvent(BrowserUiEvent.DismissFeedbackPrompt) },
                    turn = turn,
                    modifier = cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 3),
                )
            HomeStage.TIP -> FeatureTipCard(tip, uiState, onEvent, turn, cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 2))
            HomeStage.BLOCKER -> HomeBlockerStage(uiState.blockedAdsCount, uiState.blockedTrackersCount, cardModifier, turn)
            HomeStage.NONE -> Unit
        }
    }
}
