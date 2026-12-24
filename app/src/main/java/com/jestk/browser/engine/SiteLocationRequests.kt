package com.jestk.browser.engine

import android.net.Uri
import android.webkit.GeolocationPermissions
import com.jestk.browser.domain.model.SiteResource

private fun originKeyOf(url: String): String? = Uri.parse(url).let { siteOriginKey(it.scheme, it.host, it.port) }

/**
 * The location requests of one WebView. WebView asks again on every call of the page, so calls that
 * arrive while the user is deciding are answered together, and an allowed origin is not asked again
 * until the tab leaves the site. Nothing is retained in WebView itself. Main thread only.
 */
internal class SiteLocationRequests(
    private val onRequest: (SitePermissionRequest) -> Unit,
    private val onCanceled: (SitePermissionRequest) -> Unit,
) {
    private inner class Request(private val rawOrigin: String) : SitePermissionRequest {
        override val origin = originKeyOf(rawOrigin).orEmpty()
        override val host = Uri.parse(rawOrigin).host.orEmpty()
        override val resources = setOf(SiteResource.LOCATION)
        val callbacks = mutableListOf<GeolocationPermissions.Callback>()

        override fun grant(allowed: Set<SiteResource>) {
            allowedOrigins += rawOrigin
            answer(true)
        }

        override fun deny() = answer(false)

        fun isFor(other: String) = other == rawOrigin

        private fun answer(allow: Boolean) {
            if (waiting === this) waiting = null
            callbacks.forEach { it.invoke(rawOrigin, allow, false) }
            callbacks.clear()
        }
    }

    private var waiting: Request? = null
    private val allowedOrigins = mutableSetOf<String>()

    fun onShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
        if (origin in allowedOrigins) {
            callback.invoke(origin, true, false)
            return
        }
        waiting?.takeIf { it.isFor(origin) }?.let {
            it.callbacks += callback
            return
        }
        val request = Request(origin)
        request.callbacks += callback
        if (waiting == null) waiting = request
        onRequest(request)
    }

    /** The page withdrew its request. */
    fun cancel() {
        val request = waiting ?: return
        waiting = null
        onCanceled(request)
    }

    /** A document of [url] started; one of the same origin keeps what it may already have asked. */
    fun onDocumentStarted(url: String) {
        val origin = originKeyOf(url)
        if (waiting?.origin != origin) cancel()
        allowedOrigins.removeAll { originKeyOf(it) != origin }
    }
}
