package com.jestk.browser.engine.media

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.webkit.WebView

/**
 * Ends the sound stream of a page as soon as its media is paused. Chromium goes on playing silence for 10 s after a
 * pause; Bluetooth takes that for playing media, so a headset's button sends "pause" again instead of "play" and seems
 * dead for those 10 s. Muting the WebView closes the stream at once, and the page cannot see it.
 *
 * The sound is back before the browser starts the media ([onPlay]), within [POLL_MS] of the page starting it itself,
 * and at the latest once Chromium has given the stream up. All methods run on the main thread.
 */
internal class PausedStreamCloser(
    private val isMutedFromMenu: (WebView) -> Boolean,
    private val audioMute: TabAudioMute = WebViewAudioMute,
    private val handler: Handler = Handler(Looper.getMainLooper()),
    private val now: () -> Long = SystemClock::uptimeMillis,
) {
    private class Closed(val probe: String, val until: Long)

    private val closed = mutableMapOf<WebView, Closed>()
    private val poll = Runnable { poll() }

    /** The media of [webView] was paused; [probe] answers like [MediaPageScripts.PROBE]. */
    fun onPaused(webView: WebView, probe: String = MediaPageScripts.PROBE) {
        if (webView in closed || !audioMute.isSupported || !mute(webView, true)) return
        closed[webView] = Closed(probe, now() + STREAM_LIFE_MS)
        schedule()
    }

    /** The media of [webView] is about to play. */
    fun onPlay(webView: WebView) {
        if (closed.remove(webView) != null && !isMutedFromMenu(webView)) mute(webView, false)
    }

    /** [webView] is about to be destroyed. */
    fun forget(webView: WebView) {
        closed.remove(webView)
    }

    private fun poll() {
        for ((webView, entry) in closed.toMap()) {
            if (now() >= entry.until) {
                onPlay(webView)
                continue
            }
            try {
                webView.evaluateJavascript(entry.probe) { raw ->
                    if (closed[webView] === entry && MediaPageState.parse(raw) == MediaPageState.PLAYING) onPlay(webView)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Media probe failed", t)
                onPlay(webView)
            }
        }
        if (closed.isNotEmpty()) schedule()
    }

    private fun schedule() {
        handler.removeCallbacks(poll)
        handler.postDelayed(poll, POLL_MS)
    }

    private fun mute(webView: WebView, muted: Boolean): Boolean =
        try {
            audioMute.set(webView, muted)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Muting failed", t)
            false
        }

    private companion object {
        const val TAG = "PausedStreamCloser"
        const val POLL_MS = 200L

        /** Chromium keeps the stream for 10 s after the last sound. */
        const val STREAM_LIFE_MS = 11_000L
    }
}
