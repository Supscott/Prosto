package com.jestk.browser.engine.builder

import android.content.Context
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.json.JSONTokener

private const val TIMEOUT_MS = 15_000L

/**
 * Runs `check.js` over generated JavaScript in a blank WebView of its own, so no site can tamper
 * with the check. Returns what is wrong, or null.
 */
internal object BuilderCodeCheck {
    suspend fun problem(context: Context, code: String): String? {
        if (code.toByteArray().size > CssCheck.MAX_BYTES) return "js is longer than 20 KB"
        return withContext(Dispatchers.Main) {
            val webView = WebView(context.applicationContext)
            try {
                webView.settings.javaScriptEnabled = true
                withTimeout(TIMEOUT_MS) {
                    suspendCancellableCoroutine { loaded ->
                        webView.webViewClient =
                            object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String?) {
                                    if (loaded.isActive) loaded.resume(Unit)
                                }

                                // The check times out and refuses the code; the app lives on.
                                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?) = true
                            }
                        webView.loadData("", "text/html", null)
                    }
                    webView.evaluate(BuilderAssets.read(context, "acorn.js"))
                    webView.evaluate(BuilderAssets.read(context, "check.js"))
                    val result = webView.evaluate("checkBuilderCode(acorn, ${JSONObject.quote(code)})")
                    // Anything but an explicit pass is a refusal.
                    when (val value = JSONTokener(result).nextValue()) {
                        JSONObject.NULL -> null
                        is String -> value
                        else -> "the code could not be checked"
                    }
                }
            } finally {
                webView.destroy()
            }
        }
    }

    private suspend fun WebView.evaluate(script: String): String =
        suspendCancellableCoroutine { continuation -> evaluateJavascript(script) { if (continuation.isActive) continuation.resume(it ?: "") } }
}
