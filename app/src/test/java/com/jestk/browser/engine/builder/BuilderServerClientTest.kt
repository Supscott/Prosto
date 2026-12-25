package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the app sends to the builder's server. */
@RunWith(RobolectricTestRunner::class)
class BuilderServerClientTest {
    private val request = BuilderRequest(prompt = "Make it red", host = "a.example", path = "/x", outline = "p")

    private fun client(request: BuilderRequest) = BuilderServerClient("http://localhost/", "d", "https://a.example", request, { "t" })

    @Test
    fun `the mode follows the request`() {
        assertThat(client(request).body(emptyList()).getString("mode")).isEqualTo("create")
        assertThat(client(request.copy(previousCss = "p{}")).body(emptyList()).getString("mode")).isEqualTo("refine")
        assertThat(client(request.copy(previousCss = "p{}", isRepair = true)).body(emptyList()).getString("mode")).isEqualTo("repair")
    }

    @Test
    fun `a correction sends the answer and the problem under the same id`() {
        val client = client(request)
        val first = client.body(listOf(ChatMessage("system", "s"), ChatMessage("user", "u")))
        val second =
            client.body(
                listOf(
                    ChatMessage("system", "s"),
                    ChatMessage("user", "u"),
                    ChatMessage("assistant", "{}"),
                    ChatMessage("user", "That answer failed a check: no rules. Send a corrected JSON object."),
                ),
            )
        assertThat(first.has("retry")).isFalse()
        assertThat(second.getString("requestId")).isEqualTo(first.getString("requestId"))
        assertThat(second.getJSONObject("retry").getString("problem")).isEqualTo("no rules")
        assertThat(second.getJSONObject("retry").getString("answer")).isEqualTo("{}")
    }

    @Test
    fun theDeviceCodeIsTheStartOfTheServersKey() {
        // sha256("abc") = ba7816bf…, which is what the server stores for the device id "abc".
        assertThat(BuilderServerClient.deviceCode("abc")).isEqualTo("ba7816bf")
    }
}
