package com.jestk.browser.ui.views

import android.graphics.Bitmap
import android.webkit.WebView
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.JestkWebChromeClient
import com.jestk.browser.engine.JestkWebViewClient
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.WebViewClientHooks
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.builder.BuilderHealth
import com.jestk.browser.engine.builder.BuilderSite
import com.jestk.browser.engine.builder.BuilderStore
import com.jestk.browser.ui.viewmodel.OpenBuilder
import com.jestk.browser.engine.builder.syncBuilderScripts
import com.jestk.browser.engine.userscript.syncUserScripts
import com.jestk.browser.ui.viewmodel.tabById
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.engine.followSiteDarkening
import com.jestk.browser.engine.currentNetworkPath
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.engine.webPrefsFor
import com.jestk.browser.engine.adblock.BlockPageAction
import com.jestk.browser.ui.FileChooserHandler
import com.jestk.browser.ui.viewmodel.AllowBlockedDocument
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.OnAppLinkCancelled
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.OnCertificateError
import com.jestk.browser.ui.viewmodel.OnDocumentStarted
import com.jestk.browser.ui.viewmodel.OnHttpAuthPageStarted
import com.jestk.browser.ui.viewmodel.OnHttpAuthRequest
import com.jestk.browser.ui.viewmodel.OnLoadFailureChanged
import com.jestk.browser.ui.viewmodel.OnPageCommitted
import com.jestk.browser.ui.viewmodel.OnRendererGone
import com.jestk.browser.ui.viewmodel.GoBackFromBlockedDocument
import com.jestk.browser.ui.viewmodel.OnSitePermissionCanceled
import com.jestk.browser.ui.viewmodel.OnSitePermissionRequest
import com.jestk.browser.ui.viewmodel.ShowPopupBlocked
import com.jestk.browser.ui.viewmodel.allowsDocument
import com.jestk.browser.ui.viewmodel.isInOtherWorkspace
import com.jestk.browser.ui.viewmodel.isSameDomain
import com.jestk.browser.ui.viewmodel.openTab
import com.jestk.browser.util.UrlSecurityUtils
import com.jestk.browser.util.YouTubeUrlHelper
import com.jestk.browser.util.findActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the WebView clients need from the UI layer. Every member is read when a callback fires,
 * so a client installed once keeps seeing the current state, theme and settings.
 */
internal class WebViewClientDeps(
    val webViewPool: WebViewPool,
    val uiState: () -> BrowserUiState,
    val onEvent: (BrowserUiEvent) -> Unit,
    val isDark: () -> Boolean,
    val shouldInterceptForCleanPlayer: (String) -> Boolean,
    val scope: CoroutineScope,
)

/**
 * Installs the [JestkWebViewClient] and [JestkWebChromeClient] of a tab WebView.
 * This is the only place that builds them (review finding WV-3).
 */
