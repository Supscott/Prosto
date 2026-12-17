package com.jestk.browser.engine.media

import android.content.Context
import android.os.Looper
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

/** A hidden tab keeps playing only while Background playback is on and its page plays audible media (PRO-524). */
@RunWith(RobolectricTestRunner::class)
class HiddenMediaKeeperTest {
    /** A WebView whose page answers the media probe with [state] and records what ran. */
    private class FakeWebView(context: Context) : WebView(context) {
        var state = "playing"
        var pauses = 0
        var resumes = 0
        val scripts = mutableListOf<String>()

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            scripts += script
            resultCallback?.onReceiveValue("\"$state\"")
        }

        override fun onPause() {
            pauses++
        }

        override fun onResume() {
            resumes++
        }
    }

    private lateinit var webView: FakeWebView
    private var enabled = true
    private val protected = mutableSetOf<String>()
    private lateinit var keeper: HiddenMediaKeeper
    private val shown = mutableListOf<String>()
    private var mutedFromMenu = false
    private var menuOpen = false

    @Before
    fun setUp() {
        webView = FakeWebView(ApplicationProvider.getApplicationContext())
        webView.visibility = View.GONE
        keeper = HiddenMediaKeeper(
            webViewOf = { webView },
            protectFromEviction = { id, protect -> if (protect) protected += id else protected -= id },
            isMutedFromMenu = { mutedFromMenu },
            isMenuOpen = { menuOpen },
            onShown = { shown += it },
        )
        keeper.isEnabled = { enabled }
    }

    private fun hide(pause: () -> Unit = { webView.onPause() }) = keeper.onTabHidden("a", webView, pause)

    private fun advance(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS)

    @Test
    fun settingOff_pausesAtOnceAndStopsThePagesMedia() {
        enabled = false
        hide()
        assertThat(webView.pauses).isEqualTo(1)
        assertThat(webView.scripts).containsExactly(MediaPageScripts.PAUSE)
        assertThat(keeper.playingTabIds.value).isEmpty()
    }

    @Test
    fun settingOn_playingTabIsKeptAndNotPaused() {
        hide()
        assertThat(webView.pauses).isEqualTo(0)
        assertThat(keeper.playingTabIds.value).containsExactly("a")
        assertThat(protected).containsExactly("a")
    }

    @Test
    fun settingOn_silentTabIsPaused() {
        webView.state = "none"
        hide()
        assertThat(webView.pauses).isEqualTo(1)
        assertThat(keeper.playingTabIds.value).isEmpty()
    }

    @Test
    fun settingOn_tabPausedByThePageIsPaused() {
        webView.state = "paused"
        hide()
        assertThat(webView.pauses).isEqualTo(1)
        assertThat(keeper.playingTabIds.value).isEmpty()
    }

    @Test
    fun aTabShownAgainBeforeTheProbeAnswersIsLeftAlone() {
        webView.visibility = View.VISIBLE
        hide()
        assertThat(webView.pauses).isEqualTo(0)
        assertThat(keeper.playingTabIds.value).isEmpty()
    }

    @Test
    fun keptTabIsPausedAndUnmarkedWhenItsMediaStops() {
        hide()
        webView.state = "paused"
        advance(4)
        assertThat(keeper.playingTabIds.value).isEmpty()
        assertThat(webView.pauses).isEqualTo(1)
        assertThat(protected).isEmpty()
    }

    @Test
    fun keptTabStaysWhileItKeepsPlaying() {
        hide()
        advance(10)
        assertThat(keeper.playingTabIds.value).containsExactly("a")
        assertThat(webView.pauses).isEqualTo(0)
    }

    @Test
    fun showingTheTabReleasesIt() {
        hide()
        keeper.onTabShown("a")
        assertThat(keeper.playingTabIds.value).isEmpty()
        assertThat(protected).isEmpty()
    }

    @Test
    fun switchingTheSettingOffStopsTheMediaAndReleasesTheTab() {
        hide()
        enabled = false
        advance(4)
        assertThat(keeper.playingTabIds.value).isEmpty()
        assertThat(webView.scripts).contains(MediaPageScripts.PAUSE)
        assertThat(webView.pauses).isEqualTo(1)
    }

    @Test
    fun mutedHiddenTab_isPausedAfterHalfAMinute() {
        mutedFromMenu = true
        hide()
        advance(28)
        assertThat(keeper.playingTabIds.value).containsExactly("a")
        assertThat(webView.scripts).doesNotContain(MediaPageScripts.PAUSE)

        advance(5)
        assertThat(webView.scripts).contains(MediaPageScripts.PAUSE)
        assertThat(webView.pauses).isEqualTo(1)
        assertThat(keeper.playingTabIds.value).isEmpty()
        assertThat(protected).isEmpty()
    }

    @Test
    fun hiddenTabThatIsNotMuted_playsOn() {
        hide()
        advance(120)
        assertThat(keeper.playingTabIds.value).containsExactly("a")
        assertThat(webView.scripts).doesNotContain(MediaPageScripts.PAUSE)
    }

    @Test
    fun unmutingOrShowingTheTab_startsTheCountAgain() {
        mutedFromMenu = true
        hide()
        advance(20)
        mutedFromMenu = false
        advance(4)
        mutedFromMenu = true
        advance(28)
        assertThat(keeper.playingTabIds.value).containsExactly("a")

        keeper.onTabShown("a")
        hide()
        advance(28)
        assertThat(keeper.playingTabIds.value).containsExactly("a")
        assertThat(webView.scripts).doesNotContain(MediaPageScripts.PAUSE)
    }

    @Test
    fun showingATab_tellsTheMenuToGiveItsSoundBack() {
        hide()
        keeper.onTabShown("a")
        assertThat(shown).containsExactly("a")
        assertThat(keeper.playingTabIds.value).isEmpty()
    }

    @Test
    fun playFromTheMenu_wakesAndKeepsATabReleasedAfterAPause() {
        hide()
        webView.state = "paused"
        advance(4)
        assertThat(webView.pauses).isEqualTo(1)

        keeper.onPlayRequested("a")
        webView.state = "playing"
        assertThat(webView.resumes).isEqualTo(1)
        advance(10)
        assertThat(keeper.playingTabIds.value).containsExactly("a")
        assertThat(protected).containsExactly("a")
        assertThat(webView.pauses).isEqualTo(1)
    }

    @Test
    fun playFromTheMenu_thatStartsNothing_letsTheTabSleepAgain() {
        webView.state = "paused"
        keeper.onPlayRequested("a")
        advance(4)
        assertThat(keeper.playingTabIds.value).isEmpty()
        assertThat(webView.pauses).isEqualTo(1)
    }

    @Test
    fun playFromTheMenu_leavesAShownTabAndTheSettingOffAlone() {
        webView.visibility = View.VISIBLE
        keeper.onPlayRequested("a")
        webView.visibility = View.GONE
        enabled = false
        keeper.onPlayRequested("a")
        assertThat(webView.resumes).isEqualTo(0)
        assertThat(keeper.playingTabIds.value).isEmpty()
    }

    @Test
    fun tabPausedFromItsOpenMenu_staysAwakeUntilTheMenuCloses() {
        hide()
        menuOpen = true
        webView.state = "paused"
        advance(10)
        assertThat(webView.pauses).isEqualTo(0)
        assertThat(keeper.playingTabIds.value).containsExactly("a")

        menuOpen = false
        advance(4)
        assertThat(webView.pauses).isEqualTo(1)
        assertThat(keeper.playingTabIds.value).isEmpty()
    }
}
