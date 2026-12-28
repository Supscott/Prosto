package com.jestk.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.engine.SnapshotEngine
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.app.SimpleWindowLayer
import com.jestk.browser.ui.app.backKeyToHandlers
import com.jestk.browser.ui.app.CardBackdrop
import com.jestk.browser.ui.app.backdropBarsLight
import com.jestk.browser.ui.app.dockCardAccent
import com.jestk.browser.ui.app.rememberDockPageCard
import com.jestk.browser.ui.app.pillLiftPx
import com.jestk.browser.ui.app.AppDialogs
import com.jestk.browser.ui.app.AppNotificationPills
import com.jestk.browser.ui.app.AppOverlays
import com.jestk.browser.ui.overlays.LocalSearchOpenOrigin
import com.jestk.browser.ui.overlays.SearchOpenOrigin
import com.jestk.browser.ui.app.DockHost
import com.jestk.browser.ui.app.FindInPageHost
import com.jestk.browser.ui.builder.BuilderHost
import com.jestk.browser.ui.app.drawnChrome
import com.jestk.browser.ui.components.LocalDockBottomChrome
import com.jestk.browser.ui.app.DockPromptHost
import com.jestk.browser.ui.app.isDockShown
import com.jestk.browser.ui.app.hasDockPrompt
import com.jestk.browser.ui.app.NavigationCommandEffect
import com.jestk.browser.ui.app.PageStripsBackground
import com.jestk.browser.ui.app.WebViewPoolBindingEffects
import com.jestk.browser.ui.app.rememberSystemBarsEffects
import com.jestk.browser.ui.festive.LocalFestiveClock
import com.jestk.browser.ui.skin.ActiveSkin
import com.jestk.browser.ui.themes.ThemeStudioHost
import com.jestk.browser.ui.festive.LocalFestiveFade
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.festive.rememberFestiveClock
import com.jestk.browser.ui.festive.rememberFestiveFade
import com.jestk.browser.ui.festive.rememberFestiveState
import com.jestk.browser.ui.overlays.FullscreenVideoLayer
import com.jestk.browser.ui.overlays.WORKSPACE_CARD_CORNER_RADIUS_DP
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.overlays.workspaceSwitcherLiveContent
import com.jestk.browser.ui.pip.FloatingVideoMiniPlayer
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.ui.viewmodel.captureUncoveredThumbnail
import com.jestk.browser.ui.views.CertificateErrorLayer
import com.jestk.browser.ui.views.PageCrashLayer
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.ui.views.KeepHomeIconsReady
import com.jestk.browser.ui.views.KeepHomeWallpapersReady
import com.jestk.browser.ui.navigation.onPagePress
import com.jestk.browser.ui.navigation.rememberDockSheetState
import com.jestk.browser.ui.views.TabSwitchPageHost
import com.jestk.browser.ui.views.TabSwitchPageTransitionState
import com.jestk.browser.ui.views.tabSwitchEnterLayer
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

    KeepHomeWallpapersReady(uiState)
    KeepHomeIconsReady(uiState)

    JestkBrowserTheme(
        themeMode = uiState.settings.themeMode,
        workspaceColor = uiState.activeWorkspace?.color,
    ) {
        val isDark = LocalIsDarkTheme.current
        LaunchedEffect(isDark) {
            webViewPool.updateThemeMode(isDark)
        }

        val showHomeScreen = uiState.isHomeDrawn
        val (festiveState, festiveFade) =
            rememberFestiveFade(rememberFestiveState(uiState.settings.festiveThemeChoice, uiState.settings.isLoaded), uiState.settings.isLoaded)
        // The one festive clock of the app: dock snow, home snow and the garland all read it; it idles under Settings and Downloads.
        val festiveClock = rememberFestiveClock(festiveState, visible = !uiState.isSettingsVisible && !uiState.isDownloadsVisible)
        val homeLayer = rememberGraphicsLayer()
        val tabSwitch = remember { TabSwitchPageTransitionState() }

        val dockSheet = rememberDockSheetState()
        val barColors =
            rememberSystemBarsEffects(
                uiState,
                isDark,
                isHomeHeld = { tabSwitch.heldHomeTabId != null },
                backdropBarsLight = backdropBarsLight(uiState, dockSheet, isDark),
            )

        val workspaceSwitcher = rememberWorkspaceSwitcherState()
        LaunchedEffect(uiState.isWorkspacesOverviewVisible) {
            // Any close path (switch, back, VM-driven) leaves the live app untransformed.
            if (!uiState.isWorkspacesOverviewVisible) {
                workspaceSwitcher.reset()
            }
        }
        val dockCard = rememberDockPageCard(uiState, dockSheet, workspaceSwitcher)
        val cardAccent = dockCardAccent(uiState)
        val switcherCornerRadiusPx = with(LocalDensity.current) { WORKSPACE_CARD_CORNER_RADIUS_DP.dp.toPx() }
        val switcherShadowPx = with(LocalDensity.current) { 8.dp.toPx() }

        val handleUiEvent: (BrowserUiEvent) -> Unit =
            remember(viewModel, dockCard) {
                { event ->
                    // Read before the dock settles back: the switcher carries its card on.
                    if (event is BrowserUiEvent.OpenWorkspacesOverview) workspaceSwitcher.takeOver(dockCard())
                    viewModel.onEvent(event)
                }
            }
        // The dock goes back to the active tab when the user returns to the page.
        var pagePresses by remember { mutableIntStateOf(0) }

        // Prompt cards stand above whatever the layout puts at the bottom.
        val searchOpenOrigin = remember { SearchOpenOrigin() }
        CompositionLocalProvider(LocalDockBottomChrome provides uiState.drawnChrome().bottom, LocalSearchOpenOrigin provides searchOpenOrigin) {
            Box(
                modifier =
                    modifier
                        .fillMaxSize()
                        .backKeyToHandlers()
                        .onSizeChanged { workspaceSwitcher.rootSize = it },
            ) {
                PageStripsBackground(uiState, barColors)

                CardBackdrop(uiState, dockSheet, workspaceSwitcher)

                // Main Viewport: WebView Container and Home Screen (NO BLUR).
                // It is the card itself while the dock is raised or the workspace switcher is open.
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .onPagePress { pagePresses++ }
                            .workspaceSwitcherLiveContent(
                                state = workspaceSwitcher,
                                cornerRadiusPx = switcherCornerRadiusPx,
                                shadowElevationPx = switcherShadowPx,
                                ringColor = cardAccent,
                                dockCard = dockCard,
                            ),
                ) {
                    // Painted again inside the card: the strips shrink with the app.
                    PageStripsBackground(uiState, barColors)

                    uiState.activeTabId?.let { activeId ->
                        WebViewContainer(
                            tabId = activeId,
                            webViewPool = webViewPool,
                            uiState = uiState,
                            onEvent = viewModel::onEvent,
                            shouldInterceptForCleanPlayer = viewModel::shouldInterceptForCleanPlayer,
                            liveUiState = { viewModel.uiState.value },
                            onSnapshotShown = tabSwitch::releaseHeldHome,
                            modifier = Modifier.fillMaxSize().tabSwitchEnterLayer(tabSwitch),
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
                                        .tabSwitchEnterLayer(tabSwitch)
                                        .recordHomePage(homeLayer)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {},
                            )
                        }
                    }

                    CertificateErrorLayer(uiState, handleUiEvent)
                    PageCrashLayer(uiState, handleUiEvent)

                    // Card animation of a tab switch, above both the WebView container and Home.
                    TabSwitchPageHost(tabSwitch, uiState, webViewPool, homeLayer, barColors, isPageCarded = dockSheet.isRaised)
                }

                // Closes the expanded menu or edit popup on a tap outside the dock. The edit popup also dims the page.
                if (uiState.isMenuExpanded || uiState.isSearchEngineSwitcherEditExpanded) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    if (uiState.isSearchEngineSwitcherEditExpanded) drawRect(Color.Black, alpha = 0.25f)
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (uiState.isMenuExpanded) viewModel.onEvent(BrowserUiEvent.SetMenuExpanded(false))
                                    if (uiState.isSearchEngineSwitcherEditExpanded) viewModel.onEvent(BrowserUiEvent.SetSearchEngineSwitcherEditExpanded(false))
                                },
                    )
                }

                val isDockShown = uiState.isDockShown()
                CompositionLocalProvider(LocalFestiveState provides festiveState, LocalFestiveClock provides festiveClock, LocalFestiveFade provides festiveFade) {
                    DockHost(
                        uiState = uiState,
                        onEvent = handleUiEvent,
                        isShown = isDockShown,
                        workspaceSwitcher = workspaceSwitcher,
                        pagePressCount = { pagePresses },
                        sheet = dockSheet,
                        onRaisedChange = { isRaised ->
                            if (isRaised) captureUncoveredThumbnail(viewModel.uiState.value, webViewPool, viewModel::onEvent) else SnapshotEngine.forgetUncovered()
                        },
                    )
                }

                SimpleWindowLayer(uiState, handleUiEvent)

                // The Home miniatures of the tab grid and the workspace switcher follow the festive theme too.
                CompositionLocalProvider(LocalFestiveState provides festiveState, LocalFestiveClock provides festiveClock, LocalFestiveFade provides festiveFade) {
                    AppOverlays(uiState, handleUiEvent, workspaceSwitcher, { webViewPool.cleanPlayer.value = it }) { dockSheet.expectsWorkspaces }
                }

                FindInPageHost(uiState, handleUiEvent, webViewPool, Modifier.align(Alignment.BottomCenter))

                BuilderHost(uiState, handleUiEvent, webViewPool)

                // Over the blank surface of a window that is opening, a pill would be the browser showing through.
                if (!hasDockPrompt(uiState) && !uiState.isSimpleWindowCoverShown) {
                    val pillDensity = LocalDensity.current
                    AppNotificationPills(uiState, handleUiEvent, isDockShown) {
                        if (uiState.settings.dockLayout.isDockAtTop) {
                            0f
                        } else {
                            pillDensity.pillLiftPx(dockSheet, uiState.settings.dockOptions.showPreviews)
                        }
                    }
                }

                AppDialogs(uiState, handleUiEvent, webViewPool)

                DockPromptHost(uiState, handleUiEvent)

                ActiveSkin.picker?.invoke()
                ThemeStudioHost(uiState.favorites) { handleUiEvent(BrowserUiEvent.DismissOverlay) }

                // Fullscreen Custom View (HTML5 Video Fullscreen)
                val customView = uiState.fullscreenCustomView
                FullscreenVideoLayer(
                    customView = customView,
                    isFullscreen = uiState.isFullscreenCustomView,
                    onExitFullscreen = { viewModel.onEvent(BrowserUiEvent.ExitFullscreen) },
                    showExitHint = uiState.settings.hints.isShown(Hint.FULLSCREEN_EXIT),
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
}
