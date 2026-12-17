package com.jestk.browser.ui.viewmodel.tabs

import android.os.SystemClock

/**
 * Keeps a page that crashes its renderer from reloading forever. The active tab gets a new WebView
 * and reloads at once, which is enough for a single crash; when it crashes again soon after, the
 * tab shows the crash screen and waits for the user. Main thread only.
 */
internal class RendererCrashes(
    private val ctx: TabCoordinatorContext,
) {
    /** Per tab, when its page last crashed on screen. */
    private val lastCrashAtMs = mutableMapOf<String, Long>()

    /**
     * The tabs share a renderer, so every live one reports the crash of a single page. Those in
     * the background only reload when they are opened, so only the active tab can loop.
     */
    fun handleRendererGone(tabId: String) {
        val state = ctx.getCurrentState()
        if (state.activeTabId != tabId || state.activeTab?.isHomeTab != false) return
        val now = SystemClock.elapsedRealtime()
        val previous = lastCrashAtMs.put(tabId, now) ?: return
        if (now - previous <= REPEAT_WINDOW_MS) show(tabId)
    }

    /** A page loads in [tabId] again. Its next crash may still be a repeated one. */
    fun clear(tabId: String) {
        if (tabId !in ctx.getCurrentState().crashedTabIds) return
        ctx.updateUiState { it.copy(crashedTabIds = it.crashedTabIds - tabId) }
    }

    /** [tabId] goes to an address the user chose, which gets its own silent reload. */
    fun forget(tabId: String) {
        lastCrashAtMs.remove(tabId)
        clear(tabId)
    }

    private fun show(tabId: String) {
        ctx.endTabLoad(tabId)
        ctx.updateUiState {
            it.copy(
                crashedTabIds = it.crashedTabIds + tabId,
                isBottomBarVisible = true,
                // The history died with the WebView.
                canGoBack = false,
                canGoForward = false,
            )
        }
    }

    companion object {
        const val REPEAT_WINDOW_MS = 60_000L
    }
}
