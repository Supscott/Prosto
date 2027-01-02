package com.jestk.browser.engine

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.webkit.HttpAuthHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import com.jestk.browser.engine.adblock.BlockPageActions
import com.jestk.browser.engine.adblock.GuardSettings
import com.jestk.browser.engine.adblock.GuardVerdict
import com.jestk.browser.engine.adblock.GuardedNavigation
import com.jestk.browser.engine.adblock.NetworkRequestInterceptor
import com.jestk.browser.engine.adblock.canGoBackPastBlockPages
import com.jestk.browser.util.UrlForLog
import com.jestk.browser.util.UrlSecurityUtils
import com.jestk.browser.util.YouTubeUrlHelper
import java.util.concurrent.Executor

class JestkWebViewClient(
    private val tabId: String,
    private val hooks: WebViewClientHooks,
    externalAppExecutor: Executor = ExternalNavigationHandler.DEFAULT_EXECUTOR,
) : LoadFailureWebViewClient() {

    private val externalNavigation = ExternalNavigationHandler(tabId, hooks, externalAppExecutor) { navigationToken }

    @Volatile
    private var lastGestureNavigationAtMs = Long.MIN_VALUE / 2

    private val navigationGuard = WindowTransportHandler.navigationGuard

    /** The last URL a block page was served for; its commit must not report the stale title of the page before. */
    @Volatile
    private var blockPageUrl: String? = null

    /** The action token of that block page; see [BlockPageActions]. */
    @Volatile
    private var blockPageToken: String? = null

    private val networkInterceptor = NetworkRequestInterceptor(
        adsEnabled = hooks.isAdBlockerEnabled,
        trackersEnabled = { hooks.isTrackingProtectionEnabled?.invoke() ?: true },
        isDocumentAllowed = { hooks.isDocumentAllowed?.invoke(it) == true },
        onBlockedResource = hooks.onBlockedResource,
        onBlockedDocument = { url, token ->
            blockPageUrl = url
            blockPageToken = token
        },
    )

    /** A server or proxy asks for a name and password; unset or unanswered means no sign-in. */
    var onHttpAuthRequest: ((HttpAuthRequest) -> Unit)? = null

    override fun onReceivedHttpAuthRequest(view: WebView?, handler: HttpAuthHandler?, host: String?, realm: String?) {
        handler ?: return
        val ask = onHttpAuthRequest ?: return handler.cancel()
        ask(WebViewHttpAuthRequest(handler, host.orEmpty(), realm.orEmpty()))
    }

    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        Log.e("JestkWebViewClient", "Chromium render process gone for tab $tabId (didCrash=${detail?.didCrash()})")
        // The WebView is unusable now. The pool destroys it and forgets it, so the next
        // activation of the tab creates a fresh WebView and reloads the tab URL.
        val handler = hooks.onRenderProcessGone
        if (handler != null) {
            handler(tabId)
        } else {
            (view?.parent as? android.view.ViewGroup)?.removeView(view)
            view?.destroy()
        }
        return true
    }

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?,
    ): Boolean {
        if (request == null) return false
        val url = request.url?.toString().orEmpty()
        if (url.isBlank()) return false

        // The block page buttons; a forged or misplaced navigation to the scheme just does nothing.
        if (BlockPageActions.isActionUrl(url)) {
            BlockPageActions.resolve(view, request, blockPageToken)?.let { (action, blockedUrl) -> hooks.onBlockPageAction?.invoke(tabId, action, blockedUrl) }
            return true
        }

        // YouTube Clean Player interceptor for main frame navigations
        if (request.isForMainFrame && openedInCleanPlayer(url)) return true

        // Subframe web navigations must load normally; subframe custom schemes are the classic
        // hidden-iframe "Open in app" technique and still need to reach the resolver.
        if (!request.isForMainFrame && isWebUrl(url)) return false

        val hasOpenerGesture = (view as? NestedWebView)?.hasOpenerUserGesture == true
        val effectiveGesture = request.hasGesture() || hasOpenerGesture

        // "Open app" buttons usually bounce through tracking redirects (Reddit: onelink.me) whose
        // later hops no longer carry the tap's gesture flag. Hops shortly after a tap still count
        // as that tap, so the final intent:// handoff is recognised as deliberate.
        val now = android.os.SystemClock.elapsedRealtime()
        if (request.isForMainFrame && effectiveGesture) lastGestureNavigationAtMs = now
        val continuesGesture = effectiveGesture ||
            (request.isForMainFrame && now - lastGestureNavigationAtMs <= GESTURE_CHAIN_WINDOW_MS)

        if (request.isForMainFrame && (PopupGateHooks.onUrl(view, url) || isBlockedAdNavigation(url, view, effectiveGesture, request.isRedirect))) return true

        // Warn before loading cleartext HTTP websites in the main frame
        if (request.isForMainFrame && checkInsecureHttpNavigation(url, continuesGesture)) return true

        return handleExternalNavigation(
            view = view,
            url = url,
            allowFallbackNavigation = request.isForMainFrame,
            userInitiated = continuesGesture,
        )
    }

    private fun openedInCleanPlayer(url: String): Boolean =
        hooks.isCleanPlayerEnabled?.invoke() == true &&
            YouTubeUrlHelper.extractVideoId(url) != null &&
            hooks.onCleanPlayerRequested?.invoke(url) == true

    private fun isBlockedAdNavigation(
        url: String,
        view: WebView?,
        hasGesture: Boolean,
        isServerRedirect: Boolean,
    ): Boolean {
        if (hooks.isAllowedAdNavigation?.invoke(url) == true) return false
        val nested = view as? NestedWebView
        val verdict = navigationGuard.evaluate(
            GuardedNavigation(
                tabId = tabId, url = url,
                currentUrl = nested?.loadedUrl ?: nested?.openerUrl ?: view?.url,
                hasGesture = hasGesture || nested?.hasOpenerUserGesture == true,
                isServerRedirect = isServerRedirect,
                workspaceId = nested?.workspaceId(),
            ),
            GuardSettings(
                adBlockActive = hooks.isAdBlockerEnabled(),
                redirectProtectionActive = hooks.isAdRedirectProtectionEnabled?.invoke() ?: true,
            ),
        )
        when (verdict) {
            GuardVerdict.ALLOW -> return false
            GuardVerdict.BLOCK_POPUNDER -> hooks.onPopunderBlocked?.invoke(tabId, nested?.loadedUrl ?: view?.url, url)
            GuardVerdict.BLOCK_LISTED, GuardVerdict.BLOCK_REDIRECT -> hooks.onBlockedAdNavigation?.invoke(tabId, url)
        }
        AdBlockerEngine.recordBlockedRequest(false)
        return true
    }

    private fun checkInsecureHttpNavigation(url: String, hasGesture: Boolean): Boolean {
        if (!isHttpUrl(url)) return false
        val host = extractHost(url)
        val isAllowed = hooks.isInsecureHostAllowed?.invoke(host) == true
        if (!isAllowed) {
            hooks.onInsecureHttpWarning?.invoke(tabId, url, hasGesture)
            return true
        }
        return false
    }

    /** See [ExternalNavigationHandler.handle]. */
    fun handleExternalNavigation(
        view: WebView?,
        url: String,
        allowFallbackNavigation: Boolean = true,
        userInitiated: Boolean = false,
    ): Boolean = externalNavigation.handle(view, url, allowFallbackNavigation, userInitiated)

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        if (request == null) return null
        // Runs on a worker thread: WebView.getUrl() is main-thread only, so use the volatile mirror.
        val nested = view as? NestedWebView
        return PopupGateHooks.intercept(view, request) ?: networkInterceptor.interceptForTab(request, nested, view?.context)
            ?: super.shouldInterceptRequest(view, request)
    }

    override fun onPageStarted(
        view: WebView?,
        url: String?,
        favicon: Bitmap?,
    ) {
        super.onPageStarted(view, url, favicon)
        val validUrl = url.orEmpty()
        if (validUrl.isEmpty() || validUrl == "about:blank") return
        navigationState = NavigationState.STARTED
        startedUrl = validUrl
        navigationToken++
        pendingFinish?.let { view?.removeCallbacks(it) }

        if (openedInCleanPlayer(validUrl)) {
            view?.stopLoading()
            return
        }

        (view as? NestedWebView)?.loadedUrl = validUrl
        (view as? NestedWebView)?.markDocumentPainted()
        PageLoadTimer.onPageStarted(tabId, validUrl)
        hooks.onPageStarted(tabId, validUrl)
        view?.let { wv ->
            externalNavigation.checkExternalAppOffer(wv, validUrl)
            hooks.onNavigationStateChanged(tabId, wv.canGoBackPastBlockPages(), wv.canGoForward())
            val isDark = hooks.isDarkTheme?.invoke() ?: false
            val fixedBar = SiteThemeOverride.barColor(validUrl, isDark)
            if (fixedBar != null) {
                hooks.onThemeColorsDetected(tabId, fixedBar, fixedBar, false)
            } else {
                wv.post {
                    extractThemeColor(wv, isPageStarted = true)
                }
            }
        }
    }

    override fun onPageCommitVisible(
        view: WebView?,
        url: String?,
    ) {
        super.onPageCommitVisible(view, url)
        val validUrl = url.orEmpty()
        if (validUrl.isEmpty() || validUrl == "about:blank") return
        (view as? NestedWebView)?.markDocumentPainted()
        paintedToken = navigationToken
        PageLoadTimer.onFirstVisibleFrame(tabId, validUrl)
        hooks.onFirstVisibleFrame?.invoke(tabId)
    }

    /** Where the current navigation is; see [onProgressComplete]. */
    private enum class NavigationState { IDLE, STARTED, FINISHED, FINISH_SYNTHESIZED }

    @Volatile
    private var navigationState = NavigationState.IDLE
    private var startedUrl: String? = null

    /** Counts the navigations; work queued for one of them must not run for the next. */
    private var navigationToken = 0

    /** The navigation whose page is on screen. Until it is, the pixels are the previous page's. */
    private var paintedToken = 0
    private var pendingFinish: Runnable? = null

    /**
     * Progress reached 100%. A page restored from the back/forward cache reports onPageStarted
     * and its first frame but never onPageFinished, so the end-of-load work (snapshot, title,
     * theme, history) would be skipped and the tab snapshot would keep showing the page the user
     * went back from. When onPageFinished has not arrived shortly after, it is run here once;
     * a late real call for the same navigation is then ignored. Main thread only.
     */
    fun onProgressComplete(view: WebView) {
        if (navigationState != NavigationState.STARTED) return
        val token = navigationToken
        val finish = Runnable {
            if (token != navigationToken || navigationState != NavigationState.STARTED) return@Runnable
            val url = view.url ?: return@Runnable
            Log.d("JestkWebViewClient", "No onPageFinished for ${UrlForLog.redact(url)} (back/forward cache restore), finishing it")
            navigationState = NavigationState.FINISH_SYNTHESIZED
            handlePageFinished(view, url)
        }
        pendingFinish?.let { view.removeCallbacks(it) }
        pendingFinish = finish
        view.postDelayed(finish, SYNTHESIZED_FINISH_DELAY_MS)
    }

    override fun onPageFinished(
        view: WebView?,
        url: String?,
    ) {
        super.onPageFinished(view, url)
        if (navigationState == NavigationState.FINISH_SYNTHESIZED) {
            navigationState = NavigationState.FINISHED
            return
        }
        navigationState = NavigationState.FINISHED
        handlePageFinished(view, url)
    }

    private fun handlePageFinished(
        view: WebView?,
        url: String?,
    ) {
        val validUrl = url.orEmpty()
        if (validUrl.isEmpty() || validUrl == "about:blank" || isFinishWithoutPage(view, validUrl)) return
        // A server redirect to an app link is cancelled, yet WebView reports it finished.
        if (isAppLink(validUrl)) return
        PageLoadTimer.onPageFinished(tabId, validUrl)
        // Some loads (errors, downloads, cached same-document pages) never report a commit.
        paintedToken = navigationToken
        hooks.onFirstVisibleFrame?.invoke(tabId)
        (view as? NestedWebView)?.loadedUrl = validUrl
        (view as? NestedWebView)?.hasOpenerUserGesture = false
        val title = view?.title.orEmpty()
        hooks.onPageFinished(tabId, validUrl, title)
        view?.let { wv ->
            RestoredPageCheck.onPageFinished(wv, validUrl) { hooks.onRestoredFromCache?.invoke(tabId, validUrl) }
            hooks.onNavigationStateChanged(tabId, wv.canGoBackPastBlockPages(), wv.canGoForward())
            injectPageScripts(wv, validUrl, title)
            wv.post {
                extractThemeColor(wv, isPageStarted = false)
                AdBlockerEngine.flushBlockedStats()
                SnapshotEngine.captureSnapshot(wv, tabId, wv.context, { sampleEdgeColors(wv, validUrl) }) { path ->
                    if (path != null) {
                        hooks.onSnapshotReady(tabId, path)
                    }
                }
            }
        }
    }

    /** Reports the colours under the page's edges, see [EdgeColorSampler]. Main thread only. */
    internal fun sampleEdgeColors(view: WebView, url: String = view.url.orEmpty()) {
        // A sample of the previous page's pixels would outrank the theme-color of the new one.
        if (paintedToken != navigationToken) return
        EdgeColorSampler.sample(view, url) { hooks.onThemeColorsDetected(tabId, it.top, it.bottom, true) }
    }

    /**
     * Injects the autoconsent script once per page, after the document finished loading (an
     * injection from onPageStarted can still run in the previous document). The cosmetic
     * bootstrap is registered for every document by ContentBlockingSetup and has no late
     * fallback. Security-challenge pages get nothing.
     */
    private fun injectPageScripts(webView: WebView, url: String, title: String) {
        if (isSecurityChallengePage(url, title)) return
        if ((hooks.isAutoConsentEnabled ?: hooks.isAdBlockerEnabled).invoke()) {
            AdBlockerScript.injectAutoConsent(webView)
        }
    }

    fun extractThemeColor(
        webView: WebView,
        isPageStarted: Boolean = false,
    ) {
        // A site with a fixed bar colour never takes the page's theme-color.
        val isDark = hooks.isDarkTheme?.invoke() ?: false
        val fixedBar = SiteThemeOverride.barColor(webView.url.orEmpty(), isDark)
        if (fixedBar != null) {
            hooks.onThemeColorsDetected(tabId, fixedBar, fixedBar, false)
            return
        }
        val js = ThemeColorScript.build(isPageStarted)
        webView.evaluateJavascript(js) { rawResult ->
            parseCssColor(rawResult)?.let { hooks.onThemeColorDetected(tabId, it) }
        }
    }

    override fun doUpdateVisitedHistory(
        view: WebView?,
        url: String?,
        isReload: Boolean,
    ) {
        super.doUpdateVisitedHistory(view, url, isReload)
        val validUrl = url.orEmpty()
        if (validUrl.isNotBlank() && validUrl != "about:blank") {
            (view as? NestedWebView)?.loadedUrl = validUrl
            hooks.onPageStarted(tabId, validUrl)
            // Only a same-document (history API) navigation already has its own title here and
            // no onPageStarted of its own to offer an app; a cross-document one still reports the
            // previous page's title. Its onPageStarted may
            // come just before or after this callback, so decide once both have run.
            view?.post {
                val crossDocument = navigationState == NavigationState.STARTED && startedUrl == validUrl
                if (crossDocument) return@post
                externalNavigation.checkExternalAppOffer(view, validUrl)
                val title = view.title
                if (!title.isNullOrBlank() && validUrl != blockPageUrl) hooks.onTitleReceived?.invoke(tabId, title)
            }
        }
        view?.let { wv ->
            hooks.onNavigationStateChanged(tabId, wv.canGoBackPastBlockPages(), wv.canGoForward())
        }
    }

    companion object {
        /** onPageFinished normally follows 100% progress within a few ms. */
        private const val SYNTHESIZED_FINISH_DELAY_MS = 300L

        /** How long after a tap later main-frame hops still count as part of that tap. */
        private const val GESTURE_CHAIN_WINDOW_MS = 3_000L

        /**
         * Loads [url] into [webView], routing custom schemes and intent URLs through the
         * configured [JestkWebViewClient] when applicable.
         */
        fun loadUrlOrHandleExternal(
            webView: WebView,
            url: String,
        ) {
            val client = webView.webViewClient as? JestkWebViewClient
            val handledAsExternal =
                client != null &&
                    !isWebUrl(url) &&
                    client.handleExternalNavigation(webView, url)
            if (!handledAsExternal) {
                webView.loadUrl(url)
            }
        }

        fun isWebUrl(url: String): Boolean {
            val scheme =
                try {
                    android.net.Uri
                        .parse(url)
                        .scheme
                        ?.lowercase()
                } catch (t: Throwable) {
                    null
                }
            return scheme == "http" || scheme == "https"
        }

        /** A URL WebView hands to another app and never shows itself. */
        private fun isAppLink(url: String): Boolean {
            val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull() ?: return false
            return !isWebUrl(url) && scheme !in ExternalAppResolver.INTERNAL_SCHEMES && !scheme.startsWith("chrome")
        }

        fun isHttpUrl(url: String): Boolean = UrlSecurityUtils.isHttpUrl(url)

        /**
         * Cloudflare serves its "Just a moment..." interstitial on the protected site's own
         * domain, so a host allowlist alone does not recognise it.
         */
        internal fun isSecurityChallengePage(url: String, title: String?): Boolean {
            val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
            return AdBlockerEngine.isAllowlistedAuthDomain(host) ||
                url.contains("/cdn-cgi/challenge-platform", ignoreCase = true) ||
                title?.trim().equals("Just a moment...", ignoreCase = true)
        }

        fun extractHost(url: String): String = UrlSecurityUtils.extractHost(url)
    }
}
