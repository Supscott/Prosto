package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.ui.overlays.CleanVideoPlayerOverlay
import com.jestk.browser.ui.overlays.LocalSearchOpenOrigin
import com.jestk.browser.ui.overlays.SearchOverlay
import com.jestk.browser.ui.overlays.TabOverviewGrid
import com.jestk.browser.ui.overlays.WorkspaceSwitcherState
import com.jestk.browser.ui.overlays.WorkspacesOverviewScreen
import com.jestk.browser.ui.screens.DownloadsScreen
import com.jestk.browser.ui.screens.SettingsScreen
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.YouTubeUrlHelper

@Composable
internal fun AppOverlays(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    workspaceSwitcher: WorkspaceSwitcherState,
    prepareWorkspaces: () -> Boolean = { false },
) {
    // Overlays with smooth animated transitions
    val searchShown = uiState.activeOverlay == OverlayType.SEARCH
    val searchOrigin = LocalSearchOpenOrigin.current
    // Decided once per open. A tap on the Home field leaves a fresh origin: the field itself flies into
    // the overlay's pill, so the overlay only fades in (slowly: Home stays in view while the field turns
    // into the pill) and does not slide under it.
    val searchFromHomeField = remember(searchShown) { searchShown && searchOrigin?.fresh() != null }
    AnimatedVisibility(
        visible = searchShown,
        enter =
            if (searchFromHomeField) {
                fadeIn(tween(280, easing = FastOutSlowInEasing))
            } else {
                fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(250, easing = FastOutSlowInEasing)) { it / 3 }
            },
        exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 3 },
    ) {
        SearchOverlay(
            uiState = uiState,
            onEvent = onEvent,
        )
    }

    AnimatedVisibility(
        visible = uiState.activeOverlay == OverlayType.TAB_GRID,
        enter =
            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(250, easing = FastOutSlowInEasing)) { it / 4 },
        exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 4 },
    ) {
        TabOverviewGrid(
            uiState = uiState,
            onEvent = onEvent,
        )
    }

    // Enter is driven by the switcher progress (the live app shrinks into the carousel);
    // the short exit fade only hides the hand-off after a workspace switch.
    AnimatedVisibility(
        visible = uiState.isWorkspacesOverviewVisible || prepareWorkspaces(),
        enter = EnterTransition.None,
        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)),
    ) {
        WorkspacesOverviewScreen(
            uiState = uiState,
            onEvent = onEvent,
            switcher = workspaceSwitcher,
            isShown = uiState.isWorkspacesOverviewVisible,
            modifier = Modifier.fillMaxSize(),
        )
    }

    // Dedicated full screens with smooth animated transitions
    AnimatedVisibility(
        visible = uiState.isSettingsVisible,
        enter =
            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(250, easing = FastOutSlowInEasing)) { it / 4 },
        exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 4 },
    ) {
        SettingsScreen(
            uiState = uiState,
            onEvent = onEvent,
            modifier = Modifier.fillMaxSize(),
        )
    }

    AnimatedVisibility(
        visible = uiState.isDownloadsVisible,
        enter =
            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(250, easing = FastOutSlowInEasing)) { it / 4 },
        exit =
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 4 },
    ) {
        DownloadsScreen(
            uiState = uiState,
            onEvent = onEvent,
            modifier = Modifier.fillMaxSize(),
        )
    }

    val cleanVideoId = uiState.cleanPlayerVideoId
    if (cleanVideoId != null) {
        CleanVideoPlayerOverlay(
            videoId = cleanVideoId,
            originalUrl = uiState.cleanPlayerOriginalUrl ?: YouTubeUrlHelper.buildOriginalWatchUrl(cleanVideoId),
            startSeconds = uiState.cleanPlayerStartSeconds,
            onClose = { onEvent(BrowserUiEvent.CloseCleanPlayer) },
            onOpenOnWeb = { url -> onEvent(BrowserUiEvent.OpenCleanPlayerOnWeb(url)) },
            modifier = Modifier.fillMaxSize(),
            keepPlayingInBackground = uiState.settings.isBackgroundPlaybackEnabled,
            profileName = profileNameFor(uiState.activeTab, uiState.workspaces, uiState.activeWorkspaceId),
        )
    }
}
