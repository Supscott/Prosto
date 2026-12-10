package com.jestk.browser.engine

import android.content.SharedPreferences

private const val KEY = "reload_pending"

/**
 * The tabs that owe one reload (see [WebViewStateStore.markReloadPending]). Kept in [prefs], so a
 * mark survives process death; without [prefs] it lives in memory only.
 */
internal class ReloadPendingMarks(private val prefs: SharedPreferences?) {
    private val ids: MutableSet<String> by lazy { HashSet(prefs?.getStringSet(KEY, null).orEmpty()) }

    @Synchronized
    fun add(tabId: String) {
        if (ids.add(tabId)) persist()
    }

    /** Clears the mark of [tabId]; true when it had one. */
    @Synchronized
    fun remove(tabId: String): Boolean = ids.remove(tabId).also { removed -> if (removed) persist() }

    @Synchronized
    fun retainOnly(tabIds: Set<String>) {
        if (ids.retainAll(tabIds)) persist()
    }

    @Synchronized
    fun clear() {
        ids.clear()
        persist()
    }

    private fun persist() {
        // A copy: SharedPreferences keeps the set it is given.
        prefs?.edit()?.putStringSet(KEY, HashSet(ids))?.apply()
    }
}
