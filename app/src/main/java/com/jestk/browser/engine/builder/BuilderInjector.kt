package com.jestk.browser.engine.builder

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import android.webkit.WebView
import androidx.webkit.JavaScriptExecutionWorld
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.jestk.browser.BuildConfig
import com.jestk.browser.R
import com.jestk.browser.domain.model.BuilderScript
import com.jestk.browser.engine.userscript.areUserScriptsSupported
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "BuilderInjector"
private const val WORLD = "prosto_scripts"
private const val BRIDGE = "prostoBridge"
private const val MAX_MESSAGE = 20_000

/** What a WebView has registered, kept as one of its tags. */
private class InstalledStyles(
    val keys: List<String>,
    val handlers: List<ScriptHandler>,
    val world: JavaScriptExecutionWorld?,
)

/**
 * Makes [webView] apply exactly [scripts] to the documents it loads from now on. Each is registered
 * for its exact origin; JavaScript runs in the `prosto_scripts` world, after the DOM is built.
 * Main thread only. Returns true when the registration changed.
 */
@SuppressLint("RequiresFeature")
internal fun syncBuilderScripts(webView: WebView, scripts: List<BuilderScript>): Boolean {
    val installed = webView.getTag(R.id.builder_scripts) as? InstalledStyles
    val keys = scripts.map { listOf(it.id, it.origin, it.paths.joinToString(), it.css, it.js.orEmpty()).joinToString("\n") }
    if (installed?.keys.orEmpty() == keys || !areUserScriptsSupported()) return false
    installed?.handlers?.forEach { handler ->
        runCatching { handler.remove() }.onFailure { Log.w(TAG, "Failed to remove a script", it) }
    }
    installed?.world?.let { world ->
        runCatching { WebViewCompat.removeWebMessageListener(webView, world, BRIDGE) }.onFailure { Log.w(TAG, "Failed to remove the bridge", it) }
    }
    val handlers = mutableListOf<ScriptHandler>()
    fun register(add: () -> ScriptHandler) {
        runCatching(add).onSuccess { handlers += it }.onFailure { Log.w(TAG, "Failed to add a script", it) }
    }
    scripts.filter { it.css.isNotBlank() }.forEach { script ->
        register { WebViewCompat.addDocumentStartJavaScript(webView, BuilderSource.build(script), setOf(script.origin)) }
    }
    val code = scripts.filter { it.js != null }
    // An older WebView has no separate world: the script does not run rather than run beside the site's code.
    val world =
        if (code.isEmpty() || !isBuilderJavaScriptSupported()) {
            null
        } else {
            runCatching { listen(webView, code) }.onFailure { Log.w(TAG, "Failed to add the bridge", it) }.getOrNull()
        }
    if (world != null) {
        val context = webView.context
        code.forEach { script ->
            register {
                WebViewCompat.addJavaScriptOnEvent(
                    webView,
                    BuilderSource.buildCode(context, script),
                    WebViewCompat.INJECTION_EVENT_DOCUMENT_END,
                    setOf(script.origin),
                    world,
                )
            }
        }
    }
    webView.setTag(R.id.builder_scripts, InstalledStyles(keys, handlers, world))
    return true
}

/** The only channel back from a script: what it found or failed at, and text to copy. */
@SuppressLint("RequiresFeature")
private fun listen(webView: WebView, scripts: List<BuilderScript>): JavaScriptExecutionWorld {
    val world = WebViewCompat.getExecutionWorld(webView, WORLD)
    val origins = scripts.map { it.id to it.origin }.toMap()
    val context = webView.context.applicationContext
    WebViewCompat.addWebMessageListener(webView, BRIDGE, origins.values.toSet(), world) { _, message, _, isMainFrame, _ ->
        val data = message.data?.takeIf { isMainFrame && it.length <= MAX_MESSAGE } ?: return@addWebMessageListener
        val json = runCatching { JSONObject(data) }.getOrNull() ?: return@addWebMessageListener
        val id = json.optString("id").takeIf { it in origins } ?: return@addWebMessageListener
        when (json.optString("type")) {
            "report" -> BuilderStore.report(id, BuilderReport(json.optInt("found"), json.optString("error").take(200)))
            "copy" -> copy(context, json.optString("text"))
        }
    }
    return world
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Prosto", text))
}

/**
 * The sources of one script. The style leaves the frames, bot checks and sensitive pages alone, and
 * follows in-page navigation in and out of the script's paths. The sheet is adopted, not a `<style>`
 * element, so a page's Content Security Policy does not refuse it.
 */
internal object BuilderSource {
    fun pathPattern(path: String): String = "^" + path.split('*').joinToString(".*") { Regex("[\\\\^$.|?*+()\\[\\]{}]").replace(it) { m -> "\\" + m.value } } + "$"

