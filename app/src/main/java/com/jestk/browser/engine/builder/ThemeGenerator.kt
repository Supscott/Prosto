package com.jestk.browser.engine.builder

import com.jestk.browser.data.theme.GenThemeCodec
import com.jestk.browser.data.theme.GenThemeEdit
import com.jestk.browser.domain.model.SavedTheme
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** A theme or null when no usable answer came, and how many generations are left when the server said. */
internal class ThemeResult(val json: String?, val remaining: Int?)

/** Makes and changes themes through Prosto's server (supabase/functions/themes-generate). */
internal class ThemeGenerator(
    private val deviceId: String,
    private val language: String,
    private val post: suspend (JSONObject) -> JSONObject,
) {
    /** Follows [prompt]: a new theme, or [base] changed. The second call, a correction, is free. */
    suspend fun generate(prompt: String, base: SavedTheme? = null): ThemeResult {
        val request =
            JSONObject()
                .put("requestId", UUID.randomUUID().toString())
                .put("deviceId", deviceId)
                .put("prompt", prompt)
                .put("language", language)
        base?.let { request.put("theme", it.json).put("history", JSONArray(listOf(it.prompt) + it.changes)) }
        repeat(CALLS) { call ->
            val reply =
                try {
                    post(request)
                } catch (e: BuilderServerException) {
                    // The server refused the answer itself: the same request may be sent once more.
                    if (e.code == UNUSABLE && call == 0) return@repeat else throw e
                }
            val content = reply.getString("content")
            val json = if (base == null) content else GenThemeEdit.merge(base.json, content)
            if (json != null && GenThemeCodec.decode(json) != null) return ThemeResult(json, reply.optInt("remaining"))
            request.put("retry", JSONObject().put("answer", content).put("problem", "the browser could not read the theme: palette and parts are required"))
        }
        val release = JSONObject().put("release", true).put("requestId", request.getString("requestId")).put("deviceId", deviceId)
        return ThemeResult(null, runCatching { post(release).optInt("remaining") }.getOrNull())
    }

    companion object {
        private const val CALLS = 2
        private const val UNUSABLE = 422

        /** The theme function stands next to the script one. */
        fun url(scriptsUrl: String): String = scriptsUrl.substringBeforeLast('/') + "/themes-generate"

        /** The browser's language as the server names it. */
        fun language(tag: String): String = tag.substringBefore('-').let { if (it == "pt") "pt-BR" else it }
    }
}
