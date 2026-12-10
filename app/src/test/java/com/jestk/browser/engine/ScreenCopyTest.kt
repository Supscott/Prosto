package com.jestk.browser.engine

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.View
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
    private lateinit var webView: NestedWebView

    @Before
    fun setup() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().visible().get()
        webView = NestedWebView(activity)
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
    fun aViewDetachedDuringTheWaitIsAnsweredWithFalse() {
        for (cover in listOf(PageCover.Full, PageCover.None)) {
            cover(cover)
            val parent = webView.parent as android.view.ViewGroup
            var answer: Boolean? = null

            WebViewCapture.whenCopyable(webView, PageCover.Pills) { answer = it }
            parent.removeView(webView)
            advance(500)

            assertThat(answer).isFalse()
            parent.addView(webView)
            advance(500)
        }
    }

    @Test
    fun aPageThatIsNotOnScreenIsDrawnAtOnce() {
        cover(PageCover.Full)
        webView.visibility = View.INVISIBLE

        sample()

        assertThat(samples).containsExactly(EdgeColors(top = pageColor, bottom = pageColor))
    }

    /** What a reload of the same URL does to the WebView as soon as its document starts. */
    private fun reload() = object : LoadFailureWebViewClient() {}.onPageStarted(webView, "https://example.com/", null)

    private fun deliver() {
        advance(500)
        shadowOf(EdgeColorSampler.readerLooper).idle()
        advance(100)
    }

    @Test
    fun aReloadDropsASampleStillWaitingForItsFrame() {
        cover(PageCover.None)

        sample()
        reload()
        deliver()

        assertThat(samples).isEmpty()
    }

    @Test
    fun aReloadDropsASampleWhosePixelsAreStillBeingRead() {
        cover(PageCover.None)
        // The reader is a real thread: unpaused, it can deliver the sample before the reload.
        val reader = shadowOf(EdgeColorSampler.readerLooper)
        reader.pause()
        try {
            sample()
            advance(500)
            assertThat(reader.isIdle).isFalse()
            reload()
            reader.idle()
            advance(100)

            assertThat(samples).isEmpty()
        } finally {
            reader.unPause()
        }
    }

    @Test
    fun aReloadDropsASampleWaitingForACoverToLeave() {
        cover(PageCover.Full)

        sample()
        reload()
        advance(WebViewCapture.COVER_RETRY_MS * WebViewCapture.COVER_RETRIES)

        assertThat(samples).isEmpty()
    }

    private fun readPage(meanwhile: () -> Unit = {}): Boolean? {
        var isRead: Boolean? = null
        val thumbnail = Bitmap.createBitmap(90, 200, Bitmap.Config.ARGB_8888)
        WebViewCapture.readLoadedPage(webView, thumbnail) { isRead = it }
        meanwhile()
        advance(WebViewCapture.COVER_RETRY_MS * WebViewCapture.COVER_RETRIES + 500)
        return isRead
    }

    @Test
    fun aLoadedPageIsReadFromTheScreenOrDrawn() {
        cover(PageCover.None)
        assertThat(readPage()).isTrue()

        cover(PageCover.Full)
        assertThat(readPage()).isTrue()
    }

    @Test
    fun aPageReplacedBeforeItsFrameIsNotRead() {
        cover(PageCover.None)

        assertThat(readPage(meanwhile = ::reload)).isFalse()
    }

    @Test
    fun aPageReplacedWhileACoverLeavesIsNotRead() {
        cover(PageCover.Full)

        assertThat(readPage(meanwhile = ::reload)).isFalse()
    }
}
