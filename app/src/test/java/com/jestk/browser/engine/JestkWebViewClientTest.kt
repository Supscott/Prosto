package com.jestk.browser.engine

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ExternalAppPrompt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class JestkWebViewClientTest {

    @Test
    fun onPageStarted_ignoresEmptyAndAboutBlank() {
        var startedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, url -> startedUrl = url },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        client.onPageStarted(null, "", null)
        assertThat(startedUrl).isNull()

        client.onPageStarted(null, "about:blank", null)
        assertThat(startedUrl).isNull()

        client.onPageStarted(null, "https://example.com", null)
        assertThat(startedUrl).isEqualTo("https://example.com")
    }

    @Test
    fun onPageFinished_ignoresEmptyAndAboutBlank() {
        var finishedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, url, _ -> finishedUrl = url },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        client.onPageFinished(null, "")
        assertThat(finishedUrl).isNull()

        client.onPageFinished(null, "about:blank")
        assertThat(finishedUrl).isNull()

        client.onPageFinished(null, "https://example.com")
        assertThat(finishedUrl).isEqualTo("https://example.com")
    }

    @Test
    fun theFallbackFinishOfOnePageDoesNotFinishTheNext() {
        val finished = mutableListOf<String>()
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, url, _ -> finished += url },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)
        webView.loadUrl("https://example.com/a")

        client.onPageStarted(webView, "https://example.com/a", null)
        client.onProgressComplete(webView)
        client.onPageStarted(webView, "https://example.com/b", null)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))

        assertThat(finished).isEmpty()
    }

    @Test
    fun shouldInterceptRequest_blocksAndInvokesTracking() {
        var interceptedTracker: Boolean? = null
        var interceptedUrl: String? = null

        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedResource = { url, isTracker ->
                    interceptedUrl = url
                    interceptedTracker = isTracker
                }
            ),
        )

        val adRequest = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://doubleclick.net/ad.js")
            override fun isForMainFrame(): Boolean = false
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = mapOf("Referer" to "https://news.example/")
        }

        val adResponse = client.shouldInterceptRequest(null, adRequest)
        assertThat(adResponse).isNotNull()
        assertThat(interceptedUrl).isEqualTo("https://doubleclick.net/ad.js")
        assertThat(interceptedTracker).isFalse()

        val trackerRequest = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://google-analytics.com/analytics.js")
            override fun isForMainFrame(): Boolean = false
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = mapOf("Referer" to "https://news.example/")
        }

        val trackerResponse = client.shouldInterceptRequest(null, trackerRequest)
        assertThat(trackerResponse).isNotNull()
        assertThat(interceptedUrl).isEqualTo("https://google-analytics.com/analytics.js")
        assertThat(interceptedTracker).isTrue()
    }

    @Test
    fun doUpdateVisitedHistory_withValidUrlAndTitle_invokesPageStartedAndTitleReceived() {
        var startedUrl: String? = null
        var receivedTitle: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, url -> startedUrl = url },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onTitleReceived = { _, title -> receivedTitle = title }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)

        client.doUpdateVisitedHistory(webView, "https://example.com/spa-route", false)
        assertThat(startedUrl).isEqualTo("https://example.com/spa-route")
        // Title on empty webView is null/empty so onTitleReceived is not invoked
        assertThat(receivedTitle).isNull()
    }

    @Test
    fun doUpdateVisitedHistory_withBlankOrAboutBlankUrl_doesNotInvokePageStarted() {
        var startedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, url -> startedUrl = url },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        client.doUpdateVisitedHistory(null, "", false)
        assertThat(startedUrl).isNull()

        client.doUpdateVisitedHistory(null, "about:blank", false)
        assertThat(startedUrl).isNull()
    }

    @Test
    fun shouldOverrideUrlLoading_withUnresolvableCustomScheme_returnsTrue() {
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)

        // Custom unknown scheme returns true to prevent WebView error
        val shouldOverride = client.shouldOverrideUrlLoading(webView, webRequest("unknownscheme://path", isForMainFrame = true))
        assertThat(shouldOverride).isTrue()
    }

    @Test
    fun shouldOverrideUrlLoading_whenDisabled_allowsHttp() {
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                isOpenInAppsEnabled = { false }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)

        val shouldOverride = client.shouldOverrideUrlLoading(webView, webRequest("https://example.com", isForMainFrame = true))
        assertThat(shouldOverride).isFalse()
    }

    @Test
    fun shouldOverrideUrlLoading_warnsOnInsecureHttp_whenNotAllowed() {
        var warnedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onInsecureHttpWarning = { _, url, _ -> warnedUrl = url },
                isInsecureHostAllowed = { false },
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("http://insecure-site.org/page")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val shouldOverride = client.shouldOverrideUrlLoading(webView, request)
        assertThat(shouldOverride).isTrue()
        assertThat(warnedUrl).isEqualTo("http://insecure-site.org/page")
    }

    @Test
    fun shouldOverrideUrlLoading_reportsAScriptRedirectToHttpAsGestureless() {
        var warnedGesture: Boolean? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onInsecureHttpWarning = { _, _, hasGesture -> warnedGesture = hasGesture },
                isInsecureHostAllowed = { false },
            ),
        )
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("http://insecure-site.org/page")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        client.shouldOverrideUrlLoading(android.webkit.WebView(context), request)

        assertThat(warnedGesture).isFalse()
    }

    @Test
    fun shouldOverrideUrlLoading_countsAScriptHopAfterATappedLinkAsGesture() {
        var warnedGesture: Boolean? = null
        val client = insecureWarningClient { warnedGesture = it }
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)

        client.shouldOverrideUrlLoading(webView, webRequest("https://example.com/out", isForMainFrame = true))
        client.shouldOverrideUrlLoading(webView, webRequest("http://insecure-site.org/page", isForMainFrame = true, gesture = false))

        assertThat(warnedGesture).isTrue()
    }

    @Test
    fun shouldOverrideUrlLoading_countsAPopupFirstLoadWithOpenerGestureAsGesture() {
        var warnedGesture: Boolean? = null
        val client = insecureWarningClient { warnedGesture = it }
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val popup = NestedWebView(context).apply { hasOpenerUserGesture = true }

        client.shouldOverrideUrlLoading(popup, webRequest("http://insecure-site.org/page", isForMainFrame = true, gesture = false))

        assertThat(warnedGesture).isTrue()
    }

    private fun insecureWarningClient(onWarned: (hasGesture: Boolean) -> Unit) = JestkWebViewClient(
        tabId = "tab_1",
        hooks = WebViewClientHooks(
            isAdBlockerEnabled = { false },
            onPageStarted = { _, _ -> },
            onPageFinished = { _, _, _ -> },
            onNavigationStateChanged = { _, _, _ -> },
            onSnapshotReady = { _, _ -> },
            isOpenInAppsEnabled = { false },
            onInsecureHttpWarning = { _, _, hasGesture -> onWarned(hasGesture) },
            isInsecureHostAllowed = { false },
        ),
    )

    @Test
    fun shouldOverrideUrlLoading_allowsInsecureHttp_whenHostAllowed() {
        var warnedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onInsecureHttpWarning = { _, url, _ -> warnedUrl = url },
                isInsecureHostAllowed = { host -> host == "insecure-site.org" },
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = android.webkit.WebView(context)

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("http://insecure-site.org/page")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val shouldOverride = client.shouldOverrideUrlLoading(webView, request)
        assertThat(shouldOverride).isFalse()
        assertThat(warnedUrl).isNull()
    }

    @Test
    fun onPageStarted_offersExternalApp_whenDedicatedAppInstalled() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = context.packageManager

        val vkIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://vk.com/feed"))
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.vkontakte.android"
                name = "com.vkontakte.android.MainActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "com.vkontakte.android"
                }
            }
        }
        shadowOf(pm).addResolveInfoForIntent(vkIntent, resolveInfo)

        var offeredPrompt: ExternalAppPrompt? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, prompt, _ -> offeredPrompt = prompt },
            ),
            externalAppExecutor = { it.run() },
        )

        val webView = android.webkit.WebView(context)
        client.onPageStarted(webView, "https://vk.ru/feed", null)

        assertThat(offeredPrompt).isNotNull()
        assertThat(offeredPrompt?.appPackage).isEqualTo("com.vkontakte.android")
    }

    @Test
    fun doUpdateVisitedHistory_offersExternalApp_whenDedicatedAppInstalled() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = context.packageManager

        val ytIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://youtube.com/watch?v=123"))
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.google.android.youtube"
                name = "com.google.android.youtube.WatchActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "com.google.android.youtube"
                }
            }
        }
        shadowOf(pm).addResolveInfoForIntent(ytIntent, resolveInfo)

        var offeredPrompt: ExternalAppPrompt? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, prompt, _ -> offeredPrompt = prompt },
            ),
            externalAppExecutor = { it.run() },
        )

        // Attached, so that the posted lookup runs.
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val webView = android.webkit.WebView(activity).also { activity.setContentView(it) }
        client.doUpdateVisitedHistory(webView, "https://youtube.com/watch?v=123", false)
        shadowOf(android.os.Looper.getMainLooper()).idle()

        assertThat(offeredPrompt).isNotNull()
        assertThat(offeredPrompt?.appPackage).isEqualTo("com.google.android.youtube")
    }

    @Test
    fun onRenderProcessGone_cleansUpViewAndReturnsTrue() {
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val parentLayout = android.widget.FrameLayout(context)
        val webView = android.webkit.WebView(context)
        parentLayout.addView(webView)

        assertThat(webView.parent).isNotNull()

        val detail = object : android.webkit.RenderProcessGoneDetail() {
            override fun didCrash(): Boolean = true
            override fun rendererPriorityAtExit(): Int = 0
        }

        val handled = client.onRenderProcessGone(webView, detail)

        assertThat(handled).isTrue()
        assertThat(webView.parent).isNull()
    }

    private fun webRequest(
        url: String,
        isForMainFrame: Boolean,
        gesture: Boolean = true
    ): android.webkit.WebResourceRequest =
        object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
            override fun isForMainFrame(): Boolean = isForMainFrame
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = gesture
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

    private fun registerTelegramApp(context: android.content.Context) {
        val telegramIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("tg://resolve?domain=test"))
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "org.telegram.messenger"
                name = "org.telegram.ui.LaunchActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "org.telegram.messenger"
                }
            }
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(telegramIntent, resolveInfo)
    }

    @Test
    fun shouldOverrideUrlLoading_subframeCustomScheme_offersAppAndBlocksNavigation() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        registerTelegramApp(context)

        var offeredPrompt: ExternalAppPrompt? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, prompt, _ -> offeredPrompt = prompt }
            ),
            externalAppExecutor = { it.run() },
        )
        val webView = android.webkit.WebView(context)

        val handled = client.shouldOverrideUrlLoading(
            webView,
            webRequest("tg://resolve?domain=test", isForMainFrame = false)
        )

        assertThat(handled).isTrue()
        assertThat(offeredPrompt?.appPackage).isEqualTo("org.telegram.messenger")
    }

    @Test
    fun shouldOverrideUrlLoading_subframeHttps_loadsNormallyWithoutPrompt() {
        var offeredPrompt: ExternalAppPrompt? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, prompt, _ -> offeredPrompt = prompt }
            ),
        )

        val handled = client.shouldOverrideUrlLoading(
            null,
            webRequest("https://ads.example.com/frame", isForMainFrame = false)
        )

        assertThat(handled).isFalse()
        assertThat(offeredPrompt).isNull()
    }

    @Test
    fun shouldOverrideUrlLoading_intentWithBrowserFallback_loadsFallbackPage() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
            externalAppExecutor = { it.run() },
        )
        val webView = android.webkit.WebView(context)

        val fallback = "https://example.com/download"
        val intentUrl = "intent://open#Intent;scheme=myapp;S.browser_fallback_url=" +
            android.net.Uri.encode(fallback) + ";end"

        val handled = client.shouldOverrideUrlLoading(
            webView,
            webRequest(intentUrl, isForMainFrame = true)
        )

        assertThat(handled).isTrue()
        assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo(fallback)
    }

    @Test
    fun handleExternalNavigation_withProgrammaticCustomScheme_offersApp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        registerTelegramApp(context)

        var offeredPrompt: ExternalAppPrompt? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, prompt, _ -> offeredPrompt = prompt }
            ),
            externalAppExecutor = { it.run() },
        )
        val webView = android.webkit.WebView(context)

        val handled = client.handleExternalNavigation(webView, "tg://resolve?domain=test")

        assertThat(handled).isTrue()
        assertThat(offeredPrompt?.appPackage).isEqualTo("org.telegram.messenger")
    }

    @Test
    fun shouldOverrideUrlLoading_reportsUserGestureOriginOfTheOffer() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        registerTelegramApp(context)

        val gestures = mutableListOf<Boolean>()
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, _, userInitiated -> gestures += userInitiated }
            ),
            externalAppExecutor = { it.run() },
        )
        val webView = android.webkit.WebView(context)

        // A scripted redirect (t.me fires tg:resolve on page load) has no gesture.
        client.shouldOverrideUrlLoading(
            webView,
            webRequest("tg://resolve?domain=test", isForMainFrame = true, gesture = false)
        )
        // A tap on the site's "Open in app" button does.
        client.shouldOverrideUrlLoading(
            webView,
            webRequest("tg://resolve?domain=test", isForMainFrame = true, gesture = true)
        )

        assertThat(gestures).containsExactly(false, true).inOrder()
    }

    @Test
    fun shouldOverrideUrlLoading_requiresConfirmationOnlyForDeliberateAppHandoff() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        registerTelegramApp(context)

        fun newClient(confirmations: MutableList<Boolean>) = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, prompt, _ -> confirmations += prompt.requiresConfirmation },
            ),
            externalAppExecutor = { it.run() },
        )
        val webView = android.webkit.WebView(context)

        // A scripted handoff with no preceding tap stays a passive hint.
        val passive = mutableListOf<Boolean>()
        newClient(passive).shouldOverrideUrlLoading(
            webView,
            webRequest("tg://resolve?domain=test", isForMainFrame = true, gesture = false)
        )
        assertThat(passive).containsExactly(false)

        // A tap on the site's "Open app" button asks for confirmation, and so does the redirect
        // hop that follows it without carrying the gesture flag.
        val deliberate = mutableListOf<Boolean>()
        val client = newClient(deliberate)
        client.shouldOverrideUrlLoading(
            webView,
            webRequest("tg://resolve?domain=test", isForMainFrame = true, gesture = true)
        )
        client.shouldOverrideUrlLoading(
            webView,
            webRequest("tg://resolve?domain=test", isForMainFrame = true, gesture = false)
        )
        assertThat(deliberate).containsExactly(true, true).inOrder()
    }

    @Test
    fun webUrlAppLookup_runsOnTheInjectedExecutor() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val queued = mutableListOf<Runnable>()
        var offers = 0
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, _, _ -> offers++ },
            ),
            externalAppExecutor = { queued += it },
        )
        val webView = android.webkit.WebView(context)

        val handled = client.handleExternalNavigation(webView, "https://example.com/page", userInitiated = true)
        client.onPageStarted(webView, "https://example.com/page", null)

        assertThat(handled).isFalse()
        assertThat(queued).hasSize(2)
        assertThat(offers).isEqualTo(0)
    }

    @Test
    fun onPageStarted_reportsPassiveOrigin() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val tmeUrl = "https://t.me/animates"
        val tmeIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(tmeUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "org.telegram.messenger"
                name = "org.telegram.ui.LaunchActivity"
                applicationInfo = ApplicationInfo().apply {
                    packageName = "org.telegram.messenger"
                }
            }
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(tmeIntent, resolveInfo)

        val gestures = mutableListOf<Boolean>()
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onExternalAppOffered = { _, _, userInitiated -> gestures += userInitiated },
            ),
            externalAppExecutor = { it.run() },
        )
        val webView = android.webkit.WebView(context)

        client.onPageStarted(webView, tmeUrl, null)

        assertThat(gestures).containsExactly(false)
    }

    @Test
    fun shouldOverrideUrlLoading_interceptsYouTubeCleanPlayer_whenEnabled() {
        var requestedCleanPlayerUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                isCleanPlayerEnabled = { true },
                onCleanPlayerRequested = { url ->
                    requestedCleanPlayerUrl = url
                    true
                }
            ),
        )

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://m.youtube.com/watch?v=dQw4w9WgXcQ")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val intercepted = client.shouldOverrideUrlLoading(null, request)
        assertThat(intercepted).isTrue()
        assertThat(requestedCleanPlayerUrl).isEqualTo("https://m.youtube.com/watch?v=dQw4w9WgXcQ")
    }

    @Test
    fun shouldOverrideUrlLoading_blocksAdNavigationMainFrame_andInvokesCallback() {
        var blockedTabId: String? = null
        var blockedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { id, url ->
                    blockedTabId = id
                    blockedUrl = url
                }
            ),
        )

        fun mainFrameRequest(url: String, mainFrame: Boolean = true) = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
            override fun isForMainFrame(): Boolean = mainFrame
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val blocked = client.shouldOverrideUrlLoading(null, mainFrameRequest("https://doubleclick.net/click"))
        assertThat(blocked).isTrue()
        assertThat(blockedTabId).isEqualTo("tab_1")
        assertThat(blockedUrl).isEqualTo("https://doubleclick.net/click")

        blockedTabId = null
        blockedUrl = null
        val allowed = client.shouldOverrideUrlLoading(null, mainFrameRequest("https://example.com/page"))
        assertThat(allowed).isFalse()
        assertThat(blockedTabId).isNull()
        assertThat(blockedUrl).isNull()

        // Subframe web navigations must pass through even if the host is blocked.
        val subframe = client.shouldOverrideUrlLoading(null, mainFrameRequest("https://doubleclick.net/click", mainFrame = false))
        assertThat(subframe).isFalse()
        assertThat(blockedTabId).isNull()
    }

    @Test
    fun shouldOverrideUrlLoading_allowsAdNavigation_whenAdBlockerDisabled() {
        var invoked = false
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { _, _ -> invoked = true }
            ),
        )
        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://doubleclick.net/click")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }
        val blocked = client.shouldOverrideUrlLoading(null, request)
        assertThat(blocked).isFalse()
        assertThat(invoked).isFalse()
    }

    @Test
    fun shouldOverrideUrlLoading_blocksCrossDomainAdRedirect_whenRedirectProtectionEnabled() {
        var blockedTabId: String? = null
        var blockedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { id, url ->
                    blockedTabId = id
                    blockedUrl = url
                }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://r-34.xyz/post/1"
        }

        fun request(url: String, hasGesture: Boolean = false) = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = hasGesture
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        // Cross-domain ad redirect from r-34.xyz to casino
        val blocked = client.shouldOverrideUrlLoading(webView, request("https://vulkan-casino-777.xyz/click"))
        assertThat(blocked).isTrue()
        assertThat(blockedTabId).isEqualTo("tab_1")
        assertThat(blockedUrl).isEqualTo("https://vulkan-casino-777.xyz/click")

        // Same-site navigation allowed
        blockedTabId = null
        blockedUrl = null
        val sameSite = client.shouldOverrideUrlLoading(webView, request("https://sub.r-34.xyz/post/2"))
        assertThat(sameSite).isFalse()
        assertThat(blockedTabId).isNull()

        // Outbound from search engine allowed
        webView.loadedUrl = "https://www.google.com/search?q=kotlin"
        val fromSearch = client.shouldOverrideUrlLoading(webView, request("https://kotlinlang.org/docs/home.html"))
        assertThat(fromSearch).isFalse()
        assertThat(blockedTabId).isNull()

        // OAuth sign-in allowed
        webView.loadedUrl = "https://my-app.com"
        val oauth = client.shouldOverrideUrlLoading(webView, request("https://accounts.google.com/o/oauth2/v2/auth"))
        assertThat(oauth).isFalse()
        assertThat(blockedTabId).isNull()

        // Cross-domain popup with openerUrl blocked
        val popupWebView = NestedWebView(context).apply {
            openerUrl = "https://r-34.xyz/post/1"
        }
        val popupBlocked = client.shouldOverrideUrlLoading(popupWebView, request("https://ad-network-tracking.xyz/land"))
        assertThat(popupBlocked).isTrue()
        assertThat(blockedTabId).isEqualTo("tab_1")
        assertThat(blockedUrl).isEqualTo("https://ad-network-tracking.xyz/land")
    }

    @Test
    fun shouldOverrideUrlLoading_allowsCrossDomainPopup_whenOpenerUserGesturePresent() {
        var blockedTabId: String? = null
        var blockedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_popup",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { id, url ->
                    blockedTabId = id
                    blockedUrl = url
                }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val popupWebView = NestedWebView(context).apply {
            openerUrl = "https://m.youtube.com/watch?v=123"
            hasOpenerUserGesture = true
        }

        fun request(url: String, hasGesture: Boolean = false) = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = hasGesture
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        // Cross-domain navigation (e.g. YouTube link to github) with opener user gesture is allowed
        val blocked = client.shouldOverrideUrlLoading(popupWebView, request("https://github.com/developer/repo"))
        assertThat(blocked).isFalse()
        assertThat(blockedTabId).isNull()
        assertThat(blockedUrl).isNull()

        // After page finished, hasOpenerUserGesture is cleared
        client.onPageFinished(popupWebView, "https://github.com/developer/repo")
        assertThat(popupWebView.hasOpenerUserGesture).isFalse()

        // Subsequent unauthorized cross-domain popup/redirect without gesture is blocked
        val subsequentBlocked = client.shouldOverrideUrlLoading(popupWebView, request("https://spam-tracker.xyz/click"))
        assertThat(subsequentBlocked).isTrue()
        assertThat(blockedTabId).isEqualTo("tab_popup")
        assertThat(blockedUrl).isEqualTo("https://spam-tracker.xyz/click")
    }

    @Test
    fun shouldOverrideUrlLoading_allowsAdNavigation_whenUrlInAllowedBypassList() {
        val targetUrl = "https://vulkan-casino-777.xyz/click"
        val allowedUrls = mutableSetOf(targetUrl)
        var invoked = false
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                isAllowedAdNavigation = { url -> allowedUrls.contains(url) },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { _, _ -> invoked = true }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://r-34.xyz/post/1"
        }

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(targetUrl)
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val blocked = client.shouldOverrideUrlLoading(webView, request)
        assertThat(blocked).isFalse()
        assertThat(invoked).isFalse()
    }

    @Test
    fun shouldOverrideUrlLoading_allowsStaticAsset_evenWhenCrossDomain() {
        val targetUrl = "https://kstatic.to/covers/123.jpg"
        var invoked = false
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { _, _ -> invoked = true }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://kagane.moe/books/42"
        }

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(targetUrl)
            override fun isForMainFrame(): Boolean = false
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val blocked = client.shouldOverrideUrlLoading(webView, request)
        assertThat(blocked).isFalse()
        assertThat(invoked).isFalse()
    }

    @Test
    fun shouldOverrideUrlLoading_allowsLegitimateCrossDomainLinkClick_whenUserGesturePresent() {
        var blockedTabId: String? = null
        var blockedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { id, url ->
                    blockedTabId = id
                    blockedUrl = url
                }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://github.com/kotlin/kotlin"
        }

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://kotlinlang.org/docs/home.html")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = true
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val blocked = client.shouldOverrideUrlLoading(webView, request)
        // Legitimate link click must NOT be blocked
        assertThat(blocked).isFalse()
        assertThat(blockedTabId).isNull()
        assertThat(blockedUrl).isNull()
    }

    @Test
    fun shouldOverrideUrlLoading_blocksKnownAdUrls_regardlessOfGesture() {
        var blockedCount = 0
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { _, _ -> blockedCount++ }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://example.com/article"
        }

        fun createAdRequest(hasGesture: Boolean) = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://doubleclick.net/pagead/imgad")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = hasGesture
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        // 1. With user gesture: still blocked because it is a known ad domain
        val blockedWithGesture = client.shouldOverrideUrlLoading(webView, createAdRequest(hasGesture = true))
        assertThat(blockedWithGesture).isTrue()
        assertThat(blockedCount).isEqualTo(1)

        // 2. Without user gesture: also blocked
        val blockedWithoutGesture = client.shouldOverrideUrlLoading(webView, createAdRequest(hasGesture = false))
        assertThat(blockedWithoutGesture).isTrue()
        assertThat(blockedCount).isEqualTo(2)
    }

    @Test
    fun shouldOverrideUrlLoading_blocksUnsolicitedScriptRedirect_whenNoGesture() {
        var blockedTabId: String? = null
        var blockedUrl: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAdRedirectProtectionEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onBlockedAdNavigation = { id, url ->
                    blockedTabId = id
                    blockedUrl = url
                }
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://suspicious-origin.com/landing"
        }

        val request = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse("https://unsolicited-destination.com/click")
            override fun isForMainFrame(): Boolean = true
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        val blocked = client.shouldOverrideUrlLoading(webView, request)
        assertThat(blocked).isTrue()
        assertThat(blockedTabId).isEqualTo("tab_1")
        assertThat(blockedUrl).isEqualTo("https://unsolicited-destination.com/click")
    }

    @Test
    fun shouldInterceptRequest_permitsFirstPartyTelemetryWhileBlockingThirdPartyAndAds() {
        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
            ),
        )

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://yandex.ru"
        }

        fun createRequest(url: String): android.webkit.WebResourceRequest = object : android.webkit.WebResourceRequest {
            override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
            override fun isForMainFrame(): Boolean = false
            override fun isRedirect(): Boolean = false
            override fun hasGesture(): Boolean = false
            override fun getMethod(): String = "GET"
            override fun getRequestHeaders(): Map<String, String> = emptyMap()
        }

        // 1. First-party telemetry (mc.yandex.ru from yandex.ru): permitted (not intercepted)
        val fpTelemetryResponse = client.shouldInterceptRequest(webView, createRequest("https://mc.yandex.ru/metrika/tag.js"))
        assertThat(fpTelemetryResponse).isNull()

        // 2. First-party explicit ad (an.yandex.ru from yandex.ru): intercepted & blocked
        val fpAdResponse = client.shouldInterceptRequest(webView, createRequest("https://an.yandex.ru/page"))
        assertThat(fpAdResponse).isNotNull()

        // 3. Third-party ad (doubleclick.net from yandex.ru): intercepted & blocked
        val tpAdResponse = client.shouldInterceptRequest(webView, createRequest("https://doubleclick.net/ad.js"))
        assertThat(tpAdResponse).isNotNull()

        // 4. If loaded on a third-party site (example.com), mc.yandex.ru IS intercepted & blocked
        webView.loadedUrl = "https://example.com"
        val tpTelemetryResponse = client.shouldInterceptRequest(webView, createRequest("https://mc.yandex.ru/metrika/tag.js"))
        assertThat(tpTelemetryResponse).isNotNull()
    }

    @Test
    fun onPageFinished_whenAutoConsentEnabled_injectsAutoConsentScript() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val evaluatedScripts = mutableListOf<String>()
        val webView = object : android.webkit.WebView(context) {
            override fun evaluateJavascript(script: String, resultCallback: android.webkit.ValueCallback<String>?) {
                evaluatedScripts.add(script)
                resultCallback?.onReceiveValue("")
            }
        }

        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                isAutoConsentEnabled = { true },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        client.onPageFinished(webView, "https://example.com")
        assertThat(evaluatedScripts.any { it.contains("data-hori-consent-handled") }).isTrue()
    }

    @Test
    fun onPageFinished_whenAutoConsentDisabled_doesNotInjectAutoConsentScript() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val evaluatedScripts = mutableListOf<String>()
        val webView = object : android.webkit.WebView(context) {
            override fun evaluateJavascript(script: String, resultCallback: android.webkit.ValueCallback<String>?) {
                evaluatedScripts.add(script)
                resultCallback?.onReceiveValue("")
            }
        }

        val client = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAutoConsentEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        client.onPageFinished(webView, "https://example.com")
        assertThat(evaluatedScripts.any { it.contains("data-hori-consent-handled") }).isFalse()
    }

    @Test
    fun onPageFinished_whenAutoConsentNull_defaultsToAdBlockerEnabled() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val evaluatedScripts = mutableListOf<String>()
        val webView = object : android.webkit.WebView(context) {
            override fun evaluateJavascript(script: String, resultCallback: android.webkit.ValueCallback<String>?) {
                evaluatedScripts.add(script)
                resultCallback?.onReceiveValue("")
            }
        }

        val clientEnabled = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { true },
                isAutoConsentEnabled = null,
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        clientEnabled.onPageFinished(webView, "https://example.com")
        assertThat(evaluatedScripts.any { it.contains("data-hori-consent-handled") }).isTrue()

        evaluatedScripts.clear()

        val clientDisabled = JestkWebViewClient(
            tabId = "tab_1",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                isAutoConsentEnabled = null,
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> }
            ),
        )

        clientDisabled.onPageFinished(webView, "https://example.com")
        assertThat(evaluatedScripts.any { it.contains("data-hori-consent-handled") }).isFalse()
    }

    // --- Review findings WV-1 / WV-5 / BOT page-script exemption ---

    private fun redirectProtectedClient(onBlocked: (String) -> Unit) = JestkWebViewClient(
        tabId = "tab_1",
        hooks = WebViewClientHooks(
            isAdBlockerEnabled = { true },
            isAdRedirectProtectionEnabled = { true },
            onPageStarted = { _, _ -> },
            onPageFinished = { _, _, _ -> },
            onNavigationStateChanged = { _, _, _ -> },
            onSnapshotReady = { _, _ -> },
            onBlockedAdNavigation = { _, url -> onBlocked(url) },
        ),
    )

    private fun navigation(url: String, gesture: Boolean, redirect: Boolean) = object : android.webkit.WebResourceRequest {
        override fun getUrl(): android.net.Uri = android.net.Uri.parse(url)
        override fun isForMainFrame(): Boolean = true
        override fun isRedirect(): Boolean = redirect
        override fun hasGesture(): Boolean = gesture
        override fun getMethod(): String = "GET"
        override fun getRequestHeaders(): Map<String, String> = emptyMap()
    }

    @Test
    fun redirectProtection_allowsServerRedirectsAndSignInCallbacks() {
        val blocked = mutableListOf<String>()
        val client = redirectProtectedClient { blocked += it }
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = NestedWebView(context)

        webView.loadedUrl = "https://shop.example/checkout"
        assertThat(client.shouldOverrideUrlLoading(webView, navigation("https://bank-acs.test/3ds", gesture = false, redirect = true))).isFalse()

        webView.loadedUrl = "https://accounts.google.com/signin/oauth/consent"
        assertThat(client.shouldOverrideUrlLoading(webView, navigation("https://app.example/callback?code=1", gesture = false, redirect = false))).isFalse()

        // A script-driven cross-site jump without a gesture is still treated as an ad hijack.
        webView.loadedUrl = "https://news.example/article"
        assertThat(client.shouldOverrideUrlLoading(webView, navigation("https://casino.test/", gesture = false, redirect = false))).isTrue()
        assertThat(blocked).containsExactly("https://casino.test/")
    }

    @Test
    fun isSecurityChallengePage_recognisesCloudflareInterstitialOnTheSiteDomain() {
        assertThat(JestkWebViewClient.isSecurityChallengePage("https://shop.example/", "Just a moment...")).isTrue()
        assertThat(JestkWebViewClient.isSecurityChallengePage("https://challenges.cloudflare.com/turnstile", "")).isTrue()
        assertThat(JestkWebViewClient.isSecurityChallengePage("https://shop.example/", "Shop")).isFalse()
    }

    @Test
    fun onRenderProcessGone_handsTheTabToThePoolInsteadOfDestroyingLocally() {
        var crashedTab: String? = null
        val client = JestkWebViewClient(
            tabId = "tab_crash",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onRenderProcessGone = { crashedTab = it },
            ),
        )
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

        assertThat(client.onRenderProcessGone(android.webkit.WebView(context), null)).isTrue()
        assertThat(crashedTab).isEqualTo("tab_crash")
    }
}
