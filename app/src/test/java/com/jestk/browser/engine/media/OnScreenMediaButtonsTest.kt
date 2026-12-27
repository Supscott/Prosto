package com.jestk.browser.engine.media

import android.app.Application
import android.content.Context
import android.os.Looper
import android.support.v4.media.session.PlaybackStateCompat
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DockAudio
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.engine.WebViewPool
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/** A headset's buttons while the app is on screen: they reach the tab that plays, also after a long pause, and nothing when silent. */
@RunWith(RobolectricTestRunner::class)
class OnScreenMediaButtonsTest {
    private class FakeWebView(context: Context) : WebView(context) {
        var state = "none"
        val scripts = mutableListOf<String>()

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            scripts += script
            resultCallback?.onReceiveValue("\"$state\"")
        }
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val pool = WebViewPool(app)
    private val page = FakeWebView(app)
    private val buttons = OnScreenMediaButtons(app, pool, describe = { (it ?: "clean player") to "site.test" })

    private val isActive get() = buttons.session?.isActive == true
    private val state get() = buttons.session?.controller?.playbackState?.state

    @Before
    fun setUp() {
        pool.pool["a"] = page
        pool.onTabActivated("a", false)
        buttons.start()
    }

    @After
    fun tearDown() = buttons.release()

    private fun advance(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS)

    private fun setPlaying(playing: Boolean) = TabMediaScripts.command(TabMediaCommand.SetPlaying(playing))

    @Test
    fun silentApp_takesNoButtons() {
        assertThat(isActive).isFalse()
    }

    @Test
    fun playingTab_isPausedAndResumed() {
        buttons.onAudio(DockAudio("a", isPlaying = true))
        assertThat(isActive).isTrue()
        assertThat(state).isEqualTo(PlaybackStateCompat.STATE_PLAYING)

        buttons.onSetPlaying(false)
        assertThat(page.scripts).contains(MediaPageScripts.PAUSE)
        // Known at once, so a headset with one toggle button asks for play next.
        assertThat(state).isEqualTo(PlaybackStateCompat.STATE_PAUSED)

        buttons.onAudio(DockAudio("a", isPlaying = false))
        buttons.onSetPlaying(true)
        assertThat(page.scripts).contains(setPlaying(true))
    }

    @Test
    fun pageThatDidNotObey_isShownAsItIs() {
        buttons.onAudio(DockAudio("a", isPlaying = true))
        buttons.onSetPlaying(false)
        advance(3)
        assertThat(state).isEqualTo(PlaybackStateCompat.STATE_PLAYING)
    }

    @Test
    fun skipButtons_pressTheSitesOwn() {
        buttons.onAudio(DockAudio("a", isPlaying = true))
        buttons.onSkip(next = true)
        buttons.onSkip(next = false)
        assertThat(page.scripts)
            .containsAtLeast(TabMediaScripts.command(TabMediaCommand.Next), TabMediaScripts.command(TabMediaCommand.Previous))
            .inOrder()
    }

    @Test
    fun longPause_canStillBeResumed() {
        buttons.onAudio(DockAudio("a", isPlaying = false))
        page.state = "paused"
        buttons.onAudio(null)
        assertThat(isActive).isTrue()

        buttons.onSetPlaying(true)
        assertThat(page.scripts).contains(setPlaying(true))
    }

    @Test
    fun mediaGoneFromThePage_givesTheButtonsBack() {
        buttons.onAudio(DockAudio("a", isPlaying = false))
        page.state = "none"
        buttons.onAudio(null)
        assertThat(isActive).isFalse()
    }

    @Test
    fun heldTabHidden_staysSilentWithBackgroundPlaybackOff() {
        page.state = "paused"
        buttons.onAudio(DockAudio("a", isPlaying = false))
        buttons.onAudio(null)
        pool.pool["b"] = FakeWebView(app)
        pool.onTabActivated("b", false)
        page.scripts.clear()

        buttons.onSetPlaying(true)
        assertThat(page.scripts).isEmpty()
        assertThat(isActive).isFalse()
    }

    @Test
    fun appOffScreen_leavesTheButtonsToTheBackgroundSession() {
        buttons.onAudio(DockAudio("a", isPlaying = true))
        buttons.stop()
        assertThat(isActive).isFalse()

        buttons.start()
        assertThat(isActive).isTrue()
    }

    @Test
    fun cleanPlayer_goesFirst_untilClosed() {
        val player = FakeWebView(app).apply { state = "playing" }
        buttons.setCleanPlayer(player)
        assertThat(isActive).isTrue()

        buttons.onSetPlaying(false)
        assertThat(player.scripts).contains(CleanPlayerScripts.PAUSE)
        player.state = "paused"
        advance(2)
        buttons.onSetPlaying(true)
        assertThat(player.scripts).contains(CleanPlayerScripts.PLAY)

        buttons.setCleanPlayer(null)
        assertThat(isActive).isFalse()
        player.scripts.clear()
        advance(3)
        assertThat(player.scripts).isEmpty()
    }
}
