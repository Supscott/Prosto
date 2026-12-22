package com.jestk.browser.engine.media

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.webkit.WebView
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.domain.model.TabMediaInfo
import com.jestk.browser.domain.model.TabMediaProbe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Feeds the mini-player of the dock and the mute button of the tab menu: while one of them is open for a tab ([watch]
 * until [unwatch]) the page is probed every [POLL_INTERVAL_MS] ([TabMediaScripts.STATE]) and the answer is published
 * in [probe].
 *
 * The player appears for a tab once its media was heard playing (playing, not muted) while the menu was open, and
 * stays through mute. After a pause it stays for [PAUSE_HOLD_MS], so the user can resume, and then goes; playing again
 * brings it back. A tab muted from the menu has it again when the menu is reopened. A tab that is silent or paused at
 * first has none. The dock's mini-player opens only for a tab already heard playing and watches it with `holdPaused`:
 * a pause, however long, leaves the player in place.
 * All methods run on the main thread.
 */
internal class TabMediaPanel(
    private val webViewOf: (String) -> WebView?,
    private val handler: Handler = Handler(Looper.getMainLooper()),
    private val now: () -> Long = SystemClock::uptimeMillis,
    private val audioMute: TabAudioMute = WebViewAudioMute,
    /** Called before a command that may start the tab's media, so a paused WebView can be woken first. */
    private val onPlayRequested: (String) -> Unit = {},
) {
    private val _probe = MutableStateFlow<TabMediaProbe?>(null)

    /** Null until the first answer for the watched tab, which is published even when the tab plays nothing. */
    val probe: StateFlow<TabMediaProbe?> = _probe

    /** Tabs muted from the menu. Their media keeps playing silently; the sound comes back when the tab is shown. */
    private val mutedTabs = mutableSetOf<String>()

    fun isMutedFromMenu(tabId: String): Boolean = tabId in mutedTabs

    private var watched: String? = null

    /** A menu or the dock's player is open, for whichever tab. */
    val isOpen: Boolean get() = watched != null

    /** The menu of [tabId] is open. */
    fun isWatching(tabId: String): Boolean = watched == tabId

    private var heardPlaying = false
    private var holdPaused = false
    private var lastPlayingAt = 0L
    private var lastInfo: TabMediaInfo? = null
    private var generation = 0
    private val poll = Runnable { probe() }

    fun watch(tabId: String, holdPaused: Boolean = false) {
        reset()
        watched = tabId
        this.holdPaused = holdPaused
        heardPlaying = holdPaused || tabId in mutedTabs
        lastPlayingAt = now()
        if (webViewOf(tabId) == null) _probe.value = TabMediaProbe(tabId, null) else probe()
    }

    fun unwatch() = reset()

    fun send(tabId: String, command: TabMediaCommand) {
        val webView = webViewOf(tabId) ?: return
        if (command is TabMediaCommand.SetMuted) {
            if (!audioMute.isSupported) return
            audioMute.set(webView, command.muted)
            if (command.muted) mutedTabs += tabId else mutedTabs -= tabId
        } else {
            val script = TabMediaScripts.command(command) ?: return
            if (command.mayStartMedia()) onPlayRequested(tabId)
            evaluate(webView, script, null)
        }
        if (command is TabMediaCommand.SetPlaying && watched == tabId) lastPlayingAt = now()
        if (watched == tabId) {
            handler.removeCallbacks(poll)
            handler.postDelayed(poll, SETTLE_DELAY_MS)
        }
    }

    private fun TabMediaCommand.mayStartMedia(): Boolean =
        when (this) {
            is TabMediaCommand.SetPlaying -> playing
            TabMediaCommand.Previous, TabMediaCommand.Next -> true
            is TabMediaCommand.SeekTo, is TabMediaCommand.SetMuted -> false
        }

    /** [tabId] is on screen again: its page gets its sound back, since nothing there says it was muted. */
    fun onTabShown(tabId: String) {
        if (!mutedTabs.remove(tabId)) return
        val webView = webViewOf(tabId) ?: return
        audioMute.set(webView, false)
    }

    private fun reset() {
        generation++
        watched = null
        heardPlaying = false
        holdPaused = false
        lastInfo = null
        handler.removeCallbacks(poll)
        _probe.value = null
    }

    private fun probe() {
        val tabId = watched ?: return
        val webView = webViewOf(tabId) ?: return reset()
        val current = generation
        evaluate(webView, TabMediaScripts.STATE) { raw ->
            if (current != generation) return@evaluate
            val parsed = parseTabMediaInfo(tabId, raw)
            if (parsed != null && parsed.isPlaying && !parsed.isMuted) heardPlaying = true
            if (parsed != null && parsed.isPlaying) lastPlayingAt = now()
            if (parsed != null) lastInfo = parsed
            // The button shows and undoes the menu's own mute, not what the page did to its elements.
            val shown = shownInfo(parsed)?.copy(isMuted = tabId in mutedTabs, canMute = audioMute.isSupported)
            _probe.value = TabMediaProbe(tabId, shown)
            handler.removeCallbacks(poll)
            handler.postDelayed(poll, POLL_INTERVAL_MS)
        }
    }

    /** The player's state: the page's answer while it plays, the last known one for [PAUSE_HOLD_MS] after it stopped. */
    private fun shownInfo(parsed: TabMediaInfo?): TabMediaInfo? {
        if (!heardPlaying) return null
        if (parsed?.isPlaying == true) return parsed
        if (!holdPaused && now() - lastPlayingAt >= PAUSE_HOLD_MS) {
            heardPlaying = false
            return null
        }
        return parsed ?: lastInfo?.copy(isPlaying = false)
    }

    private fun evaluate(webView: WebView, script: String, callback: ((String?) -> Unit)?) {
        try {
            webView.evaluateJavascript(script, callback)
        } catch (t: Throwable) {
            Log.w(TAG, "Media panel script failed", t)
            callback?.invoke(null)
        }
    }

    private companion object {
        const val TAG = "TabMediaPanel"
        const val POLL_INTERVAL_MS = 1_000L
        const val SETTLE_DELAY_MS = 300L
        const val PAUSE_HOLD_MS = 8_000L
    }
}

/** Parses the raw `evaluateJavascript` answer of [TabMediaScripts.STATE]: a JSON string holding a JSON object, or `null`. */
internal fun parseTabMediaInfo(tabId: String, raw: String?): TabMediaInfo? {
    if (raw.isNullOrBlank() || raw == "null") return null
    return try {
        val json = JSONObject(JSONTokener(raw).nextValue() as? String ?: return null)
        TabMediaInfo(
            tabId = tabId,
            isPlaying = json.optBoolean("playing"),
            isMuted = json.optBoolean("muted"),
            positionSeconds = json.optDouble("t", 0.0).takeIf { it.isFinite() } ?: 0.0,
            durationSeconds = if (json.isNull("d")) null else json.optDouble("d").takeIf { it.isFinite() && it > 0 },
            title = json.optStringOrNull("title"),
            artist = json.optStringOrNull("artist"),
            artworkUrl = json.optStringOrNull("art")?.takeIf { it.startsWith("https://") },
            canPrevious = json.optBoolean("prev"),
            canNext = json.optBoolean("next"),
        )
    } catch (_: Exception) {
        null
    }
}

private fun JSONObject.optStringOrNull(name: String): String? =
    if (isNull(name)) null else optString(name).trim().takeIf { it.isNotEmpty() }
