package com.jestk.browser.engine.builder

import android.content.SharedPreferences
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private const val ACCESS = "access"
private const val REFRESH = "refresh"
private const val EXPIRES = "expires_at"
private const val EXPIRY_MARGIN_MS = 60_000L

/**
 * The anonymous account the builder's server counts generations on. It is made at the first request
 * that goes to the server, so someone who never uses the builder has none.
 */
internal class BuilderAccount(
    private val prefs: SharedPreferences,
    serverUrl: String,
    private val publishableKey: String,
    private val http: OkHttpClient = OkHttpClient(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val authUrl = serverUrl.substringBefore("/functions/") + "/auth/v1/"

    /** A token for the server; [renew] when the server has refused the stored one. */
    suspend fun token(renew: Boolean): String =
        lock.withLock {
            val stored = prefs.getString(ACCESS, null)
            if (!renew && stored != null && now() < prefs.getLong(EXPIRES, 0) - EXPIRY_MARGIN_MS) {
                stored
            } else {
                withContext(Dispatchers.IO) { refresh() ?: signUp() }
            }
        }

    /** Null when there is no session or the server no longer knows it. A failure to ask throws. */
    private fun refresh(): String? {
        val token = prefs.getString(REFRESH, null) ?: return null
        val (code, body) = post("token?grant_type=refresh_token", JSONObject().put("refresh_token", token))
        return if (code in 400..499 && code != 429) null else save(code, body)
    }

    private fun signUp(): String {
        val (code, body) = post("signup", JSONObject())
        return save(code, body)
    }

    private fun post(path: String, json: JSONObject): Pair<Int, String> {
        val request =
            Request.Builder()
                .url(authUrl + path)
                .header("apikey", publishableKey)
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
        return http.newCall(request).execute().use { it.code to it.body?.string().orEmpty() }
    }

    private fun save(code: Int, body: String): String {
        if (code == 429) throw BuilderServerException(code)
        if (code !in 200..299) throw IOException("The builder's sign-in answered $code")
        val session = JSONObject(body)
        val access = session.getString("access_token")
        prefs.edit()
            .putString(ACCESS, access)
            .putString(REFRESH, session.getString("refresh_token"))
            .putLong(EXPIRES, now() + session.getLong("expires_in") * 1000)
            .apply()
        return access
    }

    private companion object {
        /** One sign-in at a time, or two requests would make two accounts. */
        val lock = Mutex()
    }
}