    private fun paths(script: BuilderScript) = JSONArray(script.paths.map(::pathPattern))

    fun build(script: BuilderScript): String {
        // The app's own colours depend on whether the page is dark already; the rest of the style does not.
        val onLight = BuilderAnswer.APP_SHEETS.firstOrNull { it in script.css }.orEmpty()
        val ownCss = if (onLight.isEmpty()) script.css else script.css.replace(onLight, "")
        val onDark = if (onLight.isEmpty() || onLight == BuilderAnswer.DARK_CSS) "" else BuilderAnswer.SEPIA_ON_DARK_CSS
        return """
        (function (css, onLight, onDark, paths) {
          try {
            if (window.top !== window.self) return;
            if (location.pathname.indexOf('/cdn-cgi/challenge-platform') !== -1) return;
            var navigation_ = performance.getEntriesByType('navigation')[0];
            var status = navigation_ && navigation_.responseStatus;
            if (status === 403 || status === 429 || status === 503) return;
            ${PageScripts.SENSITIVE_PAGE}
            var make = function (text) { var made = new CSSStyleSheet(); made.replaceSync(text); return made; };
            var sheet = make(css);
            var lightSheet = onLight ? make(onLight) : null;
            var darkSheet = onDark ? make(onDark) : null;
            var set = function (which, isOn) {
              var sheets = document.adoptedStyleSheets;
              var has = sheets.indexOf(which) !== -1;
              if (isOn && !has) document.adoptedStyleSheets = sheets.concat(which);
              if (!isOn && has) document.adoptedStyleSheets = sheets.filter(function (s) { return s !== which; });
            };
            var isDarkAlready = function () {
              if (!document.body) return false;
              var canvas = document.createElement('canvas');
              canvas.width = canvas.height = 1;
              var pen = canvas.getContext('2d', { willReadFrequently: true });
              var light = function (color) {
                pen.clearRect(0, 0, 1, 1);
                pen.fillStyle = color;
                pen.fillRect(0, 0, 1, 1);
                var p = pen.getImageData(0, 0, 1, 1).data;
                return p[3] < 128 ? null : 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2];
              };
              var back = light(getComputedStyle(document.body).backgroundColor);
              if (back === null) back = light(getComputedStyle(document.documentElement).backgroundColor);
              // No background of its own: light text means the page sits on a dark canvas.
              return back === null ? light(getComputedStyle(document.body).color) > 180 : back < 80;
            };
            var update = function () {
              var isHere = paths.some(function (p) { return new RegExp(p).test(location.pathname); });
              var isBlocked = document.title === 'Just a moment...' || isSensitivePage();
              set(sheet, isHere && !isBlocked);
              if (!lightSheet) return;
              // Judged without our own colours: inverting a page that is already dark would light it up.
              set(lightSheet, false);
              if (darkSheet) set(darkSheet, false);
              var isDark = isDarkAlready();
              set(lightSheet, isHere && !isBlocked && !isDark);
              if (darkSheet) set(darkSheet, isHere && !isBlocked && isDark);
            };
            update();
            document.addEventListener('DOMContentLoaded', update, { once: true });
            window.addEventListener('load', update, { once: true });
            window.addEventListener('popstate', update);
            if (window.navigation) window.navigation.addEventListener('currententrychange', function () { setTimeout(update, 0); });
          } catch (e) {}
        })(${JSONObject.quote(ownCss)}, ${JSONObject.quote(onLight)}, ${JSONObject.quote(onDark)}, ${paths(script)});
        """.trimIndent()
    }

    /** The script's code inside the runtime that gives it `prosto` and takes the network away. */
    fun buildCode(context: Context, script: BuilderScript): String =
        buildString {
            appendLine("(function () {")
            appendLine(BuilderAssets.read(context, "runtime.js"))
            appendLine(PageScripts.SENSITIVE_PAGE)
            appendLine("runBuilderScript(${JSONObject.quote(script.id)}, ${paths(script)}, function (prosto) {")
            appendLine("'use strict';")
            appendLine(script.js.orEmpty())
            appendLine("});")
            append("})();")
        }
}

/** Stage 1: only a debug build holding the developer's key has the builder, on a WebView that can run it. */
fun isBuilderAvailable(): Boolean = (BuildConfig.OPENROUTER_API_KEY.isNotEmpty() || BuildConfig.BUILDER_SERVER_URL.isNotEmpty()) && areUserScriptsSupported()

/** JavaScript needs a world of its own; without it the builder makes styles only. */
fun isBuilderJavaScriptSupported(): Boolean = WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)
