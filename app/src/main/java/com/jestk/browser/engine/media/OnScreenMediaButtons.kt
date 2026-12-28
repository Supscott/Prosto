package com.jestk.browser.engine.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.support.v4.media.session.MediaSessionCompat
import android.util.Log
import android.webkit.WebView
import com.jestk.browser.domain.model.DockAudio
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.engine.WebViewPool

/**
 * Lets the buttons of a headset control the media while the app is on screen ([start] until [stop]), picture-in-picture
 * included; off screen [BackgroundPlaybackService] has a session of its own. WebView has no media session, so without
 * this one the buttons go to whichever app played last.
 *
 * The tab is the one of the dock's player button ([onAudio]). The button leaves after 30 s of quiet, but a headset must
 * still resume a longer pause: the tab is held while its page has paused media. The Clean YouTube Player ([setCleanPlayer])
 * covers the page and goes first. No notification is shown. All methods run on the main thread.
 */
internal class OnScreenMediaButtons(
    context: Context,
    private val pool: WebViewPool,
    /** What the headset or a car may show for a tab; an incognito one is not named. */
    private val describe: (tabId: String?) -> Pair<String, String>,
    private val handler: Handler = Handler(Looper.getMainLooper()),
) : MediaButtonListener {
    private val appContext = context.applicationContext
    internal var session: MediaSessionCompat? = null
        private set
    private var started = false

    private var audio: DockAudio? = null

    /** The tab whose paused media outlived the dock's button. */
    private var heldTabId: String? = null

    private var cleanPlayer: WebView? = null
    private var cleanPlayerState = MediaPageState.NONE

    private val settle = Runnable { publish() }
    private val pollCleanPlayer = Runnable { pollCleanPlayer() }

    fun start() {
        started = true
        publish()
        pollCleanPlayer()
    }

    fun stop() {
        started = false
        handler.removeCallbacks(pollCleanPlayer)
        publish()
    }

    fun release() {
        stop()
        handler.removeCallbacks(settle)
        session?.release()
        session = null
    }

    fun onAudio(value: DockAudio?) {
        val last = audio
        audio = value
        if (last?.isPlaying == true && value?.isPlaying == false && value.tabId == last.tabId) {
            pool.getWebView(value.tabId)?.let { pool.pausedStreams.onPaused(it) }
        }
        if (value != null) {
            heldTabId = null
        } else if (last != null) {
            heldTabId = last.tabId
            checkHeldTab()
        }
        publish()
    }

    /** The WebView of the Clean YouTube Player, null once it is closed. */
    fun setCleanPlayer(webView: WebView?) {
        cleanPlayer?.let(pool.pausedStreams::forget)
        cleanPlayer = webView
        cleanPlayerState = MediaPageState.NONE
        publish()
        pollCleanPlayer()
    }

    override fun onSetPlaying(playing: Boolean) {
        val player = cleanPlayer?.takeIf { cleanPlayerState != MediaPageState.NONE }
        if (player != null) {
            if (playing) pool.pausedStreams.onPlay(player)
            evaluate(player, if (playing) CleanPlayerScripts.PLAY else CleanPlayerScripts.PAUSE, null)
            if (!playing) pool.pausedStreams.onPaused(player, CleanPlayerScripts.PROBE)
        } else {
            val tabId = shownTabId() ?: return publish()
            if (playing) {
                pool.tabMedia.send(tabId, TabMediaCommand.SetPlaying(true))
            } else {
                // Everything on the page: the mini-player's pause takes only the first of several players.
                pool.getWebView(tabId)?.let { webView ->
                    evaluate(webView, MediaPageScripts.PAUSE, null)
                    pool.pausedStreams.onPaused(webView)
                }
            }
            if (tabId == heldTabId) checkHeldTab()
        }
        publish(isPlaying = playing)
        // The page may refuse: go back to what it really does.
        handler.removeCallbacks(settle)
        handler.postDelayed(settle, SETTLE_MS)
    }

    override fun onSkip(next: Boolean) {
        if (cleanPlayer != null && cleanPlayerState != MediaPageState.NONE) return
        val tabId = shownTabId() ?: return
        pool.tabMedia.send(tabId, if (next) TabMediaCommand.Next else TabMediaCommand.Previous)
    }

    private fun shownTabId(): String? = audio?.tabId ?: heldTabId?.takeIf(::mayPlay)

    /** With Background playback off a hidden tab must stay silent. */
    private fun mayPlay(tabId: String): Boolean =
        pool.getWebView(tabId) != null && (tabId == pool.activeTabId || pool.hiddenMedia.isEnabled())

    /** Lets the held tab go once its page has no media left: it was closed or went to another page. */
    private fun checkHeldTab() {
        val tabId = heldTabId ?: return
        val webView = pool.getWebView(tabId)
        if (webView == null) {
            heldTabId = null
            return
        }
        evaluate(webView, MediaPageScripts.PROBE) { raw ->
            if (heldTabId == tabId && MediaPageState.parse(raw) == MediaPageState.NONE) {
                heldTabId = null
                publish()
            }
        }
    }

    private fun pollCleanPlayer() {
        handler.removeCallbacks(pollCleanPlayer)
        val player = cleanPlayer ?: return
        if (!started) return
        evaluate(player, CleanPlayerScripts.PROBE) { raw ->
            if (cleanPlayer !== player) return@evaluate
            val state = MediaPageState.parse(raw)
            if (state == cleanPlayerState) return@evaluate
            if (state == MediaPageState.PAUSED && cleanPlayerState == MediaPageState.PLAYING) {
                pool.pausedStreams.onPaused(player, CleanPlayerScripts.PROBE)
            }
            cleanPlayerState = state
            publish()
        }
        handler.postDelayed(pollCleanPlayer, CLEAN_PLAYER_POLL_MS)
    }

    private fun publish(isPlaying: Boolean? = null) {
        val isCleanPlayer = cleanPlayer != null && cleanPlayerState != MediaPageState.NONE
        val tabId = if (isCleanPlayer) null else shownTabId()
        if (!started || (!isCleanPlayer && tabId == null)) {
            session?.isActive = false
            return
        }
        val playing = isPlaying ?: if (isCleanPlayer) cleanPlayerState == MediaPageState.PLAYING else audio?.isPlaying == true
        val (title, host) = describe(tabId)
        val current = session ?: createMediaButtonSession(appContext, "ProstoOnScreenMedia", this).also { session = it }
        // Whether the page has track buttons is not known here; a press without one does nothing.
        current.publish(BackgroundPlaybackInfo(title, host, playing, canPrevious = !isCleanPlayer, canNext = !isCleanPlayer))
        current.isActive = true
    }

    private fun evaluate(webView: WebView, script: String, callback: ((String?) -> Unit)?) {
        try {
            webView.evaluateJavascript(script, callback)
        } catch (t: Throwable) {
            Log.w(TAG, "Media script failed", t)
            callback?.invoke(null)
        }
    }

    private companion object {
        const val TAG = "OnScreenMediaButtons"
        const val CLEAN_PLAYER_POLL_MS = 1_000L

        /** Longer than the dock's look at the page, which reports what the press did. */
        const val SETTLE_MS = 2_500L
    }
}

/** Scripts for the Clean YouTube Player: its video is in a frame of the same origin (`YouTubeUrlHelper.buildEmbedHtml`). */
internal object CleanPlayerScripts {
    private const val VIDEO =
        "var f=document.getElementById('player'),d=f&&f.contentDocument,v=d&&d.querySelector('video');if(!v)return"

    const val PROBE = "(function(){$VIDEO 'none';return v.paused?(v.currentTime>0&&!v.ended?'paused':'none'):'playing'})()"
    const val PLAY = "(function(){$VIDEO;var r=v.play();if(r&&r.catch)r.catch(function(){})})()"
    const val PAUSE = "(function(){$VIDEO;v.pause()})()"
}
