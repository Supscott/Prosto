package com.jestk.browser.engine.builder

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

private const val RETRY_PREFIX = "That answer failed a check: "
private const val RETRY_SUFFIX = ". Send a corrected JSON object."

/**
 * One generation through Prosto's server (supabase/functions/scripts-generate), which holds the key,
 * writes the prompt and counts generations. A second call of the same instance is the free correction.
 */
internal class BuilderServerClient(
    url: String,
    private val deviceId: String,
    private val origin: String,
    private val request: BuilderRequest,
    /** The account's token; true asks for a new one. */
    token: suspend (Boolean) -> String,
) {
    private val requestId = UUID.randomUUID().toString()
    private var calls = 0
    private val server = BuilderTransport(url, token)

    private val mode =
        when {
            request.isRepair -> "repair"
            request.previousCss != null -> "refine"
            else -> "create"
        }

    /** [messages] carry only the correction: the server writes the prompt itself. */
    fun body(messages: List<ChatMessage>): JSONObject {
        val body =
            JSONObject()
                .put("requestId", requestId)
                .put("deviceId", deviceId)
                .put("mode", mode)
                .put("prompt", request.prompt)
                .put("origin", origin)
                .put("path", request.path)
                .put("outline", request.outline)
                .put("selected", request.selected ?: JSONObject.NULL)
                .put("language", request.language)
                .put("allowsJavaScript", request.allowsJavaScript)
                .put("previousCss", request.previousCss ?: JSONObject.NULL)
                .put("previousJs", request.previousJs ?: JSONObject.NULL)
                .put("history", JSONArray(request.history))
                .put("previousDark", request.previousDark)
                .put("previousSepia", request.previousSepia)
                .put("previousError", DomOutline.mask(request.previousError))
                .put("missingSelectors", JSONArray(request.missingSelectors))
        if (messages.size >= 4) {
            val problem = messages.last().content.removePrefix(RETRY_PREFIX).removeSuffix(RETRY_SUFFIX)
            body.put("retry", JSONObject().put("answer", messages[messages.size - 2].content).put("problem", problem.take(1000)))
        }
        return body
    }

    suspend fun complete(messages: List<ChatMessage>): String {
        val reply = server.post(body(messages))
        calls++
        return reply.getString("content")
    }

    /** The app could not use the answer even corrected: asks for the generation back. */
    suspend fun release() {
        if (calls < 2) return
        runCatching { server.post(JSONObject().put("release", true).put("requestId", requestId).put("deviceId", deviceId)) }
    }

    companion object {
        /** A hash of ANDROID_ID, which outlives a reinstall: the free generations do not come back. */
        fun deviceId(context: Context): String {
            val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
            return sha256("prosto-builder:$id")
        }

        /** What names this phone to whoever sets limits: the start of the server's key for it. */
        fun deviceCode(deviceId: String): String = sha256(deviceId).take(8)

        private fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