internal fun bindWebViewClients(webView: WebView, tabId: String, deps: WebViewClientDeps) {
    // A WebView the tab has dropped can still have callbacks and posted work queued.
    val isDropped = { (webView as? NestedWebView)?.isDropped == true }
    // A tab of a workspace off screen keeps loading, but asks for nothing and opens nothing: the
    // answer would act in the workspace on screen, with another profile.
    val isElsewhere = { deps.uiState().isInOtherWorkspace(tabId) }
    val onEvent: (BrowserUiEvent) -> Unit = { if (!isDropped() && !(it.actsOnScreen() && isElsewhere())) deps.onEvent(it) }
    webView.tag = tabId
    // A popup has no tab until it is revealed; it belongs to the workspace in use.
    (webView as? NestedWebView)?.workspaceIdProvider = {
        val state = deps.uiState()
        state.tabById(tabId)?.workspaceId ?: state.activeWorkspaceId
    }
    syncUserScripts(webView, deps.uiState().userScriptsFor(tabId))
    syncBuilderScripts(webView, BuilderStore.scriptsFor(tabId, deps.uiState().tabById(tabId)?.isIncognito == true))
    webView.webViewClient = JestkWebViewClient(
        tabId = tabId,
        hooks = WebViewClientHooks(
            isAdBlockerEnabled = { deps.uiState().settings.isAdBlockerEnabled },
            onPageStarted = { id, url ->
                deps.webViewPool.followSiteDarkening(webView, url)
                BuilderHealth.onPageStarted(webView, BuilderStore.scriptsFor(id, deps.uiState().tabById(id)?.isIncognito == true))
                onEvent(BrowserUiEvent.OnPageStarted(id, url))
            },
            onPageFinished = { id, url, title ->
                onEvent(BrowserUiEvent.OnPageFinished(id, url, title))
                BuilderHealth.onPageFinished(webView, id, deps.uiState().tabById(id)?.isIncognito == true)
                val site = BuilderSite.of(url)
                if (id == deps.uiState().activeTabId && site != null && BuilderStore.pendingRepair(site.origin) != null) {
                    onEvent(OpenBuilder(id))
                }
            },
            onNavigationStateChanged = { id, canBack, canForward ->
                onEvent(BrowserUiEvent.OnNavigationStateChanged(id, canBack, canForward))
            },
            onSnapshotReady = { id, path -> onEvent(BrowserUiEvent.OnSnapshotCaptured(id, path)) },
            onThemeColorDetected = { id, color -> onEvent(BrowserUiEvent.OnThemeColorReceived(id, color)) },
            onThemeColorsDetected = { id, topColor, bottomColor, isSampled ->
                onEvent(BrowserUiEvent.OnThemeColorsReceived(id, topColor, bottomColor, isSampled))
            },
            isDarkTheme = deps.isDark,
            onTitleReceived = { id, title -> onEvent(BrowserUiEvent.OnTitleReceived(id, title)) },
            isOpenInAppsEnabled = { deps.uiState().settings.isOpenInAppsEnabled },
            onExternalAppOffered = { id, prompt, userInitiated ->
                onEvent(BrowserUiEvent.OnExternalAppOffered(id, prompt, userInitiated))
            },
            isTrackingProtectionEnabled = { deps.uiState().settings.isTrackingProtectionEnabled },
            onInsecureHttpWarning = { id, url, tap -> onEvent(BrowserUiEvent.ShowInsecureHttpWarning(url = url, tabId = id, hasGesture = tap)) },
            isInsecureHostAllowed = { urlOrHost ->
                UrlSecurityUtils.isInsecureHostAllowed(urlOrHost, deps.uiState().allowedInsecureHosts)
            },
            isCleanPlayerEnabled = { deps.uiState().settings.isCleanYouTubePlayerEnabled },
            onCleanPlayerRequested = { url -> !isDropped() && !isElsewhere() && openCleanPlayerIfIntercepted(url, deps) },
            onBlockedAdNavigation = { id, url -> onEvent(BrowserUiEvent.ShowBlockedAdNavigation(url = url, tabId = id)) },
            isAdRedirectProtectionEnabled = { deps.uiState().settings.isAdRedirectProtectionEnabled },
            onPopunderBlocked = { _, openerUrl, _ -> openerUrl?.let { onEvent(ShowPopupBlocked(it)) } },
            isDocumentAllowed = { url -> deps.uiState().documentAllowedHostsByTab.allowsDocument(tabId, url) },
            onBlockPageAction = { id, action, url ->
                onEvent(
                    when (action) {
                        BlockPageAction.PROCEED -> AllowBlockedDocument(tabId = id, url = url)
                        BlockPageAction.GO_BACK -> GoBackFromBlockedDocument(tabId = id)
                    },
                )
            },
            isAllowedAdNavigation = { url ->
                val host = UrlSecurityUtils.extractHost(url)
                deps.uiState().allowedAdNavigationUrls.any { it == url || (host.isNotEmpty() && UrlSecurityUtils.extractHost(it) == host) }
            },
            isAutoConsentEnabled = { deps.uiState().settings.autoConsentEnabled },
            onRenderProcessGone = { id ->
                // A video in fullscreen died with its page; nothing else would take its view off.
                (webView.webChromeClient as? JestkWebChromeClient)?.onHideCustomView()
                WindowTransportHandler.releasePopup(id)
                // Before the pool forgets the tab: the WebView that replaces it loads the page unless it keeps crashing.
                onEvent(OnRendererGone(id))
                deps.webViewPool.discardCrashedWebView(id)
            },
            onFirstVisibleFrame = { id -> if (!isDropped()) deps.webViewPool.markFirstPaint(id) },
            onAppLinkCancelled = { id, page -> onEvent(OnAppLinkCancelled(id, page)) },
        ),
    ).apply {
        onLoadFailureChanged = { url, errorCode -> onEvent(OnLoadFailureChanged(tabId, url, errorCode)) }
        onPageCommitted = { url -> onEvent(OnPageCommitted(tabId, url)) }
        onCertificateError = { url, page, backStep, fault ->
            onEvent(OnCertificateError(tabId, url, page, backStep, fault, webView.context.currentNetworkPath()))
        }
        onDocumentStarted = { url ->
            onEvent(OnDocumentStarted(tabId))
            onEvent(OnHttpAuthPageStarted(tabId, url))
            (webView.webChromeClient as? JestkWebChromeClient)?.onDocumentStarted(url)
        }
        // The load waits for an answer, so a request nobody can be asked about is cancelled, not dropped.
        onHttpAuthRequest = { request ->
            if (isDropped() || isElsewhere()) request.cancel() else deps.onEvent(OnHttpAuthRequest(tabId, request))
        }
    }
    webView.webChromeClient = JestkWebChromeClient(
        tabId = tabId,
        webView = webView,
        onProgressChanged = { id, progress ->
            onEvent(BrowserUiEvent.OnProgressChanged(id, progress))
            if (progress >= 100) (webView.webViewClient as? JestkWebViewClient)?.onProgressComplete(webView)
        },
        onTitleReceived = { id, title -> onEvent(BrowserUiEvent.OnTitleReceived(id, title)) },
        onFullscreenCustomViewChanged = { view, isFullscreen ->
            // Attach before the state update: waiting for recomposition leaves the page hidden
            // for a few frames and YouTube reloads the video (see FullscreenViewHost).
            val host = (webView.context.findActivity() as? FullscreenViewHostOwner)?.fullscreenViewHost
            if (isFullscreen && view != null) host?.attach(view) else host?.detach()
            onEvent(BrowserUiEvent.SetFullscreenCustomView(view, isFullscreen))
        },
        onVideoPlayingStateChanged = { isPlaying -> onEvent(BrowserUiEvent.SetVideoPlaying(isPlaying)) },
        onFaviconReceived = { id, icon, pageUrl -> if (!isDropped()) saveFavicon(webView, id, icon, pageUrl, deps) },
        onShowFileChooser = { callback, params ->
            val handler = webView.context.findActivity() as? FileChooserHandler
            handler?.openFileChooser(callback, params) ?: false
        },
        onSitePermissionRequest = { request -> onEvent(OnSitePermissionRequest(tabId, request)) },
        onSitePermissionCanceled = { request -> onEvent(OnSitePermissionCanceled(request)) },
        onCreateWindowRequest = create@{ originView, _, isUserGesture, resultMsg ->
            if (isElsewhere()) return@create false
            val state = deps.uiState()
            val openerTab = state.tabs.find { it.id == tabId }
            val openerWorkspaceId = openerTab?.workspaceId ?: state.activeWorkspaceId
            val profileName = profileNameFor(openerTab, state.workspaces, openerWorkspaceId)
            WindowTransportHandler.handleCreateWindow(
                resultMsg = resultMsg,
                context = webView.context,
                webViewPool = deps.webViewPool,
                openerUrl = originView?.url ?: webView.url,
                openerTabId = tabId,
                profileName = profileName,
                openerWorkspaceId = openerWorkspaceId,
                webPrefs = webPrefsFor(tab = null, state.workspaces, openerWorkspaceId), // the popup's tab has no switches of its own
                isUserGesture = isUserGesture,
                isAdBlockerEnabled = { deps.uiState().settings.isAdBlockerEnabled },
                // The popup is a tab of its own: unpublished, its hidden WebView would never be released.
                onPopupOpened = { deps.onEvent(BrowserUiEvent.OpenPopupTab(it, openerTabId = tabId)) },
            )
        },
        onCloseWindowRequest = { id -> onEvent(BrowserUiEvent.CloseTab(id)) },
    )
}

