package com.jestk.browser.engine

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.View
import android.webkit.WebView
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** When a page's pixels are copied from the window, and when they are drawn instead. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenCopyTest {
    private val pageColor = 0xFF2E7D32.toInt()
    private val samples = mutableListOf<EdgeColors>()
    private lateinit var webView: WebView

    @Before
    fun setup() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().visible().get()
        webView = WebView(activity)
        activity.setContentView(webView)
        advance(100)
        // Robolectric's WebView ignores layout(), so the edges are set one by one.
        webView.right = 180
        webView.bottom = 400
        webView.background = ColorDrawable(pageColor)
    }

    private fun advance(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun sample() = EdgeColorSampler.sample(webView, "https://example.com/") { samples.add(it) }

    private fun cover(cover: PageCover) = WebViewCapture.setPageCover(webView.rootView, cover)

    @Test
    fun aWindowTheUiNeverReportedIsNotCopied() {
        assertThat(WebViewCapture.isCopyable(webView, PageCover.Pills)).isFalse()
    }

    @Test
    fun pillsRuleOutAWholePageCopyButNotAnEdgeCopy() {
        cover(PageCover.Pills)

        assertThat(WebViewCapture.isCopyable(webView, PageCover.Pills)).isTrue()
        assertThat(WebViewCapture.isCopyable(webView, PageCover.None)).isFalse()
    }

    @Test
    fun aHiddenPageIsNotCopied() {
        cover(PageCover.None)
        webView.visibility = View.INVISIBLE

        assertThat(WebViewCapture.isCopyable(webView, PageCover.None)).isFalse()
    }

    @Test
    fun aPageOnScreenIsSampledOnceTheNextFrameIsOut() {
        cover(PageCover.None)

        sample()
        assertThat(samples).isEmpty()
        advance(500)
        shadowOf(EdgeColorSampler.readerLooper).idle()
        advance(100)

        assertThat(samples).containsExactly(EdgeColors(top = pageColor, bottom = pageColor))
    }

    @Test
    fun aPageUnderALastingCoverIsDrawnInTheEnd() {
        cover(PageCover.Full)

        sample()
        assertThat(samples).isEmpty()
        advance(WebViewCapture.COVER_RETRY_MS * WebViewCapture.COVER_RETRIES)

        assertThat(samples).containsExactly(EdgeColors(top = pageColor, bottom = pageColor))
    }

    @Test
    fun aPassingCoverIsWaitedFor() {
        cover(PageCover.Full)
        var answer: Boolean? = null

        WebViewCapture.whenCopyable(webView, PageCover.Pills) { answer = it }
        advance(WebViewCapture.COVER_RETRY_MS)
        cover(PageCover.None)
        advance(500)

        assertThat(answer).isTrue()
    }

    @Test
    fun aPageThatIsNotOnScreenIsDrawnAtOnce() {
        cover(PageCover.Full)
        webView.visibility = View.INVISIBLE

        sample()

        assertThat(samples).containsExactly(EdgeColors(top = pageColor, bottom = pageColor))
    }
}
