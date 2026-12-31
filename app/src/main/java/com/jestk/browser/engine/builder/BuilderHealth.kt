package com.jestk.browser.engine.builder

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import com.jestk.browser.domain.model.BuilderScript
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import org.json.JSONArray

/**
 * Checks the saved scripts once per page load: does the page still hold what each one acts on, and
 * did it throw. Three bad loads in a row mark a script as broken. Main thread only.
 */
internal object BuilderHealth {
    /** Time for a page that builds itself after loading, and for the script's own report. */
    private const val SETTLE_MS = 5_000L

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val checks = WeakHashMap<WebView, Runnable>()

    fun onPageStarted(webView: WebView, scripts: List<BuilderScript>) {
        checks.remove(webView)?.let(handler::removeCallbacks)
        if (scripts.isNotEmpty()) BuilderStore.clearReports(scripts.map { it.id })
    }

    fun onPageFinished(webView: WebView, tabId: String, isPrivate: Boolean) {
        if (webView in checks || BuilderStore.scriptsFor(tabId, isPrivate).isEmpty()) return
        // The map is weak in the WebView, so its value must not hold the view.
        val view = WeakReference(webView)
        val check = Runnable { view.get()?.let { check(it, tabId) } }
        checks[webView] = check
        handler.postDelayed(check, SETTLE_MS)
    }

    private fun check(webView: WebView, tabId: String) {
        val url = webView.url ?: return
        val site = BuilderSite.of(url) ?: return
        val trial = BuilderStore.trial.value?.takeIf { it.tabId == tabId }?.script?.id
        val scripts =
            BuilderStore.scriptsFor(tabId, isPrivate = false).filter { script ->
                script.id != trial && script.origin == site.origin &&
                    script.paths.any { Regex(BuilderSource.pathPattern(it)).containsMatchIn(site.path) }
            }
        if (scripts.isEmpty()) return
        webView.evaluateJavascript(PageScripts.health(site.origin, scripts.map { it.selectors })) { result ->
            // "null": not a page to judge, such as an error page, a bot check or a sign-in form.
            val found = runCatching { JSONArray(result) }.getOrNull() ?: return@evaluateJavascript
            if (webView.url != url) return@evaluateJavascript
            scripts.forEachIndexed { index, script ->
                val threw = !BuilderStore.reports.value[script.id]?.error.isNullOrEmpty()
                BuilderStore.checked(script.id, found.optBoolean(index) && !threw, url)
            }
        }
    }
}
