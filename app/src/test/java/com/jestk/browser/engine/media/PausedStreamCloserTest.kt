package com.jestk.browser.engine.media

import android.content.Context
import android.os.Looper
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/** A paused page is muted so that its silent stream ends, and always gets its sound back, unless the menu muted it. */
@RunWith(RobolectricTestRunner::class)
class PausedStreamCloserTest {
    private class FakeWebView(context: Context) : WebView(context) {
        var state = "paused"

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            resultCallback?.onReceiveValue("\"$state\"")
        }
    }

    private val calls = mutableListOf<Boolean>()
    private var supported = true
    private var mutedFromMenu = false
    private val page = FakeWebView(ApplicationProvider.getApplicationContext())
    private val mute =
        object : TabAudioMute {
            override val isSupported get() = supported

            override fun set(webView: WebView, muted: Boolean) {
                calls += muted
            }
        }
    private val closer = PausedStreamCloser(isMutedFromMenu = { mutedFromMenu }, audioMute = mute)

    private fun advance(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    @Test
    fun pause_mutesOnce_andPlayGivesTheSoundBackAtOnce() {
        closer.onPaused(page)
        closer.onPaused(page)
        assertThat(calls).containsExactly(true)

        closer.onPlay(page)
        closer.onPlay(page)
        assertThat(calls).containsExactly(true, false).inOrder()
    }

    @Test
    fun pageThatPlaysByItself_isHeardSoon() {
        closer.onPaused(page)
        advance(1_000)
        assertThat(calls).containsExactly(true)

        page.state = "playing"
        advance(200)
        assertThat(calls).containsExactly(true, false).inOrder()
    }

    @Test
    fun soundComesBack_onceTheStreamIsGone() {
        closer.onPaused(page)
        advance(10_500)
        assertThat(calls).containsExactly(true)
        advance(1_000)
        assertThat(calls).containsExactly(true, false).inOrder()
    }

    @Test
    fun tabMutedFromItsMenu_staysMuted() {
        mutedFromMenu = true
        closer.onPaused(page)
        closer.onPlay(page)
        assertThat(calls).containsExactly(true)
    }

    @Test
    fun webViewWithoutMute_isLeftAlone() {
        supported = false
        closer.onPaused(page)
        advance(12_000)
        assertThat(calls).isEmpty()
    }
}
