package com.jestk.browser.engine

import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException

private const val MAX_SUGGESTIONS = 5
private const val MAX_RESPONSE_BYTES = 64L * 1024
private const val TIMEOUT_SECONDS = 4L

/**
 * Asks a search engine for suggestions. The request carries no cookies, and neither the query
 * nor the answer is cached or logged.
 */
class SearchSuggestionClient(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build(),
) {
    /** Empty when the engine cannot be reached or answers with something else. */
    suspend fun fetch(url: String): List<String> = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder()
            .url(url)
            // Startpage answers nothing to a client that does not look like a browser.
            .header("User-Agent", "Mozilla/5.0 (Android; Mobile)")
            .header("Accept-Language", Locale.getDefault().toLanguageTag())
            .build()
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) = continuation.resume(emptyList())

                override fun onResponse(call: Call, response: Response) {
                    val suggestions = response.use {
                        try {
                            if (it.isSuccessful) parseSuggestions(it.peekBody(MAX_RESPONSE_BYTES).string()) else emptyList()
                        } catch (_: IOException) {
                            emptyList()
                        }
                    }
                    continuation.resume(suggestions)
                }
            },
        )
    }
}

/** The OpenSearch answer: `["query", ["first", "second"], ...]`. */
internal fun parseSuggestions(body: String): List<String> =
    try {
        val phrases = JSONArray(body).optJSONArray(1) ?: JSONArray()
        (0 until phrases.length())
            .mapNotNull { (phrases.opt(it) as? String)?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .take(MAX_SUGGESTIONS)
    } catch (_: JSONException) {
        emptyList()
    }
