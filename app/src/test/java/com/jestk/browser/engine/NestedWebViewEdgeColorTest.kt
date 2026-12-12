package com.jestk.browser.engine

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.webkit.WebView
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowWebView
import java.time.Duration

/** Robolectric never draws a page, so it never answers a visual state request by itself. */
@Implements(WebView::class)
class DrawnPageShadowWebView : ShadowWebView() {
    @Implementation
    protected fun postVisualStateCallback(requestId: Long, callback: WebView.VisualStateCallback) {
        callback.onComplete(requestId)
    }
}

/** From the WebView's touches, scrolls and loads to the colours its client reports. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(shadows = [DrawnPageShadowWebView::class])
class NestedWebViewEdgeColorTest {
    private data class Report(val top: Int?, val bottom: Int?, val isSampled: Boolean)

    private val pageColor = 0xFF2E7D32.toInt()
    private val reports = mutableListOf<Report>()
    private val themeAnswers = mutableListOf<Int?>()
    private lateinit var webView: NestedWebView
    private lateinit var client: JestkWebViewClient

    @Before
    fun setup() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        webView = NestedWebView(activity)
        activity.setContentView(webView)
        client = JestkWebViewClient(
            tabId = "tab",
            hooks = WebViewClientHooks(
                isAdBlockerEnabled = { false },
                onPageStarted = { _, _ -> },
                onPageFinished = { _, _, _ -> },
                onNavigationStateChanged = { _, _, _ -> },
                onSnapshotReady = { _, _ -> },
                onThemeColorDetected = { _, color -> themeAnswers.add(color) },
                onThemeColorsDetected = { _, top, bottom, isSampled -> reports.add(Report(top, bottom, isSampled)) },
            ),
        )
        webView.webViewClient = client
        advance(100)
        // Robolectric's WebView ignores layout(), so the edges are set one by one.
        webView.right = 180
        webView.bottom = 400
        webView.background = ColorDrawable(pageColor)
    }

    private fun advance(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun touch(action: Int, y: Float) {
        val event = MotionEvent.obtain(0L, 0L, action, 90f, y, 0)
        webView.onTouchEvent(event)
        event.recycle()
    }

    private fun swipe() {
        touch(MotionEvent.ACTION_DOWN, 350f)
        touch(MotionEvent.ACTION_MOVE, 100f)
        touch(MotionEvent.ACTION_UP, 100f)
    }

    private val sample get() = Report(pageColor, pageColor, isSampled = true)

    @Test
    fun aSwipeThatScrollsOnlyAnInnerContainerReportsSampledColors() {
        swipe()
        advance(ScrollSettle.QUIET_MS)

        assertThat(reports).containsExactly(sample)
    }

    @Test
    fun aDocumentScrollReportsOneSampleOnceItRests() {
        touch(MotionEvent.ACTION_DOWN, 350f)
        touch(MotionEvent.ACTION_MOVE, 100f)
        webView.scrollY = 200
        touch(MotionEvent.ACTION_UP, 100f)
        advance(5_000)

        assertThat(reports).containsExactly(sample)
    }

    @Test
    fun aHiddenTabIsNotSampled() {
        webView.visibility = View.INVISIBLE
        swipe()
        webView.scrollY = 200
        advance(5_000)

        assertThat(reports).isEmpty()
    }

    @Test
    fun aFinishedLoadReportsSampledColors() {
        client.onPageFinished(webView, "https://example.com/")
        advance(5_000)

        assertThat(reports).containsExactly(sample)
    }

    @Test
    fun aNewLoadDropsTheSamplesPendingForTheOldPage() {
        swipe()
        client.onPageStarted(webView, "https://example.com/next", null)
        webView.scrollY = 200
        advance(5_000)

        assertThat(reports).isEmpty()
    }

    @Test
    fun theFixedBarColorOfASiteIsNotASample() {
        client.onPageStarted(webView, "https://www.apple.com/", null)

        assertThat(reports.map { it.isSampled }).containsExactly(false)
    }

    @Test
    fun theThemeColorAnswerIsReportedApartFromSamples() {
        client.extractThemeColor(webView)
        shadowOf(webView).lastEvaluatedJavascriptCallback.onReceiveValue("\"#123456\"")

        assertThat(themeAnswers).containsExactly(0xFF123456.toInt())
        assertThat(reports).isEmpty()
    }

    @Test
    fun aSampleTakenBeforeTheNewPagePaintsIsDropped() {
        client.onPageStarted(webView, "https://example.com/next", null)
        swipe()
        advance(ScrollSettle.QUIET_MS)
        assertThat(reports).isEmpty()

        client.onPageCommitVisible(webView, "https://example.com/next")
        swipe()
        advance(ScrollSettle.QUIET_MS)
        assertThat(reports).containsExactly(sample)
    }

    @Test
    fun aFixedBarSiteTakesNoThemeColorFromThePage() {
        webView.loadUrl("https://www.apple.com/")

        client.extractThemeColor(webView)

        assertThat(shadowOf(webView).lastEvaluatedJavascript).isNull()
        assertThat(reports.map { it.isSampled }).containsExactly(false)
    }
}
