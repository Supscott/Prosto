package com.jestk.browser.engine.adblock

import android.util.Log
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.webkit.Profile
import java.util.concurrent.ConcurrentHashMap

/**
 * Applies the network policy to requests made by service workers (YouTube, many news PWAs), which
 * never reach a tab's `shouldInterceptRequest`. Every WebView profile has a controller of its own, and
 * `ServiceWorkerController.getInstance()` is only the default profile's: a client set there never sees
 * the workspaces' workers (APP-614). So [attach] runs for each profile a WebView gets.
 */
object ServiceWorkerBlocking {
    /** What the clients ask when a request arrives; may be called on any thread. */
    class Hooks(
        val adsEnabled: () -> Boolean,
        val trackersEnabled: () -> Boolean,
        /** The workspaces whose tabs may use the profile of this name: all of them for incognito. */
        val workspaceIds: (profileName: String) -> List<String>,
    )

    private val attached = ConcurrentHashMap.newKeySet<String>()

    /** Set by the UI layer that owns the settings; until then the requests load unchecked. */
    @Volatile
    var hooks: Hooks? = null

    /** Sets the client of [profile] on the first call for its name. Main thread only. */
    fun attach(profile: Profile) {
        val name = profile.name
        if (!attached.add(name)) return
        try {
            profile.serviceWorkerController.setServiceWorkerClient(client(name))
        } catch (t: Throwable) {
            attached.remove(name)
            Log.w(TAG, "Could not set the service-worker client", t)
        }
    }

    /** [attach] for a WebView without multi-profile support: everything runs in the default profile. */
    fun attachDefault() {
        if (!attached.add(Profile.DEFAULT_PROFILE_NAME)) return
        try {
            ServiceWorkerController.getInstance().setServiceWorkerClient(client(Profile.DEFAULT_PROFILE_NAME))
        } catch (t: Throwable) {
            attached.remove(Profile.DEFAULT_PROFILE_NAME)
            Log.w(TAG, "Could not set the service-worker client", t)
        }
    }

    internal fun client(profileName: String, siteAllowlist: SiteAllowlist = SiteAllowlist.shared) = object : ServiceWorkerClient() {
        private val interceptor = NetworkRequestInterceptor(
            adsEnabled = { hooks?.adsEnabled?.invoke() == true },
            trackersEnabled = { hooks?.trackersEnabled?.invoke() == true },
            siteAllowlist = siteAllowlist,
        )

        override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? {
            val workspaceIds = hooks?.workspaceIds?.invoke(profileName) ?: return null
            // A worker only gets the navigations of its own site, and a page is never blocked on its own site.
            if (isDocument(request)) return null
            // No tab: the site comes from Referer/Origin.
            return interceptor.intercept(
                request,
                tabUrl = null,
                workspaceIds = workspaceIds + null,
                blockedUrls = BlockedUrlLog.serviceWorkers,
            )
        }
    }

    private fun isDocument(request: WebResourceRequest): Boolean {
        val url = request.url?.toString() ?: return false
        val type = RequestClassifier.type(url, request.isForMainFrame, request.requestHeaders ?: emptyMap(), request.method ?: "GET")
        return type == RequestType.DOCUMENT || type == RequestType.SUBDOCUMENT
    }

    internal fun resetForTest() {
        attached.clear()
        hooks = null
    }

    private const val TAG = "ServiceWorkerBlocking"
}
