package com.jestk.browser.engine.media

import android.content.Context
import android.os.Looper
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DockAudio
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/** Which tab the dock's player button belongs to: a playing one, kept while paused, and no scripts on silent pages. */
@RunWith(RobolectricTestRunner::class)
class DockAudioTrackerTest {
    private class FakeWebView(context: Context) : WebView(context) {
        var state = "none"
        var probes = 0
        var answers = true

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            probes++
            if (answers) resultCallback?.onReceiveValue("\"$state\"")
        }
    }

    private val tabs = mutableMapOf<String, FakeWebView>()
    private var active: String? = "a"
    private var hidden = emptySet<String>()
    private var hiddenPlayback = true
    private var deviceAudio = false
    private lateinit var tracker: DockAudioTracker

    @Before
    fun setUp() {
        tabs["a"] = FakeWebView(ApplicationProvider.getApplicationContext())
        tabs["b"] = FakeWebView(ApplicationProvider.getApplicationContext())
        tracker =
            DockAudioTracker(
                webViewOf = { tabs[it] },
                activeTabId = { active },
                hiddenPlayingTabIds = { hidden },
                isHiddenPlaybackEnabled = { hiddenPlayback },
                isDeviceAudioActive = { deviceAudio },
            )
    }

    private fun page(tabId: String) = tabs.getValue(tabId)

    private fun advance(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS)

    private fun play(tabId: String) {
        page(tabId).state = "playing"
        deviceAudio = true
    }

    private fun pause(tabId: String) {
        page(tabId).state = "paused"
        deviceAudio = false
    }

    @Test
    fun silentDevice_runsNoScript() {
        tracker.start()
        advance(5)

        assertThat(page("a").probes).isEqualTo(0)
        assertThat(tracker.audio.value).isNull()
    }

    @Test
    fun playingTab_getsTheButton_andKeepsItPaused() {
        tracker.start()
        play("a")
        advance(2)
        assertThat(tracker.audio.value).isEqualTo(DockAudio("a", isPlaying = true))

        pause("a")
        advance(60)
        assertThat(tracker.audio.value).isEqualTo(DockAudio("a", isPlaying = false))
    }

    @Test
    fun mediaGone_takesTheButtonAway_andStopsTheProbes() {
        tracker.start()
        play("a")
        advance(2)

        page("a").state = "none"
        deviceAudio = false
        advance(2)
        assertThat(tracker.audio.value).isNull()

        val probes = page("a").probes
        advance(5)
        assertThat(page("a").probes).isEqualTo(probes)
    }

    @Test
    fun anotherTabThatPlays_takesTheButtonFromAPausedOne() {
        tracker.start()
        play("a")
        advance(2)
        pause("a")
        active = "b"
        play("b")
        advance(2)

        assertThat(tracker.audio.value).isEqualTo(DockAudio("b", isPlaying = true))
    }

    @Test
    fun hiddenTabKeptPlaying_hasTheButton() {
        active = "b"
        hidden = setOf("a")
        page("a").state = "playing"
        tracker.start()

        assertThat(tracker.audio.value).isEqualTo(DockAudio("a", isPlaying = true))
    }

    @Test
    fun backgroundPlaybackOff_hiddenTabHasNoButtonUntilItIsBack() {
        hiddenPlayback = false
        tracker.start()
        play("a")
        advance(2)

        pause("a")
        active = "b"
        advance(2)
        assertThat(tracker.audio.value).isNull()

        active = "a"
        advance(2)
        assertThat(tracker.audio.value).isEqualTo(DockAudio("a", isPlaying = false))
    }

    @Test
    fun closedTab_losesTheButton() {
        tracker.start()
        play("a")
        advance(2)

        tabs.remove("a")
        active = "b"
        deviceAudio = false
        advance(2)

        assertThat(tracker.audio.value).isNull()
    }

    @Test
    fun stopped_looksNoMore_andStartLooksAtOnce() {
        play("a")
        tracker.start()
        tracker.stop()
        val probes = page("a").probes
        advance(10)
        assertThat(page("a").probes).isEqualTo(probes)

        tracker.start()
        assertThat(page("a").probes).isEqualTo(probes + 1)
    }

    @Test
    fun pageThatNeverAnswers_isAskedAgain() {
        play("a")
        page("a").answers = false
        tracker.start()
        advance(6)

        page("a").answers = true
        advance(6)
        assertThat(tracker.audio.value).isEqualTo(DockAudio("a", isPlaying = true))
    }
}
