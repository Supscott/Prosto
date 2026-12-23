package com.jestk.browser.engine

import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebStorageCompat
import androidx.webkit.WebViewFeature
import com.jestk.browser.domain.model.SiteDataSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

private const val TAG = "SiteData"

/** The data sites keep in WebView, per profile (PRO-530). */
interface SiteDataControls {
    /** False on a WebView without profiles: all workspaces then share one store. */
    val isPerWorkspace: Boolean

    suspend fun sizes(profileNames: List<String>): Map<String, SiteDataSize?>

    /**
     * Clears cookies and site data ([siteData]) and the HTTP [cache] of [profileName]. The pages of
     * [tabIds] are reloaded after their site data is gone: the storage was closed under them.
     */
    suspend fun clear(
        profileName: String,
        siteData: Boolean,
        cache: Boolean,
        tabIds: List<String>,
    )
}

/** The cookies and web storage of one profile. */
internal class SiteStore(
    val cookies: CookieManager,
    val storage: WebStorage,
)

class WebViewSiteData internal constructor(
    private val pool: WebViewPool,
    private val newWebView: () -> WebView,
    private val storeOf: (profileName: String?) -> SiteStore?,
    private val siteDeleter: SiteDeleter = WebViewSiteDeleter,
) : SiteDataControls {
    constructor(pool: WebViewPool) : this(pool, { WebView(pool.applicationContext) }, ::siteStore)

    override val isPerWorkspace: Boolean by lazy { runCatching { pool.isMultiProfileSupported() }.getOrDefault(false) }

    override suspend fun sizes(profileNames: List<String>): Map<String, SiteDataSize?> =
        withContext(Dispatchers.IO) {
            val context = pool.applicationContext
            readSiteDataSizes(context.dataDir, context.cacheDir, profileNames, isPerWorkspace)
        }

    // CookieManager, WebStorage and WebView are @UiThread.
    override suspend fun clear(
        profileName: String,
        siteData: Boolean,
        cache: Boolean,
        tabIds: List<String>,
    ) = withContext(Dispatchers.Main) {
        // Pictures of pages the data showed go with it.
        SiteSnapshots.deleteAll()
        val name = profileName.takeIf { isPerWorkspace }
        // A profile that was never made has nothing to clear.
        val store = storeOf(name) ?: return@withContext
        // Only newer WebViews can delete service workers and Cache Storage.
        val canDeleteAll = siteDeleter.isSupported
        if (siteData && cache && canDeleteAll) {
            suspendCancellableCoroutine { done ->
                WebStorageCompat.deleteBrowsingData(store.storage) { done.resume(Unit) }
            }
        } else {
            if (siteData) clearSiteData(store, canDeleteAll)
            if (cache) clearCache(name)
        }
        if (siteData) reload(tabIds)
    }

    private suspend fun clearSiteData(
        store: SiteStore,
        canDeleteAll: Boolean,
    ) {
        suspendCancellableCoroutine { done -> store.cookies.removeAllCookies { done.resume(Unit) } }
        store.cookies.flush()
        // Site by site, so the cache of the other sites stays. The list comes before deleteAllData, and all
        // are awaited: a page reloaded earlier would come back from its old service worker.
        if (canDeleteAll) {
            coroutineScope {
                siteDeleter.originsOf(store.storage).forEach { origin -> launch { deleteSite(store.storage, origin) } }
            }
        }
        store.storage.deleteAllData()
    }

    private suspend fun deleteSite(
        storage: WebStorage,
        origin: String,
    ) = suspendCancellableCoroutine { done ->
        try {
            siteDeleter.delete(storage, origin) { done.resume(Unit) }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to delete the data of a site", e)
            done.resume(Unit)
        }
    }

    /** `clearCache` empties the disk cache of the profile of the WebView it is called on. */
    private fun clearCache(profileName: String?) {
        val webView = newWebView()
        try {
            if (profileName != null) pool.profileApplier(webView, profileName)
            webView.clearCache(true)
        } finally {
            webView.destroy()
        }
    }

    private fun reload(tabIds: List<String>) {
        tabIds.forEach { tabId ->
            val webView = pool.getWebView(tabId)
            if (webView == null) {
                // It restores its saved history from the cache, which would show the old page.
                WebViewStateStore.markReloadPending(tabId, isIncognito = false)
            } else if (pool.hasPage(webView)) {
                webView.reload()
            }
        }
    }
}

/** Deletes everything one site keeps, service workers and Cache Storage included. */
internal interface SiteDeleter {
    val isSupported: Boolean

    suspend fun originsOf(storage: WebStorage): List<String>

    fun delete(
        storage: WebStorage,
        origin: String,
        onDone: () -> Unit,
    )
}

private object WebViewSiteDeleter : SiteDeleter {
    override val isSupported: Boolean
        get() = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA) }.getOrDefault(false)

    override suspend fun originsOf(storage: WebStorage): List<String> =
        suspendCancellableCoroutine { done ->
            storage.getOrigins { origins ->
                done.resume(origins?.values.orEmpty().mapNotNull { (it as? WebStorage.Origin)?.origin })
            }
        }

    override fun delete(
        storage: WebStorage,
        origin: String,
        onDone: () -> Unit,
    ) {
        WebStorageCompat.deleteBrowsingDataForSite(storage, origin) { onDone() }
    }
}

/** The store of [profileName], or the shared one for null. Null when the profile does not exist. */
private fun siteStore(profileName: String?): SiteStore? {
    if (profileName == null) return SiteStore(CookieManager.getInstance(), WebStorage.getInstance())
    val profile = ProfileStore.getInstance().getProfile(profileName) ?: return null
    return SiteStore(profile.cookieManager, profile.webStorage)
}
