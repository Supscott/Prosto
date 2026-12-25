package com.jestk.browser.engine.builder

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The builder's anonymous account: when one is made, kept and replaced. */
@RunWith(RobolectricTestRunner::class)
class BuilderAccountTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("account-test", Context.MODE_PRIVATE)
    private val asked = mutableListOf<String>()
    private var clock = 0L
    private var refreshCode = 200
    private var sessions = 0

    private val http =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                val path = url.encodedPath.substringAfterLast('/')
                asked += path
                val code = if (path == "token") refreshCode else 200
                sessions++
                val body = """{"access_token":"a$sessions","refresh_token":"r$sessions","expires_in":3600}"""
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("")
                    .body(body.toResponseBody())
                    .build()
            }.build()

    private val account = BuilderAccount(prefs, "https://p.example/functions/v1/scripts-generate", "key", http) { clock }

    private fun token(renew: Boolean = false) = runBlocking { account.token(renew) }

    @Test
    fun `an account is made at the first request and kept`() {
        assertThat(asked).isEmpty()
        assertThat(token()).isEqualTo("a1")
        assertThat(token()).isEqualTo("a1")
        assertThat(asked).containsExactly("signup")
    }

    @Test
    fun `an old or refused token is refreshed`() {
        token()
        clock = 3_600_000
        assertThat(token()).isEqualTo("a2")
        assertThat(token(renew = true)).isEqualTo("a3")
        assertThat(asked).containsExactly("signup", "token", "token").inOrder()
    }

    @Test
    fun `only a session the server no longer knows makes a new account`() {
        token()
        refreshCode = 500
        assertThat(runCatching { token(renew = true) }.exceptionOrNull()).isInstanceOf(IOException::class.java)
        refreshCode = 400
        token(renew = true)
        assertThat(asked).containsExactly("signup", "token", "token", "signup").inOrder()
    }
}
