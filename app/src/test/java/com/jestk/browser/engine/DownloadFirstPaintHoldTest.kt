package com.jestk.browser.engine

import android.app.Activity
import android.webkit.WebView
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The first-paint hold of a recreated tab whose load becomes a download (PRO-349). */
@RunWith(RobolectricTestRunner::class)
class DownloadFirstPaintHoldTest {
    private val tabId = "restored"
    private val page = "https://example.com/"
    private val file = "https://example.com/file.zip"
    private lateinit var activity: Activity
    private lateinit var pool: WebViewPool
    private lateinit var webView: NestedWebView
    private lateinit var client: JestkWebViewClient

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        pool = WebViewPool(activity)
        // Marks the hold, as for any new WebView.
        webView = pool.getOrCreateWebView(tabId, activity) as NestedWebView
        client = JestkWebViewClient(
            tabId = tabId,
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onFirstVisibleFrame = { pool.markFirstPaint(it) },
            ),
        )
    }

    @After
    fun tearDown() {
        pool.clearAll()
        WebViewStateStore.deleteAll()
    }

    private fun holds() = tabId in pool.awaitingFirstPaintTabIds.value

    /** The saved history with [page] is restored into the new WebView, which is asked for [url]. */
    private fun recreate(url: String) {
        val old = NestedWebView(activity)
        shadowOf(old as WebView).pushEntryToHistory(page)
        WebViewStateStore.save(tabId, old)
        if (!pool.restoreSavedState(tabId, webView, url)) webView.loadUrl(url)
    }

    private fun download() =
        shadowOf(webView as WebView).downloadListener.onDownloadStart(file, "ua", null, "application/zip", 10L)

    private fun reloads() = shadowOf(webView as WebView).reloadInvocations

    @Test
    fun theReplacingDownloadLoadsTheRestoredPageAndItsCommitEndsTheHold() {
        recreate(file)

        download()

        assertThat(reloads()).isEqualTo(1)
        assertThat(webView.loadedUrl).isEqualTo(page)
        assertThat(holds()).isTrue()

        client.onPageCommitVisible(webView, page)

        assertThat(holds()).isFalse()
        assertThat(webView.unshownRestoredUrl).isNull()
    }

    @Test
    fun aRestoredPageThatIsItselfADownloadIsNotReloadedAgain() {
        recreate(file)
        download()

        download()

        assertThat(reloads()).isEqualTo(1)
        assertThat(holds()).isFalse()
    }

    @Test
    fun withNoUnshownRestoredPageTheHoldEndsAtOnce() {
        webView.loadUrl(file)
        assertThat(holds()).isTrue()

        download()

        assertThat(holds()).isFalse()
        assertThat(reloads()).isEqualTo(0)
    }

    @Test
    fun aNormalRecreateHoldsUntilTheCommit() {
        recreate(page)
        assertThat(holds()).isTrue()

        client.onPageCommitVisible(webView, page)

        assertThat(holds()).isFalse()
        assertThat(reloads()).isEqualTo(0)
    }

    @Test
    fun aDownloadFromAPaintedPageChangesNothing() {
        recreate(page)
        client.onPageCommitVisible(webView, page)
        var asked = false
        pool.onHomeHoldDownload = { asked = true; false }

        download()

        assertThat(asked).isFalse()
        assertThat(reloads()).isEqualTo(0)
    }
}
