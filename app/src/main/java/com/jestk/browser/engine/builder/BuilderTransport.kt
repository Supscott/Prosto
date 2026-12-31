package com.jestk.browser.engine.builder

import java.io.IOException
import java.security.MessageDigest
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
import org.json.JSONObject

/** Why the builder's server would not answer: the HTTP status. */
internal class BuilderServerException(val code: Int) : IOException("The builder server answered $code")

internal fun sha256(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

/** Sends one JSON request to a function of Prosto's server at [url]. */
internal class BuilderTransport(
    private val url: String,
    /** The account's token; true asks for a new one. */
    private val token: suspend (Boolean) -> String,
    /** Google Play's word that the request with this hash comes from the real app; null without one. */
    private val proof: suspend (String) -> String? = { null },
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(150, TimeUnit.SECONDS).readTimeout(150, TimeUnit.SECONDS).build(),
) {
    suspend fun post(body: JSONObject): JSONObject =
        try {
            send(body, token(false))
        } catch (e: BuilderServerException) {
            if (e.code != 401) throw e
            send(body, token(true))
        }

    private suspend fun send(body: JSONObject, token: String): JSONObject {
        val text = body.toString()
        // Asked for anew each time: Google reads a token only once.
        val proof = proof(sha256(text))
        val post =
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .apply { if (proof != null) header("X-Integrity-Token", proof) }
                .post(text.toRequestBody("application/json".toMediaType()))
                .build()
        return suspendCancellableCoroutine { continuation ->
            val call = http.newCall(post)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

                    override fun onResponse(call: Call, response: Response) {
                        val result =
                            runCatching {
                                response.use {
                                    if (!it.isSuccessful) throw BuilderServerException(it.code)
                                    JSONObject(it.body?.string().orEmpty())
                                }
                            }
                        result.fold(continuation::resume, continuation::resumeWithException)
                    }
                },
            )
        }
    }
}
