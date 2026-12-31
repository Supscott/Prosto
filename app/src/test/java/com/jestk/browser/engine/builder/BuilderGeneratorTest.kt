package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BuilderGeneratorTest {
    private val request = BuilderRequest(prompt = "hide the ads", host = "example.com", path = "/", outline = "body\n")

    private fun reply(css: String = ".ad { display: none }", status: String = "ok", js: Any = JSONObject.NULL, type: String = "css") =
        JSONObject()
            .put("status", status).put("name", "No ads").put("summary", "Hides ads").put("type", type)
            .put("paths", org.json.JSONArray(listOf("/*"))).put("selectors", org.json.JSONArray(listOf(".ad")))
            .put("css", css).put("js", js).put("warnings", org.json.JSONArray())
            .toString()

    @Test
    fun returnsAValidScript() = runTest {
        val answer = BuilderGenerator { _, _ -> reply() }.generate(request) { null }

        assertThat((answer as BuilderAnswer.Script).selectors).containsExactly(".ad")
    }

    @Test
    fun sendsTheErrorBackOnce() = runTest {
        var calls = 0
        var sent = emptyList<ChatMessage>()
        val generator =
            BuilderGenerator { messages, _ ->
                sent = messages.toList()
                if (calls++ == 0) reply(css = "@import 'x';") else reply()
            }

        assertThat(generator.generate(request) { null }).isInstanceOf(BuilderAnswer.Script::class.java)
        assertThat(sent.last().content).contains("@import")
    }

    @Test
    fun givesUpAfterTheSecondFailure() = runTest {
        var calls = 0
        val answer = BuilderGenerator { _, _ -> calls++; reply() }.generate(request) { "no selector matches" }

        assertThat(answer).isEqualTo(BuilderAnswer.Invalid("no selector matches"))
        assertThat(calls).isEqualTo(2)
    }

    @Test
    fun aRefusalIsNotRetried() = runTest {
        var calls = 0
        val answer = BuilderGenerator { _, _ -> calls++; reply(status = "unsupported") }.generate(request) { null }

        assertThat(answer).isEqualTo(BuilderAnswer.Declined("Hides ads"))
        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun javaScriptNeedsItsTypeAndAWebViewThatIsolatesIt() {
        val script = reply(css = "", js = "prosto.onElement('.ad', (el) => el.click());", type = "js")

        assertThat((BuilderAnswer.parse(script) as BuilderAnswer.Script).js).startsWith("prosto.onElement")
        assertThat(BuilderAnswer.parse(script, allowsJavaScript = false)).isInstanceOf(BuilderAnswer.Invalid::class.java)
        assertThat(BuilderAnswer.parse(reply(js = "x()"))).isInstanceOf(BuilderAnswer.Invalid::class.java)
    }

    @Test
    fun aDarkThemeIsTheAppsOwnStyle() {
        val dark = JSONObject(reply(css = "")).put("dark", true).toString()

        assertThat((BuilderAnswer.parse(dark) as BuilderAnswer.Script).css).isEqualTo(BuilderAnswer.DARK_CSS)
        assertThat(CssCheck.problem(BuilderAnswer.DARK_CSS)).isNull()
    }

    @Test
    fun sepiaIsTheAppsOwnStyleTooAndReplacesTheOldOne() {
        val sepia = JSONObject(reply(css = BuilderAnswer.DARK_CSS)).put("dark", true).put("tone", "sepia").toString()

        assertThat((BuilderAnswer.parse(sepia) as BuilderAnswer.Script).css).isEqualTo(BuilderAnswer.DARK_SEPIA_CSS)
        BuilderAnswer.APP_SHEETS.forEach { assertThat(CssCheck.problem(it)).isNull() }
    }

    @Test
    fun aHandMadeDarkPageIsSentBack() {
        listOf("html, body { background: #121212 !important; }", "body{background-color:black}").forEach {
            assertThat(BuilderAnswer.parse(reply(css = it))).isInstanceOf(BuilderAnswer.Invalid::class.java)
        }
        listOf("body { background: #fff }", ".card body-note { background: #000 }", ".ad { background: #000 }").forEach {
            assertThat(BuilderAnswer.parse(reply(css = it))).isInstanceOf(BuilderAnswer.Script::class.java)
        }
    }

    @Test
    fun theRequestAsksForPrivateProvidersAndTheExactModel() {
        val body = OpenRouterClient("key").body(listOf(ChatMessage("user", "hi")))

        assertThat(body.getString("model")).isEqualTo("deepseek/deepseek-v4.1-flash-1214")
        assertThat(body.getJSONObject("provider").getString("data_collection")).isEqualTo("deny")
        assertThat(body.getJSONObject("provider").getBoolean("require_parameters")).isTrue()
        assertThat(body.getJSONObject("response_format").getString("type")).isEqualTo("json_schema")
        assertThat(body.toString()).doesNotContain("\"key\"")
    }

    @Test
    fun aChangeSendsTheEarlierRequestsAndNamesTheAppsTheme() = runTest {
        val css = "p { margin: 0 }\n" + BuilderAnswer.DARK_CSS
        var sent = ""
        val change =
            request.copy(
                prompt = "bigger text",
                previousCss = BuilderAnswer.ownCss(css),
                history = listOf("dark theme"),
                previousDark = BuilderAnswer.hasDarkSheet(css),
                previousSepia = BuilderAnswer.hasSepiaSheet(css),
            )

        BuilderGenerator { messages, _ -> reply().also { sent = messages[1].content } }.generate(change) { null }

        assertThat(sent).contains("- dark theme")
        assertThat(sent).contains("answer dark true")
        assertThat(sent).doesNotContain("answer tone sepia")
        assertThat(sent).contains("p { margin: 0 }")
        assertThat(sent).doesNotContain("invert(")
    }
}
