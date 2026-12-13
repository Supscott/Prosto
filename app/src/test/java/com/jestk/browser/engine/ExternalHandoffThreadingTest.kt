package com.jestk.browser.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** App handoffs are resolved off the UI thread and once per navigation (PRO-430). */
@RunWith(RobolectricTestRunner::class)
class ExternalHandoffThreadingTest {
    private lateinit var context: Context
    private lateinit var webView: WebView
    private val queued = mutableListOf<Runnable>()
    private var lookups = 0
    private var offers = 0
    private val finished = mutableListOf<String>()
    private val cancelled = mutableListOf<PageUnderneath?>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Attached, so that View.post runs.
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        webView = WebView(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(webView) })
    }

    private fun client() = JestkWebViewClient(
        tabId = "tab_1",
        hooks = WebViewClientHooks(
            isAdBlockerEnabled = { false },
            onPageStarted = { _, _ -> },
            onPageFinished = { _, url, _ -> finished += url },
            onNavigationStateChanged = { _, _, _ -> },
            onSnapshotReady = { _, _ -> },
            onExternalAppOffered = { _, _, _ -> offers++ },
            onAppLinkCancelled = { _, page -> cancelled += page },
        ),
        externalAppExecutor = {
            lookups++
            queued += it
        },
    )

    private fun runLookups() {
        while (queued.isNotEmpty()) queued.removeAt(0).run()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun tap(url: String) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = true
        override fun isRedirect() = false
        override fun hasGesture() = true
        override fun getMethod() = "GET"
        override fun getRequestHeaders(): Map<String, String> = emptyMap()
    }

    private fun installDialer() {
        val component = ComponentName("com.example.dialer", "com.example.dialer.Dial")
        val pm = shadowOf(context.packageManager)
        pm.addActivityIfNotPresent(component)
        pm.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_DIAL).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("tel")
            },
        )
    }

    private val fallback = "https://example.com/get-the-app"
    private val intentWithFallback =
        "intent://x#Intent;scheme=nosuchapp;S.browser_fallback_url=${Uri.encode(fallback)};end"

    @Test
    fun nonWebTap_stopsTheNavigation_andLooksTheAppUpLater() {
        installDialer()
        val client = client()

        assertThat(client.shouldOverrideUrlLoading(webView, tap("tel:5551234"))).isTrue()
        assertThat(lookups).isEqualTo(1)
        assertThat(offers).isEqualTo(0)

        runLookups()

        assertThat(offers).isEqualTo(1)
    }

    @Test
    fun schemeNoAppHandles_leavesThePageAlone() {
        val client = client()

        assertThat(client.shouldOverrideUrlLoading(webView, tap("foo-unknown://x"))).isTrue()
        runLookups()

        assertThat(offers).isEqualTo(0)
        assertThat(shadowOf(webView).lastLoadedUrl).isNull()
    }

    @Test
    fun internalSchemes_areLeftToTheWebView_withoutALookup() {
        val client = client()

        listOf("about:blank", "data:text/html,x", "blob:https://example.com/1", "content://a/b", "file:///x").forEach {
            assertThat(client.handleExternalNavigation(webView, it)).isFalse()
        }
        assertThat(lookups).isEqualTo(0)
    }

    @Test
    fun fallbackPage_isLoadedWhileTheTabStaysOnThePage() {
        val client = client()

        client.shouldOverrideUrlLoading(webView, tap(intentWithFallback))
        runLookups()

        assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo(fallback)
    }

    @Test
    fun fallbackPage_survivesTheFinishOfTheCancelledRedirect() {
        val client = client()

        client.shouldOverrideUrlLoading(webView, tap(intentWithFallback))
        // A server redirect to the app link: WebView reports it finished, though it never started.
        client.onPageFinished(webView, "intent://x")
        runLookups()

        assertThat(shadowOf(webView).lastLoadedUrl).isEqualTo(fallback)
    }

    @Test
    fun cancelledRedirect_isNotAFinishedPage_andIsReported() {
        val client = client()

        client.shouldOverrideUrlLoading(webView, tap("foo-unknown://x"))
        client.onPageFinished(webView, "foo-unknown://x")
        runLookups()

        assertThat(finished).isEmpty()
        assertThat(cancelled).containsExactly(null)
    }

    @Test
    fun appLinkWithAFallbackPage_isNotReportedCancelled() {
        val client = client()

        client.shouldOverrideUrlLoading(webView, tap(intentWithFallback))
        runLookups()

        assertThat(cancelled).isEmpty()
    }

    @Test
    fun lateFallbackPage_isDroppedAfterTheUserMovedOn() {
        val client = client()

        client.shouldOverrideUrlLoading(webView, tap(intentWithFallback))
        client.onPageStarted(webView, "https://other.example/", null)
        runLookups()

        assertThat(shadowOf(webView).lastLoadedUrl).isNull()
    }

    @Test
    fun documentLoad_looksTheAppUpOnce_whateverTheCallbackOrder() {
        val client = client()

        client.onPageStarted(webView, "https://example.com/a", null)
        client.doUpdateVisitedHistory(webView, "https://example.com/a", false)
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(lookups).isEqualTo(1)

        client.doUpdateVisitedHistory(webView, "https://example.com/b", false)
        client.onPageStarted(webView, "https://example.com/b", null)
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(lookups).isEqualTo(2)
    }

    @Test
    fun sameDocumentNavigation_getsItsOwnLookup() {
        val client = client()

        client.onPageStarted(webView, "https://example.com/a", null)
        client.onPageFinished(webView, "https://example.com/a")
        client.doUpdateVisitedHistory(webView, "https://example.com/a#more", false)
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(lookups).isEqualTo(2)
    }

    @Test
    fun browserInstalledLater_isNotOfferedAsAnApp() {
        val pm = context.packageManager
        assertThat(ExternalAppResolver.getGenericBrowserPackages(pm, context.packageName))
            .doesNotContain("com.example.browser")

        val component = ComponentName("com.example.browser", "com.example.browser.Main")
        shadowOf(pm).addActivityIfNotPresent(component)
        shadowOf(pm).addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
            },
        )

        assertThat(ExternalAppResolver.getGenericBrowserPackages(pm, context.packageName))
            .contains("com.example.browser")
    }
}
