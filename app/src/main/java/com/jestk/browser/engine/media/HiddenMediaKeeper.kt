package com.jestk.browser.engine.media

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Lets a tab that plays audible media keep playing after the user switches to another tab, when
 * the Background playback setting is on (PRO-524). Other hidden tabs are paused as before; with the
 * setting off the media of a hidden tab is paused by script too, since `onPause` alone does not always silence it.
 *
 * When a tab is hidden, [onTabHidden] asks its page once whether audible media is playing
 * ([MediaPageScripts.PROBE], Chrome's audibility rule). If so, the tab is kept: its WebView is not
 * paused and [playingTabIds] holds it for the dock's audio icon. Kept tabs are polled every
 * [POLL_INTERVAL_MS]; a tab whose media stopped, a tab shown again and a setting switched off all
 * release it. A tab that is also muted from its menu is easily forgotten: its media is paused after
 * [MUTED_PAUSE_AFTER_MS] (PRO-548). While the menu of a kept tab is open nothing is released: a site like YouTube
 * unloads its video once the page is hidden, and play in the menu could not resume it. All methods run on the main thread.
 */
internal class HiddenMediaKeeper(
    private val webViewOf: (String) -> WebView?,
    private val protectFromEviction: (tabId: String, protect: Boolean) -> Unit = { _, _ -> },
    private val handler: Handler = Handler(Looper.getMainLooper()),
    private val isMutedFromMenu: (String) -> Boolean = { false },
    private val isMenuOpen: (String) -> Boolean = { false },
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
    /** [onTabShown] of a tab: lets the tab menu give back the sound it took. */
    private val onShown: (String) -> Unit = {},
) {
    /** Whether the Background playback setting is on; read at every decision. */
    var isEnabled: () -> Boolean = { false }

    private val _playingTabIds = MutableStateFlow<Set<String>>(emptySet())

    /** Hidden tabs that are being kept playing. */
    val playingTabIds: StateFlow<Set<String>> = _playingTabIds

    /** Kept tabs that are muted from the menu, with the time that was first seen. */
    private val mutedSince = mutableMapOf<String, Long>()

    private val poll = Runnable { pollKept() }

    /** [webView] of [tabId] was just hidden; [pause] pauses it the way every hidden tab is paused. */
    fun onTabHidden(tabId: String, webView: WebView, pause: () -> Unit) {
        if (!isEnabled()) {
            // Media plays in a hidden tab only with the setting on: a plain onPause leaves <audio> playing on some WebViews.
            evaluate(webView, MediaPageScripts.PAUSE, null)
            pause()
            return
        }
        probe(webView) { state ->
            when {
                webView.visibility != View.GONE -> Unit // shown again meanwhile: it resumed already
                state == MediaPageState.PLAYING && isEnabled() -> keep(tabId)
                else -> pause()
            }
        }
    }

    /** [tabId] is on screen again. */
    fun onTabShown(tabId: String) {
        release(tabId)
        onShown(tabId)
    }

    /**
     * The tab menu is about to start the media of [tabId]. A muted tab may have been released before its menu opened,
     * and Chromium soon stops a video started in a paused WebView: wake it and keep it again. If nothing plays after
     * all, it is released once the menu is closed.
     */
    fun onPlayRequested(tabId: String) {
        val webView = webViewOf(tabId) ?: return
        if (!isEnabled() || webView.visibility != View.GONE || tabId in _playingTabIds.value) return
        try {
            webView.onResume()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to resume WebView", t)
        }
        keep(tabId)
    }

    private fun keep(tabId: String) {
        if (tabId in _playingTabIds.value) return
        protectFromEviction(tabId, true)
        _playingTabIds.update { it + tabId }
        isMutedTooLong(tabId) // starts the count for a tab muted before it was hidden
        handler.removeCallbacks(poll)
        handler.postDelayed(poll, POLL_INTERVAL_MS)
    }

    private fun release(tabId: String) {
        mutedSince.remove(tabId)
        if (tabId !in _playingTabIds.value) return
        protectFromEviction(tabId, false)
        _playingTabIds.update { it - tabId }
    }

    private fun isMutedTooLong(tabId: String): Boolean {
        if (!isMutedFromMenu(tabId)) {
            mutedSince.remove(tabId)
            return false
        }
        val now = elapsedRealtime()
        return now - mutedSince.getOrPut(tabId) { now } >= MUTED_PAUSE_AFTER_MS
    }

    private fun pollKept() {
        for (tabId in _playingTabIds.value) {
            val webView = webViewOf(tabId)
            if (webView == null || webView.visibility != View.GONE) {
                release(tabId)
                continue
            }
            if (isMenuOpen(tabId)) continue
            if (!isEnabled() || isMutedTooLong(tabId)) {
                // Stop the media itself, a plain onPause does not always do it.
                evaluate(webView, MediaPageScripts.PAUSE, null)
                release(tabId)
                pauseQuietly(webView)
                continue
            }
            probe(webView) { state ->
                if (tabId in _playingTabIds.value && state != MediaPageState.PLAYING && !isMenuOpen(tabId)) {
                    release(tabId)
                    if (webView.visibility == View.GONE) pauseQuietly(webView)
                }
            }
        }
        if (_playingTabIds.value.isNotEmpty()) handler.postDelayed(poll, POLL_INTERVAL_MS)
    }

    private fun probe(webView: WebView, onState: (MediaPageState) -> Unit) {
        evaluate(webView, MediaPageScripts.PROBE) { raw -> onState(MediaPageState.parse(raw)) }
    }

    private fun evaluate(webView: WebView, script: String, callback: ((String?) -> Unit)?) {
        try {
            webView.evaluateJavascript(script, callback)
        } catch (t: Throwable) {
            Log.w(TAG, "Media probe failed", t)
            callback?.invoke(null)
        }
    }

    private fun pauseQuietly(webView: WebView) {
        try {
            webView.onPause()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to pause WebView", t)
        }
    }

    private companion object {
        const val TAG = "HiddenMediaKeeper"
        const val POLL_INTERVAL_MS = 3_000L
        const val MUTED_PAUSE_AFTER_MS = 30_000L
    }
}
