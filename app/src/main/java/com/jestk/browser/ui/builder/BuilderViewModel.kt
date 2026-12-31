package com.jestk.browser.ui.builder

import android.content.Context
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jestk.browser.BuildConfig
import com.jestk.browser.domain.model.BuilderScript
import com.jestk.browser.engine.builder.BuilderAnswer
import com.jestk.browser.engine.builder.BuilderCodeCheck
import com.jestk.browser.engine.builder.BuilderGenerator
import com.jestk.browser.engine.builder.BuilderRequest
import com.jestk.browser.engine.builder.BuilderAccount
import com.jestk.browser.engine.builder.BuilderServerClient
import com.jestk.browser.engine.builder.BuilderServerException
import com.jestk.browser.engine.builder.BuilderSite
import com.jestk.browser.engine.builder.BuilderSource
import com.jestk.browser.engine.builder.BuilderStore
import com.jestk.browser.engine.builder.CssCheck
import com.jestk.browser.engine.builder.DomOutline
import com.jestk.browser.engine.builder.OpenRouterClient
import com.jestk.browser.engine.builder.PageScripts
import com.jestk.browser.engine.builder.appProof
import com.jestk.browser.engine.builder.isBuilderJavaScriptSupported
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject

internal enum class BuilderStep { INPUT, CONSENT, PICKING, GENERATING, RESULT, TRYING }

internal sealed interface BuilderError {
    data object Network : BuilderError

    data object Invalid : BuilderError

    data object Sensitive : BuilderError

    /** The free generations are used up. */
    data object Limit : BuilderError

    /** The server answers only the app that Google Play installed. */
    data object NotFromPlay : BuilderError

    /** Too many requests, or the server's spending cap for the day. */
    data object Busy : BuilderError

    /** The model's own words on why it will not do it. */
    data class Declined(val explanation: String) : BuilderError
}

internal data class BuilderUiState(
    val step: BuilderStep = BuilderStep.INPUT,
    val prompt: String = "",
    /** The pointed-at element and its ancestors, as sent to the model. */
    val selected: String? = null,
    val selectedName: String? = null,
    val error: BuilderError? = null,
    val script: BuilderScript? = null,
    val warnings: List<String> = emptyList(),
    /** The script the next request changes. */
    val base: BuilderScript? = null,
    /** [base] is being fixed after the site changed: the user types nothing. */
    val isRepair: Boolean = false,
)

internal const val MAX_PROMPT = 500
private const val REPAIR_SETTLE_MS = 1_500L

