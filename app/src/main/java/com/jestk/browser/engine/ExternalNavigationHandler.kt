package com.jestk.browser.engine

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** Hands a tab's navigations over to native apps: decides whether to offer one. */
internal class ExternalNavigationHandler(
    private val tabId: String,
    private val hooks: WebViewClientHooks,
    /** Runs the PackageManager lookups; they must not block the UI thread. */
    private val executor: Executor,
    /** Identifies the page the tab is on; a fallback page is loaded only while it stays the same. */
    private val currentPage: (WebView) -> Any,
) {

    /**
     * Resolves [url] and offers the native app when one can handle it.
     *
     * @param allowFallbackNavigation when `false` (e.g. a subframe request), the site-provided
     *        `browser_fallback_url` is not loaded into the top-level WebView.
     * @param userInitiated whether the navigation came from a user gesture (a tap on a link) as
     *        opposed to a script redirect or a page load. A deliberate tap must be able to re-offer
     *        the app even after an earlier hint timed out.
     * @return `true` when the WebView must not navigate to [url] itself.
     */
    fun handle(
        view: WebView?,
        url: String,
        allowFallbackNavigation: Boolean,
        userInitiated: Boolean,
    ): Boolean {
        val isEnabled = hooks.isOpenInAppsEnabled?.invoke() ?: true
        if (!isEnabled) {
            return if (JestkWebViewClient.isWebUrl(url)) false else true
        }

        val context = view?.context ?: return false
        if (JestkWebViewClient.isWebUrl(url)) {
            // Tapped app-only links ask first (DedicatedAppLinks); other web URLs load, maybe with a hint.
            if (userInitiated && allowFallbackNavigation && DedicatedAppLinks.offer(context, url, tabId, hooks.onExternalAppOffered)) return true
            offerAppInBackground(context, url, userInitiated)
            return false
        }
        val scheme = Uri.parse(url.trim()).scheme?.lowercase()
        if (scheme == null || scheme in ExternalAppResolver.INTERNAL_SCHEMES) return false
        handOffInBackground(view, url, allowFallbackNavigation, userInitiated)
        // The WebView cannot load a non-web URL itself, whatever the lookup finds.
        return true
    }

    private fun handOffInBackground(
        view: WebView,
        url: String,
        allowFallbackNavigation: Boolean,
        userInitiated: Boolean,
    ) {
        val context = view.context
        val startedOn = currentPage(view)
        executor.execute {
            val resolution = ExternalAppResolver.resolve(context, url, tabId)
            onMainThread {
                if (resolution is ExternalAppResolution.Offer) {
                    // A deliberate tap on the site's own "Open app" control asks for confirmation
                    // instead of showing the passive hint that disappears after a few seconds.
                    val prompt = if (isDeliberateAppHandoff(resolution, userInitiated)) {
                        resolution.prompt.copy(requiresConfirmation = true)
                    } else {
                        resolution.prompt
                    }
                    hooks.onExternalAppOffered?.invoke(tabId, prompt, userInitiated)
                } else if (resolution is ExternalAppResolution.BrowserFallback) {
                    if (allowFallbackNavigation && currentPage(view) == startedOn) view.loadUrl(resolution.url)
                }
            }
        }
    }

    /** Offers an app for a page the WebView is loading itself. */
    fun checkExternalAppOffer(
        view: WebView?,
        url: String,
    ) {
        if (hooks.isOpenInAppsEnabled?.invoke() == false) return
        val context = view?.context ?: return
        offerAppInBackground(context, url, userInitiated = false)
    }

    private fun isDeliberateAppHandoff(
        resolution: ExternalAppResolution.Offer,
        userInitiated: Boolean,
    ): Boolean =
        userInitiated &&
            resolution.isCustomScheme &&
            resolution.prompt.isInstalled &&
            !resolution.prompt.intentUri.startsWith("market:")

    private fun offerAppInBackground(
        context: Context,
        url: String,
        userInitiated: Boolean,
    ) {
        executor.execute {
            val resolution = ExternalAppResolver.resolve(context, url, tabId)
            if (resolution !is ExternalAppResolution.Offer) return@execute
            onMainThread { hooks.onExternalAppOffered?.invoke(tabId, resolution.prompt, userInitiated) }
        }
    }

    private fun onMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post { block() }
    }

    companion object {
        private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

        val DEFAULT_EXECUTOR: Executor by lazy {
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "external-app-resolver").apply { isDaemon = true }
            }
        }
    }
}
