package com.jestk.browser.ui.views

import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.ui.components.DockTopAboveNavBar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.festive.FestiveHomeSnow
import com.jestk.browser.ui.festive.FestiveThemeToggle
import com.jestk.browser.ui.festive.festiveSnowCap
import com.jestk.browser.domain.model.WallpaperTone
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.rememberWorkspaceColorScheme
import com.jestk.browser.ui.theme.workspaceAccentColor
import com.jestk.browser.ui.viewmodel.AssignHomeWallpaper
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.PinFrequentSite
import com.jestk.browser.ui.viewmodel.RemoveFrequentSite

private val ScreenGutter = 16.dp
private val CardGap = 12.dp
private val SectionGap = 24.dp
private val CardCap = 7.dp

/**
 * Home Screen: deliberately quiet. A fresh install shows the workspace title, one tutorial card
 * and the (empty) favorites row; everything else appears only once there is something to show.
 * Search lives in the dock; Home carries only a field that opens it (a setting turns it off).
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
    // A decided photo sets the colours of Home itself; incognito keeps its own violet.
    val tone = if (wallpaper == null || uiState.activeTab?.isIncognito == true) WallpaperTone.UNKNOWN else WallpaperTone.of(wallpaper)
    val (isDark, veil) = homeLook(tone, appIsDark)
    if (isDark == appIsDark) {
        HomeScreenContent(uiState, onEvent, modifier, isPreview, wallpaper, veil)
    } else {
        val scheme = rememberWorkspaceColorScheme(uiState.activeWorkspace?.color, isDark)
        CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
            MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography) {
                HomeScreenContent(uiState, onEvent, modifier, isPreview, wallpaper, veil)
            }
        }
    }
}

@Composable
private fun HomeScreenContent(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier,
    isPreview: Boolean,
    wallpaper: String?,
    veil: Float,
) {
    val scrollState = rememberScrollState()
    val activeWorkspace = uiState.activeWorkspace
    val settings = uiState.settings
    val showTutorialCard = !settings.isTutorialCompleted && settings.hints.isShown(Hint.TUTORIAL_CARD)
    // The rating prompt waits while the tour card is up so a fresh Home stays calm.
    val showFeedbackCard =
        !showTutorialCard && uiState.isFeedbackCardVisible && settings.hints.isShown(Hint.FEEDBACK_CARD)
    val showPrivacyCard =
        settings.isHomePrivacyCardEnabled && uiState.blockedAdsCount + uiState.blockedTrackersCount > 0
    val cardModifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter)

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        if (wallpaper != null) HomeWallpaper(wallpaper, veil)
        FestiveHomeSnow(isPreview = isPreview)

        // Scrolling foreground content
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    // A miniature does not scroll: measured without a height limit, it crops the bottom instead of squeezing.
                    .then(if (isPreview) Modifier.wrapContentHeight(Alignment.Top, unbounded = true) else Modifier.verticalScroll(scrollState))
                    // Room for the dock and the swipe hint next to it, on whichever edge the dock is.
                    .padding(
                        top = if (settings.dockLayout.isDockAtTop) DockTopAboveNavBar + 40.dp else 16.dp,
                        bottom = if (settings.dockLayout.isDockAtTop) 24.dp else DockTopAboveNavBar + 64.dp,
                    ),
        ) {
            val workspaceTitle = activeWorkspace?.let { workspaceDisplayName(it) } ?: stringResource(R.string.home_greeting)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .testTag("workspace_title")
                        .clickable(
                            onClickLabel = stringResource(R.string.a11y_open_workspaces),
                            onClick = { onEvent(BrowserUiEvent.OpenWorkspacesOverview) },
                        )
                        .padding(horizontal = ScreenGutter + 4.dp, vertical = 6.dp),
            ) {
                Text(
                    text = workspaceTitle,
                    style =
                        LocalProstoTypography.current.headlineXl.copy(
                            fontSize = 44.sp,
                            lineHeight = 52.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = activeWorkspace?.let { workspaceAccentColor(it.color) } ?: MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (showTutorialCard) {
                TutorialCard(
                    onStartClick = { onEvent(HomeUiEvent.OpenTutorial) },
                    onDismissClick = { onEvent(HomeUiEvent.DismissTutorialCard) },
                    modifier = cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 1),
                )
                Spacer(modifier = Modifier.height(CardGap))
            }

            if (showPrivacyCard) {
                PrivacyProtectionCard(
                    blockedAdsCount = uiState.blockedAdsCount,
                    blockedTrackersCount = uiState.blockedTrackersCount,
                    modifier = cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 2),
                )
                Spacer(modifier = Modifier.height(CardGap))
            }

            Spacer(modifier = Modifier.height(CardGap))

            FavoritesSection(
                favorites = uiState.favorites,
                isExpanded = uiState.isFavoritesExpanded,
                canBookmarkCurrent = uiState.currentUrl.isNotEmpty() && !uiState.currentUrl.startsWith("about:"),
                workspaces = uiState.workspaces,
                activeWorkspaceId = uiState.activeWorkspaceId,
                onSelectUrl = { url -> onEvent(BrowserUiEvent.LoadUrl(url)) },
                onDeleteFavorite = { id -> onEvent(BrowserUiEvent.RemoveFavorite(id)) },
                onMoveFavoriteToWorkspace = { favId, targetWsId ->
                    onEvent(BrowserUiEvent.MoveFavoriteToWorkspace(favId, targetWsId))
                },
                onBookmarkCurrent = { onEvent(BrowserUiEvent.AddCurrentTabToFavorites) },
                onToggleExpand = { onEvent(BrowserUiEvent.ToggleFavoritesExpanded) },
                onAddClick = { onEvent(BrowserUiEvent.ShowAddFavoritePrompt) },
                modifier = cardModifier,
            )

            val frequentSites = FrequentSites.visibleRow(uiState.frequentSites, uiState.favorites.map { it.url })
            if (frequentSites.isNotEmpty()) {
                Spacer(modifier = Modifier.height(SectionGap))
                FrequentSitesSection(
                    domains = frequentSites,
                    onSelectUrl = { url -> onEvent(BrowserUiEvent.LoadUrl(url)) },
                    onPin = { domain -> onEvent(PinFrequentSite(domain)) },
                    onRemove = { domain -> onEvent(RemoveFrequentSite(domain)) },
                    modifier = cardModifier,
                )
            }

            if (settings.isHomeSearchFieldEnabled) {
                Spacer(modifier = Modifier.height(SectionGap))
                // The first visited site or favorite puts the newcomer past this line.
                if (frequentSites.isEmpty() && uiState.favorites.isEmpty() && settings.hints.isShown(Hint.HOME_SEARCH)) {
                    Text(
                        text = stringResource(R.string.home_search_hint),
                        style = LocalProstoTypography.current.bodyMd,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = cardModifier.padding(horizontal = 4.dp).padding(bottom = 8.dp).testTag("home_search_hint"),
                    )
                }
                HomeSearchField(
                    engineName = settings.searchEngine.displayName,
                    onClick = { onEvent(BrowserUiEvent.OpenSearch(prefilledUrl = null, openInNewTab = false)) },
                    modifier = cardModifier,
                )
            }

            if (showFeedbackCard) {
                Spacer(modifier = Modifier.height(SectionGap))
                FeedbackPromptCard(
                    onRateClick = { onEvent(BrowserUiEvent.OpenFeedbackSheet) },
                    onSnoozeClick = { onEvent(BrowserUiEvent.SnoozeFeedbackPrompt()) },
                    onDismissClick = { onEvent(BrowserUiEvent.DismissFeedbackPrompt) },
                    modifier = cardModifier.festiveSnowCap(HomeCardCorner, CardCap, seed = 3),
                )
            }
        }

        FestiveThemeToggle(
            onEvent = onEvent,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = if (settings.dockLayout.isDockAtTop) DockTopAboveNavBar else 4.dp, end = 4.dp),
        )
    }
}
