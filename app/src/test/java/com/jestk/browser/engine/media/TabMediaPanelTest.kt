package com.jestk.browser.engine.media

import android.content.Context
import android.os.Looper
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.domain.model.TabMediaProbe
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/** The tab menu's mini-player: shown once audio was heard while the menu is open, held for a while after a pause, gone with the menu. */
@RunWith(RobolectricTestRunner::class)
class TabMediaPanelTest {
    private class FakeWebView(context: Context) : WebView(context) {
        /** The raw answer of the state probe (a JSON string holding a JSON object), or "null". */
        var answer = "null"
        val scripts = mutableListOf<String>()

        /** Holds the probe's callback until [answerNow]. */
        var deferAnswers = false
        private var pending: ValueCallback<String>? = null

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            scripts += script
            if (deferAnswers && script == TabMediaScripts.STATE) {
                pending = resultCallback
                return
            }
            resultCallback?.onReceiveValue(if (script == TabMediaScripts.STATE) answer else "null")
        }

        fun answerNow(raw: String) {
            pending?.onReceiveValue(raw)
            pending = null
        }
    }

    private fun state(playing: Boolean = true, muted: Boolean = false, duration: String = "200", prev: Boolean = false) =
        "\"{\\\"playing\\\":$playing,\\\"muted\\\":$muted,\\\"t\\\":12.5,\\\"d\\\":$duration," +
            "\\\"title\\\":\\\"Song\\\",\\\"artist\\\":\\\"Band\\\",\\\"art\\\":\\\"https://x.test/a.png\\\"," +
            "\\\"prev\\\":$prev,\\\"next\\\":true}\""

    private class FakeMute(override val isSupported: Boolean = true) : TabAudioMute {
        val calls = mutableListOf<Boolean>()

        override fun set(webView: WebView, muted: Boolean) {
            calls += muted
        }
    }

    private val mute = FakeMute()
    private lateinit var webView: FakeWebView
    private lateinit var panel: TabMediaPanel

    @Before
    fun setUp() {
        webView = FakeWebView(ApplicationProvider.getApplicationContext())
        panel = TabMediaPanel(webViewOf = { webView }, audioMute = mute)
    }

    private fun advance(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS)

    @Test
    fun playingTab_showsPlayerWithPageDetails() {
        webView.answer = state(prev = true)
        panel.watch("a")

        val info = panel.probe.value!!.info!!
        assertThat(info.tabId).isEqualTo("a")
        assertThat(info.isPlaying).isTrue()
        assertThat(info.positionSeconds).isEqualTo(12.5)
        assertThat(info.durationSeconds).isEqualTo(200.0)
        assertThat(info.title).isEqualTo("Song")
        assertThat(info.artist).isEqualTo("Band")
        assertThat(info.artworkUrl).isEqualTo("https://x.test/a.png")
        assertThat(info.canPrevious).isTrue()
        assertThat(info.canNext).isTrue()
    }

    @Test
    fun heldPause_theDocksPlayerShowsAPausedTabAndKeepsIt() {
        webView.answer = state(playing = false)
        panel.watch("a", holdPaused = true)
        advance(60)

        assertThat(panel.probe.value!!.info!!.isPlaying).isFalse()

        // The next watch is the tab menu's again: paused media gets no player there.
        panel.watch("a")
        assertThat(panel.probe.value!!.info).isNull()
    }

    @Test
    fun silentTab_isAnsweredAsNoPlayer_soTheMenuCanOpen() {
        webView.answer = "null"
        panel.watch("a")
        assertThat(panel.probe.value).isEqualTo(TabMediaProbe("a", null))
    }

    @Test
    fun beforeTheFirstAnswer_nothingIsPublished() {
        webView.deferAnswers = true
        panel.watch("a")
        assertThat(panel.probe.value).isNull()

        webView.answerNow(state())
        assertThat(panel.probe.value!!.info).isNotNull()
    }

    @Test
    fun unloadedTab_isAnsweredAtOnce() {
        panel = TabMediaPanel(webViewOf = { null })
        panel.watch("a")
        assertThat(panel.probe.value).isEqualTo(TabMediaProbe("a", null))
    }

    @Test
    fun silentOrPausedTab_hasNoPlayer() {
        webView.answer = state(playing = false)
        panel.watch("a")
        assertThat(panel.probe.value?.info).isNull()

        webView.answer = "null"
        advance(2)
        assertThat(panel.probe.value?.info).isNull()
    }

    @Test
    fun mutedLoopingVideo_hasNoPlayer() {
        webView.answer = state(playing = true, muted = true)
        panel.watch("a")
        assertThat(panel.probe.value?.info).isNull()
    }

    @Test
    fun playerStaysThroughPauseAndThePagesOwnMute() {
        webView.answer = state()
        panel.watch("a")

        webView.answer = state(playing = false)
        advance(1)
        assertThat(panel.probe.value!!.info!!.isPlaying).isFalse()

        webView.answer = state(playing = true, muted = true)
        advance(1)
        assertThat(panel.probe.value!!.info!!.isPlaying).isTrue()
        assertThat(panel.probe.value!!.info!!.isMuted).isFalse()
    }

    @Test
    fun pausedPlayer_goesAfterTheHold_andComesBackWhenPlayingAgain() {
        webView.answer = state()
        panel.watch("a")
        panel.send("a", TabMediaCommand.SetPlaying(false))
        webView.answer = state(playing = false)

        advance(6)
        assertThat(panel.probe.value!!.info!!.isPlaying).isFalse()

        advance(3)
        assertThat(panel.probe.value!!.info).isNull()
        assertThat(panel.probe.value!!.tabId).isEqualTo("a")

        webView.answer = state(playing = true)
        advance(1)
        assertThat(panel.probe.value!!.info!!.isPlaying).isTrue()
    }

    @Test
    fun resumingWithinTheHold_restartsIt() {
        webView.answer = state()
        panel.watch("a")
        webView.answer = state(playing = false)
        advance(5)
        webView.answer = state(playing = true)
        advance(1)
        webView.answer = state(playing = false)
        advance(5)

        assertThat(panel.probe.value!!.info).isNotNull()
    }

    @Test
    fun pageThatAnswersNothingAfterPause_keepsTheLastInfoForTheHold() {
        webView.answer = state()
        panel.watch("a")
        webView.answer = "null"
        advance(3)

        val info = panel.probe.value!!.info!!
        assertThat(info.isPlaying).isFalse()
        assertThat(info.title).isEqualTo("Song")
    }

    @Test
    fun liveStream_hasNoDuration() {
        webView.answer = state(duration = "null")
        panel.watch("a")
        assertThat(panel.probe.value!!.info!!.durationSeconds).isNull()
    }

    @Test
    fun unwatch_clearsAndStopsProbing() {
        webView.answer = state()
        panel.watch("a")
        panel.unwatch()
        val probes = webView.scripts.size

        advance(5)

        assertThat(panel.probe.value?.info).isNull()
        assertThat(webView.scripts.size).isEqualTo(probes)
    }

    @Test
    fun watchingAnotherTab_forgetsThatTheFirstWasHeard() {
        webView.answer = state()
        panel.watch("a")
        webView.answer = state(playing = false)
        panel.watch("b")
        assertThat(panel.probe.value?.info).isNull()
    }

    @Test
    fun commands_runOnThePage() {
        panel.send("a", TabMediaCommand.SetPlaying(false))
        panel.send("a", TabMediaCommand.SeekTo(30.0))
        panel.send("a", TabMediaCommand.Next)

        assertThat(webView.scripts).containsExactly(
            TabMediaScripts.command(TabMediaCommand.SetPlaying(false)),
            TabMediaScripts.command(TabMediaCommand.SeekTo(30.0)),
            TabMediaScripts.command(TabMediaCommand.Next),
        )
    }

    @Test
    fun seekToNothingUseful_runsNothing() {
        assertThat(TabMediaScripts.command(TabMediaCommand.SeekTo(Double.NaN))).isNull()
        assertThat(TabMediaScripts.command(TabMediaCommand.SeekTo(-1.0))).isNull()
    }

    @Test
    fun parse_ignoresGarbageAndInsecureArtwork() {
        assertThat(parseTabMediaInfo("a", null)).isNull()
        assertThat(parseTabMediaInfo("a", "null")).isNull()
        assertThat(parseTabMediaInfo("a", "\"not json\"")).isNull()
        val http = parseTabMediaInfo("a", state().replace("https://", "http://"))!!
        assertThat(http.artworkUrl).isNull()
    }

    @Test
    fun mutedTab_keepsItsPlayerWhenTheMenuIsReopened_andGetsItsSoundBackWhenShown() {
        webView.answer = state()
        panel.watch("a")
        panel.send("a", TabMediaCommand.SetMuted(true))
        panel.unwatch()

        panel.watch("a")
        assertThat(panel.probe.value!!.info!!.isMuted).isTrue()
        panel.unwatch()

        panel.onTabShown("a")
        panel.watch("a")

        assertThat(mute.calls).containsExactly(true, false).inOrder()
        assertThat(panel.probe.value!!.info!!.isMuted).isFalse()
    }

    /** A background video the page muted itself must not get sound when the tab is unmuted. */
    @Test
    fun muting_runsNothingOnThePage() {
        panel.send("a", TabMediaCommand.SetMuted(true))
        panel.send("a", TabMediaCommand.SetMuted(false))
        panel.send("a", TabMediaCommand.SetMuted(true))
        panel.onTabShown("a")

        assertThat(webView.scripts).isEmpty()
        assertThat(mute.calls).containsExactly(true, false, true, false).inOrder()
    }

    @Test
    fun showingATabThatWasNotMuted_doesNothing() {
        panel.onTabShown("a")
        assertThat(webView.scripts).isEmpty()
        assertThat(mute.calls).isEmpty()
    }

    @Test
    fun webViewThatCannotMute_offersNoMute() {
        val unsupported = FakeMute(isSupported = false)
        panel = TabMediaPanel(webViewOf = { webView }, audioMute = unsupported)
        webView.answer = state()
        panel.watch("a")
        panel.send("a", TabMediaCommand.SetMuted(true))

        assertThat(unsupported.calls).isEmpty()
        assertThat(panel.probe.value!!.info!!.canMute).isFalse()
        assertThat(panel.probe.value!!.info!!.isMuted).isFalse()
    }

    @Test
    fun commandsThatMayStartMedia_wakeTheTabBeforeTheirScriptRuns() {
        val scriptsAtWake = mutableListOf<Int>()
        panel = TabMediaPanel(webViewOf = { webView }, audioMute = mute, onPlayRequested = { scriptsAtWake += webView.scripts.size })

        panel.send("a", TabMediaCommand.SetPlaying(true))
        panel.send("a", TabMediaCommand.Next)
        panel.send("a", TabMediaCommand.Previous)
        assertThat(scriptsAtWake).containsExactly(0, 1, 2).inOrder()

        panel.send("a", TabMediaCommand.SetPlaying(false))
        panel.send("a", TabMediaCommand.SeekTo(5.0))
        panel.send("a", TabMediaCommand.SetMuted(true))
        assertThat(scriptsAtWake).hasSize(3)
    }

    @Test
    fun onlyTheTabWhoseMenuIsOpen_isWatched() {
        panel.watch("a")
        assertThat(panel.isWatching("a")).isTrue()
        assertThat(panel.isWatching("b")).isFalse()
        panel.unwatch()
        assertThat(panel.isWatching("a")).isFalse()
    }
}