/** One run of the builder over a page. The WebView is passed in and never kept past a request. */
internal class BuilderViewModel(
    private val serverUrl: String = BuildConfig.BUILDER_SERVER_URL,
    private val serverKey: String = BuildConfig.BUILDER_SERVER_KEY,
    private val generator: BuilderGenerator = BuilderGenerator(OpenRouterClient(BuildConfig.OPENROUTER_API_KEY)::complete),
    private val codeProblem: suspend (Context, String) -> String? = BuilderCodeCheck::problem,
    private val allowsJavaScript: () -> Boolean = ::isBuilderJavaScriptSupported,
) : ViewModel() {
    private val mutableState = MutableStateFlow(BuilderUiState())
    val state = mutableState.asStateFlow()
    private var job: Job? = null

    fun setPrompt(text: String) = mutableState.update { it.copy(prompt = text.take(MAX_PROMPT), error = null) }

    fun show(step: BuilderStep) = mutableState.update { it.copy(step = step, error = null) }

    /** The next request changes [script] instead of making a new one. */
    fun refine(script: BuilderScript) =
        mutableState.update { it.copy(step = BuilderStep.INPUT, prompt = "", error = null, base = script, script = null, warnings = emptyList(), isRepair = false) }

    /** Asks for [script] to work again on the open page, from its first request. */
    fun repair(webView: WebView, script: BuilderScript, hasConsent: Boolean) {
        job?.cancel()
        mutableState.value = BuilderUiState(prompt = script.prompt, base = script, isRepair = true)
        if (hasConsent) generate(webView) else show(BuilderStep.CONSENT)
    }

    fun reset() {
        job?.cancel()
        mutableState.value = BuilderUiState()
    }

    /** Stops the request and keeps the words the user typed. */
    fun cancelGeneration() {
        job?.cancel()
        show(BuilderStep.INPUT)
    }

    fun pick(webView: WebView, x: Float, y: Float) {
        viewModelScope.launch {
            val chain = runCatching { JSONArray(webView.evaluate(PageScripts.pick(x, y))) }.getOrNull()
            val nodes = chain?.let { array -> (0 until array.length()).map { array.getJSONObject(it) } }.orEmpty()
            mutableState.update { state ->
                state.copy(
                    step = BuilderStep.INPUT,
                    selected = nodes.takeIf { it.isNotEmpty() }?.joinToString("") { DomOutline.render(it) },
                    selectedName = nodes.firstOrNull()?.let { DomOutline.render(it).trim().take(60) },
                )
            }
        }
    }

    fun generate(webView: WebView) {
        val prompt = state.value.prompt.trim()
        val site = BuilderSite.of(webView.url) ?: return
        if (prompt.isEmpty()) return
        if (site.isSensitive) return fail(BuilderError.Sensitive)
        job?.cancel()
        show(BuilderStep.GENERATING)
        job =
            viewModelScope.launch {
                try {
                    // The builder opens as the page finishes loading; many still draw themselves then.
                    if (state.value.isRepair) delay(REPAIR_SETTLE_MS)
                    val page = JSONObject(webView.evaluate(PageScripts.COLLECT))
                    if (page.getBoolean("sensitive")) return@launch fail(BuilderError.Sensitive)
                    val base = state.value.base
                    val isRepair = state.value.isRepair
                    val missing =
                        if (isRepair && base != null) {
                            val array = JSONArray(webView.evaluate(PageScripts.missing(base.selectors)))
                            (0 until array.length()).map(array::getString)
                        } else {
                            emptyList()
                        }
                    val request =
                        BuilderRequest(
                            prompt = prompt,
                            host = site.host,
                            path = DomOutline.maskPath(site.path),
                            outline = DomOutline.render(page.getJSONObject("tree")),
                            selected = state.value.selected,
                            isRepair = isRepair,
                            missingSelectors = missing,
                            language = Locale.getDefault().toLanguageTag(),
                            allowsJavaScript = allowsJavaScript(),
                            previousCss = base?.css?.let(BuilderAnswer::ownCss),
                            // A repair already sends the first request as the request itself.
                            history = base?.let { if (isRepair) it.changes else listOf(it.prompt) + it.changes }.orEmpty(),
                            previousDark = base != null && BuilderAnswer.hasDarkSheet(base.css),
                            previousSepia = base != null && BuilderAnswer.hasSepiaSheet(base.css),
                            previousJs = base?.js,
                            previousError = base?.let { BuilderStore.reports.value[it.id]?.error }.orEmpty(),
                        )
                    // Without a server, a debug build asks the model itself with the developer's key.
                    val server =
                        serverUrl.takeIf { it.isNotEmpty() }?.let {
                            val context = webView.context.applicationContext
                            val account = BuilderAccount(context.getSharedPreferences("builder_account", Context.MODE_PRIVATE), it, serverKey)
                            BuilderServerClient(it, BuilderServerClient.deviceId(context), site.origin, request, account::token) { hash -> appProof(context, hash) }
                        }
                    val used = server?.let { client -> BuilderGenerator { messages, _ -> client.complete(messages) } } ?: generator
                    when (val answer = used.generate(request) { pageProblem(webView, site, it) }) {
                        is BuilderAnswer.Script -> succeed(site, prompt, answer, base)
                        is BuilderAnswer.Declined -> fail(BuilderError.Declined(answer.explanation))
                        is BuilderAnswer.Invalid -> {
                            android.util.Log.w("BuilderViewModel", "The answer was refused: ${answer.problem}")
                            server?.release()
                            fail(BuilderError.Invalid)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: BuilderServerException) {
                    android.util.Log.w("BuilderViewModel", "Generation refused: ${e.code}")
                    refused(e.code)
                } catch (e: Exception) {
                    android.util.Log.w("BuilderViewModel", "Generation failed: ${e.message}")
                    fail(BuilderError.Network)
                }
            }
    }

    private fun refused(code: Int) =
        fail(
            when (code) {
                402 -> BuilderError.Limit
                412 -> BuilderError.NotFromPlay
                422 -> BuilderError.Invalid
                429, 503 -> BuilderError.Busy
                else -> BuilderError.Network
            },
        )

    /** What only the open page can tell: the engine parses every rule, a selector and a path match. */
    private suspend fun pageProblem(webView: WebView, site: BuilderSite, script: BuilderAnswer.Script): String? {
        if (script.paths.none { Regex(BuilderSource.pathPattern(it)).containsMatchIn(site.path) }) {
            return "none of the paths matches the open page"
        }
        script.js?.let { code -> codeProblem(webView.context, code)?.let { return "the js was refused, $it" } }
        val result = JSONObject(webView.evaluate(PageScripts.verify(script.css, script.selectors)))
        return when {
            result.getInt("rules") < CssCheck.topLevelRules(script.css) -> "the css has a syntax error: some rules were dropped"
            result.getInt("rules") == 0 && script.js == null -> "the css has no rules"
            !result.getBoolean("found") -> "none of the selectors matches an element on the page"
            else -> null
        }
    }

    private fun succeed(site: BuilderSite, prompt: String, answer: BuilderAnswer.Script, base: BuilderScript?) =
        mutableState.update {
            it.copy(
                step = BuilderStep.RESULT,
                script =
                    BuilderScript(
                        id = base?.id ?: UUID.randomUUID().toString(),
                        name = answer.name,
                        summary = answer.summary,
                        origin = site.origin,
                        paths = answer.paths,
                        css = answer.css,
                        selectors = answer.selectors,
                        // The first request stays: a later repair starts from it.
                        prompt = base?.prompt ?: prompt,
                        createdAt = base?.createdAt ?: System.currentTimeMillis(),
                        js = answer.js,
                        version = (base?.version ?: 0) + 1,
                        previousCss = base?.css,
                        previousJs = base?.js,
                        changes =
                            when {
                                base == null -> emptyList()
                                it.isRepair -> base.changes
                                else -> (base.changes + prompt).takeLast(BuilderScript.MAX_CHANGES)
                            },
                        previousChanges = base?.changes.orEmpty(),
                    ),
                warnings = answer.warnings,
            )
        }

    private fun fail(error: BuilderError) {
        mutableState.update { it.copy(step = BuilderStep.INPUT, error = error) }
    }

    private suspend fun WebView.evaluate(script: String): String =
        suspendCancellableCoroutine { continuation -> evaluateJavascript(script) { continuation.resume(it ?: "null") } }
}
