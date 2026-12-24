package com.jestk.browser.engine

import android.net.Uri
import android.webkit.GeolocationPermissions
import com.jestk.browser.domain.model.SiteResource

/**
 * The location requests of one WebView. WebView asks again on every call of the page, so calls that
 * arrive while the user is deciding are answered together, and an allowed origin is not asked again
 * until the page is left. Nothing is retained in WebView itself. Main thread only.
 */
internal class SiteLocationRequests(
    private val onRequest: (SitePermissionRequest) -> Unit,
    private val onCanceled: (SitePermissionRequest) -> Unit,
) {
    private inner class Request(private val rawOrigin: String) : SitePermissionRequest {
        private val uri = Uri.parse(rawOrigin)
        override val origin = siteOriginKey(uri.scheme, uri.host, uri.port).orEmpty()
        override val host = uri.host.orEmpty()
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

    /** The page withdrew its request or is gone. */
    fun cancel() {
        val request = waiting ?: return
        waiting = null
        onCanceled(request)
    }

    fun onDocumentStarted() {
        cancel()
        allowedOrigins.clear()
    }
}
