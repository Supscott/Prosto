package com.jestk.browser.ui.viewmodel

import android.net.Uri
import com.jestk.browser.domain.model.HttpAuthPrompt
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.engine.HttpAuthRequest

/**
 * Holds the one HTTP sign-in the user is asked about. Only the visible active tab may ask; requests
 * of the same tab, host and realm that arrive meanwhile (frames, images) get the same answer, any
 * other is cancelled. Nothing is stored: WebView itself remembers the sign-in while the app runs.
 * Main thread only.
 */
internal class HttpAuthController(
    private val getState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
) {
    private class Pending(val tabId: String, val host: String, val realm: String) {
        val requests = mutableListOf<HttpAuthRequest>()
    }

    private var pending: Pending? = null
    private var promptCount = 0

    fun onRequest(tabId: String, request: HttpAuthRequest) {
        pending?.takeIf { it.tabId == tabId && it.host == request.host && it.realm == request.realm }?.let {
            it.requests += request
            return
        }
        val state = getState()
        val hidden = state.activeTabId != tabId ||
            state.activeOverlay != OverlayType.NONE || state.activeScreen != ScreenType.NONE
        if (hidden || pending != null || state.tabs.none { it.id == tabId }) {
            request.cancel()
            return
        }
        pending = Pending(tabId, request.host, request.realm).also { it.requests += request }
        val prompt = HttpAuthPrompt(++promptCount, tabId, request.host)
        updateUiState { it.copy(httpAuthPrompt = prompt) }
    }

    fun submit(username: String, password: String) = close()?.forEach { it.proceed(username, password) }

    fun cancel() = close()?.forEach { it.cancel() }

    /** A subresource can ask before its page reports the start, so only another host ends the question. */
    fun onPageStarted(tabId: String, url: String) {
        val entry = pending?.takeIf { it.tabId == tabId } ?: return
        if (!Uri.parse(url).host.equals(entry.host, ignoreCase = true)) cancel()
    }

    fun onStateChanged(state: BrowserUiState) {
        val entry = pending ?: return
        if (state.activeTabId != entry.tabId || state.tabs.none { it.id == entry.tabId }) cancel()
    }

    private fun close(): List<HttpAuthRequest>? {
        val entry = pending ?: return null
        pending = null
        updateUiState { it.copy(httpAuthPrompt = null) }
        return entry.requests
    }
}
