package com.jestk.browser.engine.builder

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

private const val ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"

/** The exact version: an alias would change the builder's behaviour without a test. */
private const val MODEL = "deepseek/deepseek-v4.1-flash-1214"

internal data class ChatMessage(val role: String, val content: String)

/** Stage 1 talks to OpenRouter directly with the developer's key; the server replaces this later. */
internal class OpenRouterClient(
    private val apiKey: String,
    private val endpoint: String = ENDPOINT,
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(120, TimeUnit.SECONDS).readTimeout(120, TimeUnit.SECONDS).build(),
) {
    fun body(messages: List<ChatMessage>, allowsJavaScript: Boolean = true): JSONObject =
        JSONObject()
            .put("model", MODEL)
            .put("messages", JSONArray(messages.map { JSONObject().put("role", it.role).put("content", it.content) }))
            .put("max_tokens", 16_000)
            .put("temperature", 0.2)
            .put("reasoning", JSONObject().put("effort", "low"))
            // Only providers that keep no data and honour the schema.
            .put("provider", JSONObject().put("data_collection", "deny").put("require_parameters", true))
            .put(
                "response_format",
                JSONObject()
                    .put("type", "json_schema")
                    .put("json_schema", JSONObject().put("name", "user_script").put("strict", true).put("schema", BuilderAnswer.schema(allowsJavaScript))),
            )

    /** The reply's text. Cancelling the coroutine cancels the request. */
    suspend fun complete(messages: List<ChatMessage>, allowsJavaScript: Boolean): String {
        val request =
            Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $apiKey")
                .post(body(messages, allowsJavaScript).toString().toRequestBody("application/json".toMediaType()))
                .build()
        return suspendCancellableCoroutine { continuation ->
            val call = http.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

                    override fun onResponse(call: Call, response: Response) {
                        val content = runCatching { response.use(::contentOf) }
                        content.fold(continuation::resume, continuation::resumeWithException)
                    }
                },
            )
        }
    }

    private fun contentOf(response: Response): String {
        val text = response.body?.string().orEmpty()
        if (!response.isSuccessful) throw IOException("OpenRouter answered ${response.code}: ${text.take(300)}")
        return runCatching { JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content") }
            .getOrElse { throw IOException("OpenRouter sent no answer") }
    }
}
