package com.jestk.browser.engine.media

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.webkit.WebView
import com.jestk.browser.domain.model.DockAudio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Says which tab the dock's player button belongs to (APP-621). While the app is on screen ([start] until [stop]) it
 * looks every [INTERVAL_MS]. A tab whose audio is playing gets the button: the active one first, then the one that has
 * it, then the hidden tab kept playing last. A paused tab keeps the button until its media is gone, another tab plays or
 * it has not been heard for [QUIET_LIMIT_MS]; playing again brings the button back. The count waits while the player is
 * open.
 *
 * A page is probed ([MediaPageScripts.PROBE]) only while the device plays audio or the tab has the button already, so
 * silent pages get no script. With Background playback off a hidden tab has no button: its media is paused, and the
 * button comes back with the tab if it is back in time. All methods run on the main thread.
 */
internal class DockAudioTracker(
    private val webViewOf: (String) -> WebView?,
    private val activeTabId: () -> String?,
    private val hiddenPlayingTabIds: () -> Set<String>,
    private val isHiddenPlaybackEnabled: () -> Boolean,
    private val isDeviceAudioActive: () -> Boolean,
    private val isPlayerOpen: () -> Boolean = { false },
    private val now: () -> Long = SystemClock::elapsedRealtime,
    private val handler: Handler = Handler(Looper.getMainLooper()),
) {
    private val _audio = MutableStateFlow<DockAudio?>(null)
    val audio: StateFlow<DockAudio?> = _audio

    /** The tab that had the button last. */
    private var owner: String? = null

    /** When [owner] was last heard playing. */
    private var heardAt = 0L
    private var running = false
    private var generation = 0
    private val look = Runnable { look() }

    fun start() {
        if (running) return
        running = true
        // It may have played while nobody looked, so its quiet time counts from now. With Background playback off it
        // could not.
        if (_audio.value?.isPlaying == true && isHiddenPlaybackEnabled()) heardAt = now()
        look()
    }

    fun stop() {
        running = false
        generation++
        handler.removeCallbacks(look)
    }

    private fun look() {
        if (!running) return
        generation++
        // A WebView destroyed before it answers never calls back: look again then anyway.
        schedule(STALL_MS)
        val active = activeTabId()
        val candidates =
            buildList {
                if (active != null && (active == owner || isDeviceAudioActive())) add(active)
                owner?.let { if (it == active || isHiddenPlaybackEnabled()) add(it) }
                addAll(hiddenPlayingTabIds().reversed())
            }.distinct()
        probeFrom(candidates, 0, generation, ownerPaused = null)
    }

    /** Asks the candidates one by one until one plays; [ownerPaused] is the fallback when none does. */
    private fun probeFrom(candidates: List<String>, index: Int, current: Int, ownerPaused: String?) {
        val tabId = candidates.getOrNull(index) ?: return publish(ownerPaused?.let { DockAudio(it, isPlaying = false) })

        fun answer(state: MediaPageState) {
            if (current != generation) return
            when {
                state == MediaPageState.PLAYING -> {
                    heardAt = now()
                    publish(DockAudio(tabId, isPlaying = true))
                }
                tabId != owner -> probeFrom(candidates, index + 1, current, ownerPaused)
                state == MediaPageState.PAUSED && !isQuietTooLong() -> probeFrom(candidates, index + 1, current, tabId)
                else -> {
                    owner = null
                    probeFrom(candidates, index + 1, current, ownerPaused)
                }
            }
        }

        val webView = webViewOf(tabId) ?: return answer(MediaPageState.NONE)
        try {
            webView.evaluateJavascript(MediaPageScripts.PROBE) { raw -> answer(MediaPageState.parse(raw)) }
        } catch (t: Throwable) {
            Log.w(TAG, "Media probe failed", t)
            answer(MediaPageState.NONE)
        }
    }

    private fun isQuietTooLong(): Boolean {
        // The open player is not taken from under the finger: the count starts again when it closes.
        if (isPlayerOpen()) heardAt = now()
        return now() - heardAt >= QUIET_LIMIT_MS
    }

    private fun publish(audio: DockAudio?) {
        if (audio != null) owner = audio.tabId
        _audio.value = audio
        schedule(INTERVAL_MS)
    }

    private fun schedule(delayMillis: Long) {
        handler.removeCallbacks(look)
        handler.postDelayed(look, delayMillis)
    }

    private companion object {
        const val TAG = "DockAudioTracker"
        const val INTERVAL_MS = 1_000L
        const val STALL_MS = 5_000L
        const val QUIET_LIMIT_MS = 30_000L
    }
}
