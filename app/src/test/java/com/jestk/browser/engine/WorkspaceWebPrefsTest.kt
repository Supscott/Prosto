package com.jestk.browser.engine

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.webkit.UserAgentMetadata
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** PRO-444: the pool gives every WebView the switches of its tab's workspace. */
@RunWith(RobolectricTestRunner::class)
class WorkspaceWebPrefsTest {
    private lateinit var activity: Activity
    private lateinit var pool: WebViewPool

    private val desktopNoJs = WebPrefs(javaScript = false, desktopUa = true)

    @Before
    fun setUp() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        pool = WebViewPool(appContext)
    }

    @After
    fun tearDown() {
        pool.clearAll()
        WebViewStateStore.deleteAll()
    }

    private fun mobileUa(): String = UserAgentSanitizer.sanitize(WebView(activity).settings.userAgentString)

    private fun assertDesktopWithoutJs(webView: WebView) {
        assertThat(webView.settings.javaScriptEnabled).isFalse()
        assertThat(webView.settings.userAgentString).isEqualTo(UserAgentSanitizer.desktop(mobileUa()))
        assertThat(webView.settings.userAgentString).contains("X11; Linux x86_64")
    }

    @Test
    fun desktopUserAgentIsChromeOnLinux() {
        val mobile = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/130.0.0.0 Mobile Safari/537.36"

        assertThat(UserAgentSanitizer.desktop(mobile)).isEqualTo(
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36",
        )
    }

    @Test
    fun newWebViewGetsTheValues() {
        assertDesktopWithoutJs(pool.getOrCreateWebView("t", activity, webPrefs = desktopNoJs))
    }

    @Test
    fun defaultValuesKeepTheMobileUserAgentByteForByte() {
        val webView = pool.getOrCreateWebView("t", activity, webPrefs = WebPrefs())

        assertThat(webView.settings.javaScriptEnabled).isTrue()
        assertThat(webView.settings.userAgentString).isEqualTo(mobileUa())

        pool.getOrCreateWebView("t", activity, webPrefs = desktopNoJs)
        pool.getOrCreateWebView("t", activity, webPrefs = WebPrefs())

        assertThat(webView.settings.javaScriptEnabled).isTrue()
        assertThat(webView.settings.userAgentString).isEqualTo(mobileUa())
    }

    @Test
    fun adoptedSpareGetsTheValues() {
        var built = 0
        pool.isUserAgentMetadataSupported = { true }
        pool.userAgentMetadataGetter = { built++; null }
        pool.userAgentMetadataApplier = { _, _ -> }
        pool.warmUp(activity, "work")
        // Robolectric runs idle handlers only after it has dispatched a message.
        Handler(Looper.getMainLooper()).post {}
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(built).isEqualTo(1)

        val webView = pool.getOrCreateWebView("t", activity, profileName = "work", webPrefs = desktopNoJs)

        assertThat(built).isEqualTo(1)
        assertDesktopWithoutJs(webView)
    }

    @Test
    fun popupGetsTheValuesOfItsOpenersWorkspace() {
        WindowTransportHandler.gate = WindowTransportHandler.newGate()
        val transport = WebView(activity).WebViewTransport()
        val message = Handler(Looper.getMainLooper()).obtainMessage().also { it.obj = transport }

        WindowTransportHandler.handleCreateWindow(
            resultMsg = message,
            context = activity,
            webViewPool = pool,
            openerUrl = "https://news.example.org/",
            webPrefs = desktopNoJs,
        ) {}

        val popup = checkNotNull(transport.webView)
        assertDesktopWithoutJs(popup)
        WindowTransportHandler.releasePopup(popup.tag as String)
    }

    @Test
    fun otherValuesOnTheNextAttachReloadThePage() {
        val webView = pool.getOrCreateWebView("t", activity, profileName = "incognito-0", webPrefs = WebPrefs())
        webView.loadUrl("https://example.com/")

        pool.getOrCreateWebView("t", activity, profileName = "incognito-0", webPrefs = WebPrefs())
        pool.getOrCreateWebView("t", activity, profileName = "incognito-0")
        assertThat(shadowOf(webView).reloadInvocations).isEqualTo(0)

        val attached = pool.getOrCreateWebView("t", activity, profileName = "incognito-0", webPrefs = desktopNoJs)

        assertThat(attached).isSameInstanceAs(webView)
        assertDesktopWithoutJs(webView)
        assertThat(shadowOf(webView).reloadInvocations).isEqualTo(1)
    }

    @Test
    fun savedValuesReloadLiveTabsAndMarkTheUnloadedOnes() {
        val live = pool.getOrCreateWebView("live", activity)
        live.loadUrl("https://example.com/")
        val blank = pool.getOrCreateWebView("blank", activity)

        pool.applyTabWebPrefs(listOf("live", "blank", "unloaded").associateWith { desktopNoJs })
        shadowOf(Looper.getMainLooper()).idle()

        assertDesktopWithoutJs(live)
        assertThat(shadowOf(live).reloadInvocations).isEqualTo(1)
        assertDesktopWithoutJs(blank)
        assertThat(shadowOf(blank).reloadInvocations).isEqualTo(0)
        assertThat(pool.getWebView("unloaded")).isNull()
        assertThat(WebViewStateStore.takeReloadPending("unloaded")).isTrue()
        assertThat(WebViewStateStore.takeReloadPending("live")).isFalse()
    }

    @Test
    fun desktopMetadataChangesOnlyThePlatform() {
        val native = UserAgentMetadataProvider.buildFallbackMetadata(
            userAgent = "Mozilla/5.0 (Linux; Android 14) Chrome/131.0.1.2 Mobile",
            deviceModel = "Pixel",
        )
        var applied: UserAgentMetadata? = null
        pool.isUserAgentMetadataSupported = { true }
        pool.userAgentMetadataGetter = { native }
        pool.userAgentMetadataApplier = { _, metadata -> applied = metadata }

        pool.getOrCreateWebView("t", activity)
        val mobile = applied!!
        pool.getOrCreateWebView("t", activity, webPrefs = WebPrefs(desktopUa = true))
        val desktop = applied!!

        assertThat(desktop.isMobile).isFalse()
        assertThat(desktop.platform).isEqualTo("Linux")
        assertThat(desktop.model).isEmpty()
        assertThat(desktop.brandVersionList).isEqualTo(mobile.brandVersionList)
        assertThat(desktop.fullVersion).isEqualTo(mobile.fullVersion)

        pool.getOrCreateWebView("t", activity, webPrefs = WebPrefs())
        assertThat(applied).isEqualTo(mobile)
    }

    @Test
    fun incognitoTabsFollowTheirWorkspaceNotTheirProfile() {
        val work = Workspace.DEFAULT_WORK.copy(webPrefs = desktopNoJs)
        val workspaces = listOf(Workspace.DEFAULT_PERSONAL, work)

        assertThat(webPrefsFor(null, workspaces, work.id)).isEqualTo(desktopNoJs)
        assertThat(webPrefsFor(null, workspaces, Workspace.DEFAULT_PERSONAL_ID)).isEqualTo(WebPrefs())
        assertThat(webPrefsFor(null, workspaces, "ghost")).isEqualTo(WebPrefs())
    }

    @Test
    fun aTabsOwnSwitchWinsOverItsWorkspaces() {
        val work = Workspace.DEFAULT_WORK.copy(webPrefs = desktopNoJs)
        val tab = Tab(id = "t", workspaceId = work.id, javaScriptOverride = true)

        assertThat(webPrefsFor(tab, listOf(work), work.id)).isEqualTo(WebPrefs(javaScript = true, desktopUa = true))
    }
}
