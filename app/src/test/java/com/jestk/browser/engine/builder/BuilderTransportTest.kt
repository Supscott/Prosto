package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BuilderTransportTest {
    private val server = MockWebServer()

    @After
    fun stop() = server.shutdown()

    private fun post(proof: suspend (String) -> String?) =
        runBlocking { BuilderTransport(server.url("/").toString(), { "t" }, proof).post(JSONObject().put("prompt", "Сепия")) }

    @Test
    fun `the proof is for the body as sent, and a new one for a second try`() {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setBody("{}"))
        var asked = 0
        post { hash -> "${++asked} $hash" }
        repeat(2) { attempt ->
            val request = server.takeRequest()
            assertThat(request.getHeader("X-Integrity-Token")).isEqualTo("${attempt + 1} ${sha256(request.body.readUtf8())}")
        }
    }

    @Test
    fun `without a proof the request goes as it is`() {
        server.enqueue(MockResponse().setBody("{}"))
        post { null }
        assertThat(server.takeRequest().getHeader("X-Integrity-Token")).isNull()
    }
}
