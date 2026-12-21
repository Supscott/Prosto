package com.jestk.browser.ui.views

import androidx.compose.material3.MaterialTheme
import android.content.Context
import android.content.MutableContextWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.JestkWebViewClient
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.engine.warmUp
import com.jestk.browser.engine.webPrefsFor
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.findActivity
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FirstPaintPlaceholder
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.components.SnapshotImage

@Composable
fun WebViewContainer(
    tabId: String,
    webViewPool: WebViewPool,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    shouldInterceptForCleanPlayer: (String) -> Boolean = { false },
    liveUiState: (() -> BrowserUiState)? = null,
    onSnapshotShown: (String) -> Unit = {},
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
    val primaryColor = MaterialTheme.colorScheme.primary.toArgb()
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.toArgb()

    val viewportPadding = rememberPageViewportPadding(uiState)
    HoldPageStill(viewportPadding.top) { webViewPool.getWebView(tabId) as? NestedWebView }
    val inputFocusTick = remember { mutableIntStateOf(0) }
    val fieldLift by animateDpAsState(
        targetValue = rememberFocusedFieldLift(viewportPadding.bottom, inputFocusTick.intValue) { webViewPool.getWebView(tabId) },
        animationSpec = Motion.standard(Motion.SHORT4),
        label = "FocusedFieldLift",
    )

    val endScroll = remember { KeyboardEndScroll() }
    val density = LocalDensity.current
    val keyboardCoveredPx = keyboardCoveredPx(viewportPadding.bottom)
    endScroll.limitPx = (keyboardCoveredPx - with(density) { fieldLift.toPx() }).coerceAtLeast(0f)
    LaunchedEffect(inputFocusTick.intValue, keyboardCoveredPx > 0) { endScroll.reset() }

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
            (wv as? NestedWebView)?.onInputFocused = { inputFocusTick.intValue++ }

            wv.setOnScrollChangeListener { v, _, scrollY, _, oldScrollY ->
                val dy = scrollY - oldScrollY
                if ((v as? NestedWebView)?.isUnaskedScroll(dy) == true) return@setOnScrollChangeListener
                // Under the keyboard the dock is out of sight, and the scroll that reveals a field must not
                // move it: the page would resize with it and be scrolled again, round and round.
                if (ViewCompat.getRootWindowInsets(v)?.isVisible(WindowInsetsCompat.Type.ime()) == true) return@setOnScrollChangeListener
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

    val isHome = currentUiState.isHome

    val contentModifier = Modifier
        .nestedScroll(endScroll)
        .graphicsLayer { translationY = -(fieldLift.toPx() + endScroll.raisedPx) }
        .then(pageViewportModifier(viewportPadding))

    Box(modifier = modifier.fillMaxSize()) {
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


                    val swipeRefresh = JestkSwipeRefreshLayout(ctx).apply {
                        setColorSchemeColors(primaryColor)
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
                    val initialWebPrefs = webPrefsFor(currentTab, currentUiState.workspaces, initialWorkspaceId)
                    val initialWebView = webViewPool.getOrCreateWebView(tabId, act, initialProfileName, initialWebPrefs)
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
                    if (targetUrl.isNotBlank() && targetUrl != "about:blank" && tabId !in currentUiState.crashedTabIds) {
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
                    webViewPool.hiddenMedia.isEnabled = { uiState.settings.isBackgroundPlaybackEnabled }
                    val isBlocked = uiState.isVideoPlaying ||
                            uiState.isFullscreenCustomView ||
                            uiState.fullscreenCustomView != null

                    (swipeRefresh as? JestkSwipeRefreshLayout)?.syncWithPageLoading(uiState.isLoading)
                    swipeRefresh.isEnabled = !isBlocked && !isHome && !uiState.isPageErrorShown

                    swipeRefresh.setColorSchemeColors(primaryColor)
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
                    val targetWebPrefs = webPrefsFor(updateTab, uiState.workspaces, targetWorkspaceId)
                    val targetWebView = webViewPool.getOrCreateWebView(tabId, act, targetProfileName, targetWebPrefs)

                    // Hidden tabs are paused like DuckDuckGo's onTabHidden(), except one that plays audible
                    // media while Background playback is on (PRO-524); the shown tab resumes.
                    attachAndShowTabView(
                        tabsContainer, targetWebView, isHome,
                        configure = { configureWebView(targetWebView, tabId, act) },
                        pause = { view ->
                            val hidden = view as? WebView
                            val hiddenTabId = hidden?.tag as? String
                            if (hidden != null && hiddenTabId != null) {
                                webViewPool.hiddenMedia.onTabHidden(hiddenTabId, hidden) { hidden.safePause() }
                            } else {
                                hidden?.safePause()
                            }
                        },
                        resume = { view ->
                            (view.tag as? String)?.let { webViewPool.hiddenMedia.onTabShown(it) }
                            (view as? WebView)?.safeResume()
                        },
                    )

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
                    // A page that keeps crashing loads again only when the user asks (the crash screen).
                    if (targetUrl.isNotBlank() && targetUrl != "about:blank" && tabId !in uiState.crashedTabIds) {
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
                exit = fadeOut(Motion.standard(Motion.SHORT3)),
                modifier = Modifier.fillMaxSize(),
            ) {
                SnapshotImage(
                    path = currentTab?.snapshotPath,
                    contentDescription = null,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                    onShown = { onSnapshotShown(tabId) },
                ) {}
            }
        }
    }
}
