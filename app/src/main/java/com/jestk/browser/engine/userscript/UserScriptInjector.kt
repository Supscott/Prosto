package com.jestk.browser.engine.userscript

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.jestk.browser.R
import com.jestk.browser.domain.model.UserScript

private const val TAG = "UserScriptInjector"

/** What a WebView has registered, kept as one of its tags. */
private class InstalledScripts(val codes: List<String>, val handlers: List<ScriptHandler>)

/** User scripts need document-start injection; an outdated Android System WebView lacks it. */
fun areUserScriptsSupported(): Boolean = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

@SuppressLint("RequiresFeature")
private fun registerAtDocumentStart(webView: WebView, source: String): ScriptHandler? =
    if (areUserScriptsSupported()) WebViewCompat.addDocumentStartJavaScript(webView, source, setOf("*")) else null

/**
 * Makes [webView] run exactly [scripts], in their order, in the documents it loads from now on.
 * One registration each, so a script with a syntax error stops only itself. Main thread only.
 */
@SuppressLint("RequiresFeature")
internal fun syncUserScripts(
    webView: WebView,
    scripts: List<UserScript>,
    register: (WebView, String) -> ScriptHandler? = ::registerAtDocumentStart,
) {
    val installed = webView.getTag(R.id.user_scripts) as? InstalledScripts
    val codes = scripts.map { it.code }
    if (installed?.codes.orEmpty() == codes) return
    // A handler exists only where the feature does.
    installed?.handlers?.forEach { handler ->
        runCatching { handler.remove() }.onFailure { Log.w(TAG, "Failed to remove a user script", it) }
    }
    val handlers =
        codes.mapNotNull { code ->
            runCatching { register(webView, UserScriptSource.build(code)) }
                .onFailure { Log.w(TAG, "Failed to add a user script", it) }
                .getOrNull()
        }
    webView.setTag(R.id.user_scripts, InstalledScripts(codes, handlers))
}
