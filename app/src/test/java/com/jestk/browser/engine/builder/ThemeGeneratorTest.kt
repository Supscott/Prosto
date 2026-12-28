package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SavedTheme
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThemeGeneratorTest {
    private val theme = """{"name":"Sea","palette":{"background":"#ffffff","surface":"#ffffff","ink":"#000000","muted":"#777777","accent":"#ff0000"},"parts":{"dock":{}}}"""
    private val sent = mutableListOf<JSONObject>()

    private fun generator(vararg replies: Any) =
        ThemeGenerator("d", "ru") { body ->
            sent += JSONObject(body.toString())
            when (val reply = replies[sent.size - 1]) {
                is Exception -> throw reply
                else -> JSONObject().put("content", reply).put("remaining", 2)
            }
        }

    @Test
    fun `a new theme is one request`() = runTest {
        val result = generator(theme).generate("Sea")
        assertThat(result.json).isEqualTo(theme)
        assertThat(result.remaining).isEqualTo(2)
        assertThat(sent.single().has("theme")).isFalse()
    }

    @Test
    fun `a change is laid over the theme and carries the earlier requests`() = runTest {
        val result = generator("""{"palette":{"accent":"#00ff00"}}""").generate("Greener", SavedTheme("1", theme, "Sea", "Sea", listOf("Bigger")))
        assertThat(JSONObject(result.json!!).getJSONObject("palette").getString("accent")).isEqualTo("#00ff00")
        assertThat(sent.single().getJSONArray("history").toString()).isEqualTo("""["Sea","Bigger"]""")
    }

    @Test
    fun `an unusable answer is corrected once under the same id, then given back`() = runTest {
        val result = generator("{}", "{}", "").generate("Sea")
        assertThat(result.json).isNull()
        assertThat(sent.map { it.getString("requestId") }.toSet()).hasSize(1)
        assertThat(sent[1].getJSONObject("retry").getString("answer")).isEqualTo("{}")
        assertThat(sent[2].getBoolean("release")).isTrue()
    }

    @Test
    fun `an answer refused by the server is asked for once more`() = runTest {
        assertThat(generator(BuilderServerException(422), theme).generate("Sea").json).isEqualTo(theme)
        assertThat(sent).hasSize(2)
    }

    @Test
    fun `the language and the address are the server's`() {
        assertThat(listOf("ru-RU", "pt-PT", "de").map(ThemeGenerator::language)).containsExactly("ru", "pt-BR", "de").inOrder()
        assertThat(ThemeGenerator.url("https://a.example/functions/v1/scripts-generate")).isEqualTo("https://a.example/functions/v1/themes-generate")
    }
}
