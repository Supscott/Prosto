package com.jestk.browser.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SpareWebViewTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val built = mutableListOf<WebView>()
    private val spareWebView = SpareWebView { context, _ -> WebView(context).also { built += it } }

    private fun buildSpare(): WebView {
        spareWebView.schedule(context, profileName = null)
        // Robolectric runs idle handlers only after a message.
        Handler(Looper.getMainLooper()).post {}
        shadowOf(Looper.getMainLooper()).idle()
        return built.last()
    }

    /** An unhandled crash in any WebView of the renderer kills the app (PRO-552). */
    @Test
    fun `a renderer crash is handled and the dead spare is never handed out`() {
        val spare = buildSpare()

        assertThat(spare.webViewClient.onRenderProcessGone(spare, null)).isTrue()

        assertThat(shadowOf(spare).wasDestroyCalled()).isTrue()
        assertThat(spareWebView.take(context, profileName = null)).isNull()
        assertThat(buildSpare()).isNotSameInstanceAs(spare)
    }

    @Test
    fun `a crash of a spare already taken leaves the next one alone`() {
        val taken = buildSpare()
        assertThat(spareWebView.take(context, profileName = null)).isSameInstanceAs(taken)
        val next = buildSpare()

        taken.webViewClient.onRenderProcessGone(taken, null)

        assertThat(spareWebView.take(context, profileName = null)).isSameInstanceAs(next)
    }
}
