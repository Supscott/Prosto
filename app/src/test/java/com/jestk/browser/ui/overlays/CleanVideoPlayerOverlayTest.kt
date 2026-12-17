package com.jestk.browser.ui.overlays

import android.os.Looper
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.descendants
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.util.YouTubeUrlHelper
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CleanVideoPlayerOverlayTest {

    @Test
    fun renderCleanVideoPlayerOverlay() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()

        var openOnWebUrl: String? = null
        var isClosed = false

        val composeView = ComposeView(activity).apply {
            setContent {
                JestkBrowserTheme {
                    CleanVideoPlayerOverlay(
                        videoId = "dQw4w9WgXcQ",
                        originalUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                        startSeconds = 15,
                        onClose = { isClosed = true },
                        onOpenOnWeb = { openOnWebUrl = it },
                    )
                }
            }
        }

        activity.setContentView(composeView)
        composeView.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(2400, android.view.View.MeasureSpec.EXACTLY),
        )
        composeView.layout(0, 0, 1080, 2400)

        assertThat(isClosed).isFalse()
        assertThat(openOnWebUrl).isNull()
    }

    /** An unhandled crash in any WebView of the renderer kills the app (PRO-552). */
    @Test
    fun aRendererCrashIsHandledAndClosesThePlayer() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var isClosed = false
        val composeView = ComposeView(activity).apply {
            setContent {
                JestkBrowserTheme {
                    CleanVideoPlayerOverlay(videoId = "a", originalUrl = "", onClose = { isClosed = true }, onOpenOnWeb = {})
                }
            }
        }
        activity.setContentView(composeView)
        shadowOf(Looper.getMainLooper()).idle()
        val webView = composeView.descendants.filterIsInstance<WebView>().single()

        assertThat(webView.webViewClient.onRenderProcessGone(webView, null)).isTrue()
        assertThat(isClosed).isTrue()

        composeView.disposeComposition()
        assertThat(shadowOf(webView).wasDestroyCalled()).isTrue()
        assertThat(shadowOf(webView).lastLoadedUrl).isNotEqualTo("about:blank")
    }

    @Test
    fun buildEmbedHtml_containsFullscreenAndFsParameters() {
        val html = YouTubeUrlHelper.buildEmbedHtml("dQw4w9WgXcQ", 0)
        assertThat(html).contains("fs=1")
        assertThat(html).contains("allow=\"accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen\"")
        assertThat(html).contains("allowfullscreen=\"true\"")
    }
}