private fun BrowserUiEvent.actsOnScreen(): Boolean =
    this is BrowserUiEvent.ShowInsecureHttpWarning || this is BrowserUiEvent.OnExternalAppOffered ||
        this is BrowserUiEvent.ShowBlockedAdNavigation || this is ShowPopupBlocked || this is BrowserUiEvent.CloseTab

/** Opens the clean player for [url] when the ViewModel intercepts it; returns whether it did. */
internal fun openCleanPlayerIfIntercepted(url: String, deps: WebViewClientDeps): Boolean {
    if (!deps.shouldInterceptForCleanPlayer(url)) return false
    val videoId = YouTubeUrlHelper.extractVideoId(url) ?: return false
    val startSeconds = YouTubeUrlHelper.extractStartTimeSeconds(url)
    deps.onEvent(BrowserUiEvent.OpenCleanPlayer(videoId, url, startSeconds))
    return true
}

/**
 * Stores a favicon reported by onReceivedIcon. A favicon whose page is on another domain than
 * the tab only goes to the domain cache (favicon domain guard, see CLAUDE.md).
 */
private fun saveFavicon(webView: WebView, tabId: String, icon: Bitmap, pageUrl: String?, deps: WebViewClientDeps) {
    if ((webView as? NestedWebView)?.isIncognito == true) return
    val context = webView.context.applicationContext
    deps.scope.launch {
        val tabUrl = deps.uiState().openTab(tabId)?.url?.takeIf { it.isNotBlank() && it != "about:blank" }
        val webViewUrl = webView.url?.takeIf { it.isNotBlank() && it != "about:blank" }
        val effectiveUrl = pageUrl?.takeIf { it.isNotBlank() && it != "about:blank" } ?: tabUrl ?: webViewUrl

        if (tabUrl != null && effectiveUrl != null && !isSameDomain(tabUrl, effectiveUrl)) {
            FaviconManager.cacheFaviconForDomain(effectiveUrl, icon, context)
            return@launch
        }

        val path = FaviconManager.saveFavicon(context, tabId, icon, effectiveUrl)
        if (path != null && (webView as? NestedWebView)?.isDropped != true) {
            deps.onEvent(BrowserUiEvent.UpdateFaviconUrl(tabId, path, effectiveUrl))
        }
    }
}
