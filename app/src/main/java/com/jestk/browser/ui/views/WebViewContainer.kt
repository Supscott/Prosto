package com.jestk.browser.ui.views

import android.content.Context
import android.content.MutableContextWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.JestkWebViewClient
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.findActivity
import com.jestk.browser.ui.theme.DarkSurface
import com.jestk.browser.ui.theme.DynamicBarColors
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.ProstoAccent
import com.jestk.browser.ui.theme.ProstoBrandPrimary
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FirstPaintPlaceholder
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.components.SnapshotImage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebViewContainer(
    tabId: String,
    webViewPool: WebViewPool,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    shouldInterceptForCleanPlayer: (String) -> Boolean = { false },
    liveUiState: (() -> BrowserUiState)? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val vibration = LocalVibrationFeedback.current
    val currentUiState by rememberUpdatedState(uiState)
    val currentOnEvent by rememberUpdatedState(onEvent)
    val currentTab = remember(tabId, uiState.tabs) {
        uiState.tabs.find { it.id == tabId }
    }
    val targetUrl = currentTab?.url ?: (if (uiState.activeTabId == tabId) uiState.currentUrl else "")

    val scope = rememberCoroutineScope()
    val primaryColor = ProstoBrandPrimary.toArgb()
    val surfaceColor = (if (isDark) DarkSurface else Color.White).toArgb()

    val isImeVisible = WindowInsets.isImeVisible
    val isFullscreen = uiState.isFullscreenCustomView
    val targetBottomPadding = when {
        isFullscreen -> 0.dp
        isImeVisible -> 0.dp
        !uiState.isBottomBarVisible -> 0.dp
        // The dock row is 54.dp tall over a 2.dp bottom margin: the page ends right at its top.
        else -> 56.dp
    }
    val animatedBottomPadding by animateDpAsState(
        targetValue = targetBottomPadding,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "WebViewBottomPadding"
    )
    val bottomPadding = if (isFullscreen) 0.dp else animatedBottomPadding

    val context = LocalContext.current
    // After the first frame: spawn the renderer and prepare a spare WebView for the next tab.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        val activity = context.findActivity() ?: return@LaunchedEffect
        val workspaceId = currentTab?.workspaceId ?: currentUiState.activeWorkspaceId
        val profileName = profileNameFor(currentTab, currentUiState.workspaces, workspaceId)
        webViewPool.warmUp(activity, profileName)
    }
    val currentActiveTabId by rememberUpdatedState(tabId)

    val currentIsDark by rememberUpdatedState(isDark)
    val currentShouldInterceptForCleanPlayer by rememberUpdatedState(shouldInterceptForCleanPlayer)
    val clientDeps = remember(webViewPool) {
        WebViewClientDeps(
            webViewPool = webViewPool,
            // WebView callbacks run on other threads right after an event: they must read the
            // ViewModel's live state, not the last composed one (Proceed on a block page updates
            // the allowance and loads the URL in the same call).
            uiState = { liveUiState?.invoke() ?: currentUiState },
            onEvent = { currentOnEvent(it) },
            isDark = { currentIsDark },
            shouldInterceptForCleanPlayer = { currentShouldInterceptForCleanPlayer(it) },
            scope = scope,
        )
    }

    val configureWebView: (WebView, String, Context) -> Unit = remember {
        { wv, forTabId, act ->
            (wv.context as? MutableContextWrapper)?.baseContext = act
            wv.isFocusable = true
            wv.isFocusableInTouchMode = true
            wv.installLongClickContextMenu { currentOnEvent(it) }

            wv.setOnScrollChangeListener { v, _, scrollY, _, oldScrollY ->
                val dy = scrollY - oldScrollY
                val viewportHeight = if (v.height > 0) v.height else v.resources.displayMetrics.heightPixels
                val scrollThreshold = viewportHeight / 2
                val crossedThreshold = (oldScrollY > scrollThreshold && scrollY <= scrollThreshold) ||
                    (oldScrollY <= scrollThreshold && scrollY > scrollThreshold)
                if (kotlin.math.abs(dy) > 8 || scrollY <= 0 || crossedThreshold) {
                    currentOnEvent(
                        BrowserUiEvent.OnWebScroll(
                            deltaY = dy.toFloat(),
                            scrollY = scrollY,
                            viewportHeight = viewportHeight,
                        )
                    )
                }
            }

            if (wv.tag != forTabId || wv.webChromeClient == null) {
                bindWebViewClients(wv, forTabId, clientDeps)
            }
        }
    }

    val resolvedTopColor = uiState.activeTopThemeColor ?: currentTab?.topThemeColor
    val resolvedBottomColor = uiState.activeBottomThemeColor ?: currentTab?.bottomThemeColor
    val isHome = currentUiState.isHome
    val isHomeOrNeutral = isHome || uiState.isSettingsVisible || uiState.isDownloadsVisible

    val resolvedColors = DynamicBarColors.resolve(
        isDark = isDark,
        isHomeOrNeutralScreen = isHomeOrNeutral,
        topThemeColor = resolvedTopColor,
        bottomThemeColor = resolvedBottomColor,
    )

    val animatedTopBg by animateColorAsState(
        targetValue = resolvedColors.statusBarColor,
        animationSpec = tween(durationMillis = 350),
        label = "WebViewContainerTopBg"
    )
    val animatedBottomBg by animateColorAsState(
        targetValue = resolvedColors.underDockColor,
        animationSpec = tween(durationMillis = 350),
        label = "WebViewContainerBottomBg"
    )

    // Captures the outgoing page before the AndroidView update below swaps the WebViews.
    val pageTransition = rememberTabSwitchPageTransition(
        tabId = tabId,
        uiState = uiState,
        isNeutralScreen = isHomeOrNeutral,
        webViewPool = webViewPool,
        topColor = animatedTopBg.toArgb(),
        bottomColor = animatedBottomBg.toArgb(),
    )

    val contentModifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(bottom = bottomPadding)
        .navigationBarsPadding()
        .imePadding()

    val siteBackgroundBrush = remember(animatedTopBg, animatedBottomBg) {
        Brush.verticalGradient(
            0.0f to animatedTopBg,
            0.5f to animatedTopBg,
            0.5f to animatedBottomBg,
            1.0f to animatedBottomBg,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(siteBackgroundBrush)
    ) {
        Box(
            modifier = contentModifier
        ) {
            AndroidView<SwipeRefreshLayout>(
                factory = { ctx ->
                    webViewPool.isAdBlockerEnabled = { currentUiState.settings.isAdBlockerEnabled }
                    webViewPool.isTrackingProtectionEnabled = { currentUiState.settings.isTrackingProtectionEnabled }
                    webViewPool.isCleanPlayerEnabled = { currentUiState.settings.isCleanYouTubePlayerEnabled }
                    val act = ctx.findActivity() ?: ctx
                    val initialVisibility = if (isHome) View.INVISIBLE else View.VISIBLE
                    val tabsContainer = FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        visibility = initialVisibility
                    }

                    val brandColors = intArrayOf(
                        primaryColor,
                        ProstoAccent.toArgb(),
                        android.graphics.Color.parseColor("#93C5FD"),
                        android.graphics.Color.parseColor("#38BDF8")
                    )

                    val swipeRefresh = JestkSwipeRefreshLayout(ctx).apply {
                        setColorSchemeColors(*brandColors)
                        setProgressBackgroundColorSchemeColor(surfaceColor)
                        descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                        setOnPullRefreshListener {
                            currentOnEvent(ReloadTab(currentActiveTabId))
                        }
                        onRefreshTriggerReached = {
                            vibration.confirm()
                        }
                        setOnChildScrollUpCallback { _, _ ->
                            val activeWv = webViewPool.getWebView(currentActiveTabId)
                                ?: (tabsContainer.getChildAt(tabsContainer.childCount - 1) as? WebView)
                            val nested = activeWv as? NestedWebView
                            val isBlocked = currentUiState.isLoading ||
                                    currentUiState.isVideoPlaying ||
                                    currentUiState.isFullscreenCustomView ||
                                    currentUiState.fullscreenCustomView != null

                            if (isBlocked) {
                                true
                            } else if (nested != null && !nested.isPullToRefreshEligible()) {
                                true
                            } else {
                                activeWv?.canScrollVertically(-1) == true || (activeWv?.scrollY ?: 0) > 0
                            }
                        }
                        addView(
                            tabsContainer,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }

                    val initialWorkspaceId = currentTab?.workspaceId ?: currentUiState.activeWorkspaceId
                    val initialProfileName = profileNameFor(currentTab, currentUiState.workspaces, initialWorkspaceId)
                    val initialWebView = webViewPool.getOrCreateWebView(tabId, act, profileName = initialProfileName)
                    (initialWebView.parent as? ViewGroup)?.removeView(initialWebView)
                    configureWebView(initialWebView, tabId, act)
                    tabsContainer.addView(
                        initialWebView,
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    initialWebView.visibility = initialVisibility
                    initialWebView.safeResume()

                    val nestedWebView = initialWebView as? NestedWebView
                    val nestedLoadedUrl = nestedWebView?.loadedUrl
                    val isUnloaded = nestedLoadedUrl.isNullOrEmpty() || nestedLoadedUrl == "about:blank"
                    if (targetUrl.isNotBlank() && targetUrl != "about:blank") {
                        if (isUnloaded && (initialWebView.url.isNullOrEmpty() || initialWebView.url == "about:blank")) {
                            if (!webViewPool.restoreSavedState(tabId, initialWebView, targetUrl)) {
                                initialWebView.loadUrl(targetUrl)
                            }
                        } else if (currentTab?.themeColor == null) {
                            (initialWebView.webViewClient as? JestkWebViewClient)?.extractThemeColor(initialWebView)
                        }
                    }

                    swipeRefresh
                },
                update = { swipeRefresh ->
                    webViewPool.isAdBlockerEnabled = { uiState.settings.isAdBlockerEnabled }
                    webViewPool.isTrackingProtectionEnabled = { uiState.settings.isTrackingProtectionEnabled }
                    webViewPool.isCleanPlayerEnabled = { uiState.settings.isCleanYouTubePlayerEnabled }
                    val isBlocked = uiState.isVideoPlaying ||
                            uiState.isFullscreenCustomView ||
                            uiState.fullscreenCustomView != null

                    (swipeRefresh as? JestkSwipeRefreshLayout)?.syncWithPageLoading(uiState.isLoading)
                    swipeRefresh.isEnabled = !isBlocked && !isHome

                    val brandColors = intArrayOf(
                        primaryColor,
                        ProstoAccent.toArgb(),
                        android.graphics.Color.parseColor("#93C5FD"),
                        android.graphics.Color.parseColor("#38BDF8")
                    )
                    swipeRefresh.setColorSchemeColors(*brandColors)
                    swipeRefresh.setProgressBackgroundColorSchemeColor(surfaceColor)
                    (swipeRefresh as? JestkSwipeRefreshLayout)?.onRefreshTriggerReached = { vibration.confirm() }

                    swipeRefresh.applyPageCoverage(isPageCoveredByOverlay(uiState))
                    val tabsContainer = (swipeRefresh as? JestkSwipeRefreshLayout)?.tabsContainer ?: return@AndroidView
                    val targetVisibility = if (isHome) View.INVISIBLE else View.VISIBLE
                    if (tabsContainer.visibility != targetVisibility) {
                        tabsContainer.visibility = targetVisibility
                    }
                    val act = swipeRefresh.context.findActivity() ?: swipeRefresh.context
                    val updateTab = uiState.tabs.find { it.id == tabId }
                    val targetWorkspaceId = updateTab?.workspaceId ?: uiState.activeWorkspaceId
                    val targetProfileName = profileNameFor(updateTab, uiState.workspaces, targetWorkspaceId)
                    val targetWebView = webViewPool.getOrCreateWebView(tabId, act, profileName = targetProfileName)

                    if (targetWebView.parent !== tabsContainer) {
                        (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                        tabsContainer.addView(
                            targetWebView,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        configureWebView(targetWebView, tabId, act)
                        targetWebView.safeResume()
                    } else {
                        configureWebView(targetWebView, tabId, act)
                    }

                    // Hidden tabs are paused like DuckDuckGo's onTabHidden(); the shown tab resumes.
                    for (i in 0 until tabsContainer.childCount) {
                        val child = tabsContainer.getChildAt(i)
                        if (child === targetWebView) {
                            val childVis = if (isHome) View.INVISIBLE else View.VISIBLE
                            if (child.visibility == View.GONE) {
                                targetWebView.safeResume()
                            }
                            if (child.visibility != childVis) {
                                child.visibility = childVis
                            }
                            child.bringToFront()
                        } else if (child.visibility != View.GONE) {
                            child.visibility = View.GONE
                            (child as? WebView)?.safePause()
                        }
                    }

                    val pooledWebViews = uiState.tabs.mapNotNull { webViewPool.getWebView(it.id) }.toSet()
                    for (i in tabsContainer.childCount - 1 downTo 0) {
                        val child = tabsContainer.getChildAt(i) as? WebView
                        if (child != null && child !== targetWebView && !pooledWebViews.contains(child)) {
                            tabsContainer.removeViewAt(i)
                        }
                    }

                    val currentNested = targetWebView as? NestedWebView
                    val currentLoadedUrl = currentNested?.loadedUrl
                    val isCurrentUnloaded = currentLoadedUrl.isNullOrEmpty() || currentLoadedUrl == "about:blank"
                    if (targetUrl.isNotBlank() && targetUrl != "about:blank") {
                        if (isCurrentUnloaded && (targetWebView.url.isNullOrEmpty() || targetWebView.url == "about:blank")) {
                            if (!webViewPool.restoreSavedState(tabId, targetWebView, targetUrl)) {
                                targetWebView.loadUrl(targetUrl)
                            }
                        }
                    }
                },
                onReset = { swipeRefresh ->
                    (swipeRefresh as? JestkSwipeRefreshLayout)?.onRefreshTriggerReached = null
                },
                modifier = Modifier.fillMaxSize()
            )

            // Paint holding for a recreated WebView: the last snapshot covers the empty viewport
            // until Chromium commits the first frame, then fades out.
            AnimatedVisibility(
                visible = !isHome && uiState.activeTabId == tabId &&
                    uiState.firstPaintPlaceholder == FirstPaintPlaceholder.SNAPSHOT,
                enter = EnterTransition.None,
                exit = fadeOut(tween(durationMillis = 150)),
                modifier = Modifier.fillMaxSize(),
            ) {
                SnapshotImage(
                    path = currentTab?.snapshotPath,
                    contentDescription = null,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }

            TabSwitchPageOverlay(pageTransition)
        }
    }
}

private fun WebView.safePause() {
    try {
        onPause()
    } catch (t: Throwable) {
        android.util.Log.w("WebViewContainer", "Failed to pause WebView", t)
    }
}

private fun WebView.safeResume() {
    try {
        onResume()
    } catch (t: Exception) {
        android.util.Log.w("WebViewContainer", "Failed to resume WebView", t)
    }
}
