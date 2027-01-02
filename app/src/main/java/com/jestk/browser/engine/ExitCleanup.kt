package com.jestk.browser.engine

import android.content.SharedPreferences
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import com.jestk.browser.domain.model.ClearOnExit

private const val TAG = "ExitCleanup"
/** The name of the preferences file [ExitCleanup] keeps its copy of the setting in. */
internal const val EXIT_CLEANUP_PREFS = "exit_cleanup"
private const val KEY_SITE_DATA = "site_data"
private const val KEY_HISTORY = "history"

/**
 * Deletes what the user asked to forget once the app was closed. Android tells an app nothing when it is
 * closed, so the deletion happens on the next open, before any page loads. An open is one where no window
 * of the app is alive and Android restores no state: after the app was swiped away, stopped or the phone
 * restarted. Android taking the process of an app in the background restores its state and deletes nothing.
 */
class ExitCleanup(
    // Read on the main thread before the database is; the stored setting is copied here.
    private val prefs: SharedPreferences,
    private val clearHistory: () -> Unit,
    private val clearSiteData: () -> Unit = ::deleteSiteData,
) {
    private var windows = 0

    fun remember(clear: ClearOnExit) {
        prefs.edit().putBoolean(KEY_SITE_DATA, clear.siteData).putBoolean(KEY_HISTORY, clear.history).apply()
    }

    /** Call from every browser window's onCreate, before it loads anything. Main thread only. */
    fun onWindowCreated(isRestored: Boolean) {
        val isNewOpen = windows++ == 0 && !isRestored
        if (!isNewOpen) return
        val siteData = prefs.getBoolean(KEY_SITE_DATA, false)
        val history = prefs.getBoolean(KEY_HISTORY, false)
        if (!siteData && !history) return
        // A tab's back and forward list is history: it goes with the history, and stays when only cookies go.
        if (history) WebViewStateStore.deleteAll() else WebViewStateStore.markSavedReloadPending()
        SiteSnapshots.deleteAll()
        if (siteData) clearSiteData()
        if (history) clearHistory()
    }

    fun onWindowDestroyed() {
        windows--
    }
}

/** Cookies and site data of every profile. Incognito profiles are deleted at the start of a process anyway. */
private fun deleteSiteData() {
    runCatching {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            ProfileStore.getInstance().allProfileNames.forEach(::wipeProfile)
        } else {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
    }.onFailure { Log.w(TAG, "Failed to delete site data", it) }
}
