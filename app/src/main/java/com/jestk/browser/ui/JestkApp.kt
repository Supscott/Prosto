package com.jestk.browser.ui

import com.jestk.browser.ui.theme.DockTheme
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.app.AppDialogs
import com.jestk.browser.ui.app.AppNotificationPills
import com.jestk.browser.ui.app.AppOverlays
import com.jestk.browser.ui.app.DockPromptHost
import com.jestk.browser.ui.app.hasDockPrompt
import com.jestk.browser.ui.app.NavigationCommandEffect
import com.jestk.browser.ui.app.WebViewPoolBindingEffects
import com.jestk.browser.ui.app.rememberSystemBarsEffects
import com.jestk.browser.ui.festive.LocalFestiveClock
import com.jestk.browser.ui.festive.LocalFestiveFade
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.festive.rememberFestiveClock
import com.jestk.browser.ui.festive.rememberFestiveFade
import com.jestk.browser.ui.festive.rememberFestiveState
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.overlays.FullscreenVideoLayer
import com.jestk.browser.ui.overlays.WORKSPACE_CARD_CORNER_RADIUS_DP
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.overlays.workspaceSwitcherLiveContent
import com.jestk.browser.ui.pip.FloatingVideoMiniPlayer
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.ui.views.CertificateErrorLayer
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.ui.navigation.onPagePress
import com.jestk.browser.ui.views.TabSwitchPageHost
import com.jestk.browser.ui.views.recordHomePage
import com.jestk.browser.ui.views.WebViewClientDeps
import com.jestk.browser.ui.views.WebViewContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JestkApp(
    viewModel: BrowserViewModel,
    webViewPool: WebViewPool,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = com.jestk.browser.ui.theme.isAppDarkTheme(uiState.settings.themeMode)
    val currentIsDark by androidx.compose.runtime.rememberUpdatedState(isDark)
    val clientDeps = remember(webViewPool, viewModel) {
        WebViewClientDeps(
            webViewPool = webViewPool,
            uiState = { viewModel.uiState.value },
            onEvent = viewModel::onEvent,
            isDark = { currentIsDark },
            shouldInterceptForCleanPlayer = viewModel::shouldInterceptForCleanPlayer,
            scope = coroutineScope,
        )
    }

    // Handle back button press hierarchy
    BackHandler {
        viewModel.onEvent(BrowserUiEvent.HandleBackPress)
    }

    WebViewPoolBindingEffects(uiState, webViewPool, viewModel, clientDeps)

    NavigationCommandEffect(viewModel, webViewPool)

    JestkBrowserTheme(
        themeMode = uiState.settings.themeMode,
        workspaceColor = uiState.activeWorkspace?.color,
    ) {
        val isDark = LocalIsDarkTheme.current
        LaunchedEffect(isDark) {
            webViewPool.updateThemeMode(isDark)
        }

        val showHomeScreen = uiState.isHomeContentVisible
        val (festiveState, festiveFade) =
            rememberFestiveFade(rememberFestiveState(uiState.settings.festiveThemeChoice, uiState.settings.isLoaded), uiState.settings.isLoaded)
        // The one festive clock of the app: dock snow, home snow and the garland all read it; it idles under Settings and Downloads.
        val festiveClock = rememberFestiveClock(festiveState, visible = !uiState.isSettingsVisible && !uiState.isDownloadsVisible)
        val homeLayer = rememberGraphicsLayer()

        val systemBarColors = rememberSystemBarsEffects(uiState, isDark)
        val animatedStatusBarBg = systemBarColors.statusBar
        val animatedBottomBarBg = systemBarColors.bottomBar

        val workspaceSwitcher = rememberWorkspaceSwitcherState()
        LaunchedEffect(uiState.isWorkspacesOverviewVisible) {
            // Any close path (switch, back, VM-driven) leaves the live app untransformed.
            if (!uiState.isWorkspacesOverviewVisible && !workspaceSwitcher.isDragging) {
                workspaceSwitcher.reset()
            }
        }
        val switcherCornerRadiusPx = with(LocalDensity.current) { WORKSPACE_CARD_CORNER_RADIUS_DP.dp.toPx() }
        val switcherShadowPx = with(LocalDensity.current) { 8.dp.toPx() }

        val handleUiEvent: (BrowserUiEvent) -> Unit = viewModel::onEvent
        // The dock goes back to the active tab when the user returns to the page.
        var pagePresses by remember { mutableIntStateOf(0) }

        val appBackgroundBrush =
            remember(animatedStatusBarBg, animatedBottomBarBg) {
                Brush.verticalGradient(
                    0.0f to animatedStatusBarBg,
                    0.5f to animatedStatusBarBg,
                    0.5f to animatedBottomBarBg,
                    1.0f to animatedBottomBarBg,
                )
            }

        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(appBackgroundBrush)
                    .onSizeChanged { workspaceSwitcher.rootSize = it },
        ) {
            // Workspace switcher backdrop: revealed around the live app as it shrinks into a card.
            if (uiState.isWorkspacesOverviewVisible) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = workspaceSwitcher.progress.value.coerceIn(0f, 1f) }
                            .background(MaterialTheme.colorScheme.surface),
                )
            }

            // Main Viewport: WebView Container and Home Screen (NO BLUR).
            // It is the active workspace card itself while the workspace switcher is open.
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onPagePress { pagePresses++ }
                        .workspaceSwitcherLiveContent(
                            state = workspaceSwitcher,
                            cornerRadiusPx = switcherCornerRadiusPx,
                            shadowElevationPx = switcherShadowPx,
                        )
                        // Paints the status bar strip inside the card when the app is shrunk.
                        .background(appBackgroundBrush),
            ) {
                uiState.activeTabId?.let { activeId ->
                    WebViewContainer(
                        tabId = activeId,
                        webViewPool = webViewPool,
                        uiState = uiState,
                        onEvent = viewModel::onEvent,
                        shouldInterceptForCleanPlayer = viewModel::shouldInterceptForCleanPlayer,
                        liveUiState = { viewModel.uiState.value },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (showHomeScreen) {
                    CompositionLocalProvider(LocalFestiveState provides festiveState, LocalFestiveClock provides festiveClock, LocalFestiveFade provides festiveFade) {
                        HomeScreen(
                            uiState = uiState,
                            onEvent = handleUiEvent,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .recordHomePage(homeLayer)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {},
                        )
                    }
                }

                CertificateErrorLayer(uiState, handleUiEvent)

                // Card animation of a tab switch, above both the WebView container and Home.
                TabSwitchPageHost(uiState, webViewPool, homeLayer, animatedStatusBarBg, animatedBottomBarBg)
            }

            // Outside dim scrim to close expanded menu or edit popup when tapping on webpage
            if (uiState.isMenuExpanded || uiState.isSearchEngineSwitcherEditExpanded) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (uiState.isMenuExpanded) viewModel.onEvent(BrowserUiEvent.SetMenuExpanded(false))
                                if (uiState.isSearchEngineSwitcherEditExpanded) viewModel.onEvent(BrowserUiEvent.SetSearchEngineSwitcherEditExpanded(false))
                            },
                )
            }

            // Unified Single-Tier Bottom Navigation Bar
            val isBottomBarVisible = uiState.isBottomBarVisible &&
                !uiState.isFullscreenCustomView &&
                !WindowInsets.isImeVisible &&
                !uiState.isSettingsVisible &&
                !uiState.isDownloadsVisible

            val bottomBarSlideOffset by animateDpAsState(
                targetValue = if (isBottomBarVisible) 0.dp else 120.dp,
                animationSpec = tween(durationMillis = if (isBottomBarVisible) 260 else 220, easing = FastOutSlowInEasing),
                label = "BottomBarSlide",
            )
            val bottomBarAlpha by animateFloatAsState(
                targetValue = if (isBottomBarVisible) 1f else 0f,
                animationSpec = tween(durationMillis = if (isBottomBarVisible) 220 else 180, easing = FastOutSlowInEasing),
                label = "BottomBarAlpha",
            )
            val effectiveBottomBarSlide = if (uiState.isFullscreenCustomView) 120.dp else bottomBarSlideOffset
            val effectiveBottomBarAlpha = if (uiState.isFullscreenCustomView) 0f else bottomBarAlpha

            if (effectiveBottomBarAlpha > 0f) {
                // An incognito tab gets the dark violet dock whatever the app theme is.
                DockTheme(isIncognito = uiState.activeTab?.isIncognito == true) {
                    CompositionLocalProvider(LocalFestiveState provides festiveState, LocalFestiveClock provides festiveClock, LocalFestiveFade provides festiveFade) {
                        UnifiedBottomBar(
                            uiState = uiState,
                            onEvent = handleUiEvent,
                            workspaceSwitcher = workspaceSwitcher,
                            pagePressCount = { pagePresses },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .graphicsLayer {
                                    translationY = effectiveBottomBarSlide.toPx()
                                    // The dock fades out quickly while the screen shrinks into the carousel.
                                    val switcherFade = (1f - workspaceSwitcher.progress.value * 3f).coerceIn(0f, 1f)
                                    alpha = effectiveBottomBarAlpha * switcherFade
                                },
                        )
                    }
                }
            }

            // The Home miniatures of the tab grid and the workspace switcher follow the festive theme too.
            CompositionLocalProvider(LocalFestiveState provides festiveState, LocalFestiveClock provides festiveClock, LocalFestiveFade provides festiveFade) {
                AppOverlays(uiState, handleUiEvent, workspaceSwitcher)
            }

            if (!hasDockPrompt(uiState)) {
                AppNotificationPills(uiState, handleUiEvent, isBottomBarVisible)
            }

            AppDialogs(uiState, handleUiEvent, isDark, webViewPool)

            DockPromptHost(uiState, handleUiEvent)

            // Fullscreen Custom View (HTML5 Video Fullscreen)
            val customView = uiState.fullscreenCustomView
            FullscreenVideoLayer(
                customView = customView,
                isFullscreen = uiState.isFullscreenCustomView,
                onExitFullscreen = { viewModel.onEvent(BrowserUiEvent.ExitFullscreen) },
            )

            // In-app Floating Draggable Video Mini-Player (when video plays in background)
            if (uiState.isVideoPlaying && customView != null && !uiState.isFullscreenCustomView) {
                FloatingVideoMiniPlayer(
                    customView = customView,
                    onClose = {
                        viewModel.onEvent(BrowserUiEvent.SetVideoPlaying(false))
                        viewModel.onEvent(BrowserUiEvent.SetFullscreenCustomView(null, false))
                    },
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}
