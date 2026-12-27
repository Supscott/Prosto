package com.jestk.browser.ui.app

import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.YouTubeUrlHelper

@Composable
internal fun AppOverlays(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    workspaceSwitcher: WorkspaceSwitcherState,
    onCleanPlayerChanged: (WebView?) -> Unit = {},
    prepareWorkspaces: () -> Boolean = { false },
) {
    // Overlays with smooth animated transitions
    val searchShown = uiState.activeOverlay == OverlayType.SEARCH
    val searchOrigin = LocalSearchOpenOrigin.current
    // Decided once per open. A tap on the Home field leaves a fresh origin: the field itself flies into
    // the overlay's pill, so the overlay fades in by itself (slowly: Home stays in view while the field turns
    // into the pill) and does not slide under it.
    val searchFromHomeField = remember(searchShown) { searchShown && searchOrigin?.fresh() != null }
    val searchExpected = searchOrigin?.expected != null
    LaunchedEffect(searchExpected, searchShown) {
        if (searchShown) searchOrigin?.stopExpecting() else if (searchExpected) searchOrigin?.expire()
    }
    AnimatedVisibility(
        visible = searchShown || searchExpected,
        enter = if (searchFromHomeField || searchExpected) EnterTransition.None else Motion.screenEnter(part = 3),
        exit = Motion.screenExit(part = 3),
    ) {
        // Stays true while the overlay leaves: only one that has not been on screen yet is unseen.
        var wasShown by remember { mutableStateOf(searchShown) }
        if (searchShown) wasShown = true
        SearchOverlay(
            // Composed ahead of the tap, it has what OpenSearch will set on Home: no query and the short history.
            uiState = if (wasShown) uiState else uiState.copy(searchQuery = "", isSearchHistoryExpanded = false),
            onEvent = onEvent,
            isShown = wasShown,
        )
    }

    AnimatedVisibility(
        visible = uiState.activeOverlay == OverlayType.TAB_GRID,
        enter = Motion.screenEnter(),
        exit = Motion.screenExit(),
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
        exit = fadeOut(Motion.standard(Motion.SHORT4)),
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
        enter = Motion.screenEnter(),
        exit = Motion.screenExit(),
    ) {
        SettingsScreen(
            uiState = uiState,
            onEvent = onEvent,
            modifier = Modifier.fillMaxSize(),
            initialTarget = uiState.settingsTarget,
        )
    }

    AnimatedVisibility(
        visible = uiState.isDownloadsVisible,
        enter = Motion.screenEnter(),
        exit = Motion.screenExit(),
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
            onPlayerChanged = onCleanPlayerChanged,
            profileName = profileNameFor(uiState.activeTab, uiState.workspaces, uiState.activeWorkspaceId),
        )
    }
}
