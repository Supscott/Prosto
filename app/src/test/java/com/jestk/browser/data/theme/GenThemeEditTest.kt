package com.jestk.browser.data.theme

import com.google.common.truth.Truth.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GenThemeEditTest {
    private val theme =
        """{"name":"Sea","palette":{"accent":"#FF7A66","ink":"#FFFFFF","foam":"#112233AA"},"type":{"title":{"font":"Rubik","weight":700}},
        "parts":{"dock":{"layers":[{"fill":"#ff7a66CC"}],"text":"#FFFFFF"},"tab":{"layers":[]}},"art":{"hero":[{"circle":[1,2,3],"fill":"#FF7A66"},{"circle":[1,2,1],"fill":"#FFFFFF"}]}}"""

    @Test
    fun `a change replaces only what it names`() {
        val merged = JSONObject(GenThemeEdit.merge(theme, """{"palette":{"accent":"#00FF00"},"parts":{"tab":null},"name":"Lagoon","summary":"Greener"}""")!!)
        assertThat(merged.getJSONObject("palette").getString("accent")).isEqualTo("#00FF00")
        assertThat(merged.getJSONObject("palette").getString("ink")).isEqualTo("#FFFFFF")
        assertThat(merged.getJSONObject("parts").has("tab")).isFalse()
        assertThat(merged.getJSONObject("parts").has("dock")).isTrue()
        assertThat(merged.getString("name")).isEqualTo("Lagoon")
        assertThat(merged.has("summary")).isFalse()
    }

    @Test
    fun `a change cannot take the parts away and must be an object`() {
        assertThat(JSONObject(GenThemeEdit.merge(theme, """{"parts":null}""")!!).has("parts")).isTrue()
        assertThat(GenThemeEdit.merge(theme, "sorry")).isNull()
    }

    @Test
    fun `a colour changes wherever it is written out and keeps its transparency`() {
        val edited = JSONObject(GenThemeEdit.withColor(theme, "accent", "#0000FF"))
        assertThat(edited.getJSONObject("palette").getString("accent")).isEqualTo("#0000FF")
        assertThat(edited.getJSONObject("parts").getJSONObject("dock").getJSONArray("layers").getJSONObject(0).getString("fill")).isEqualTo("#0000FFCC")
        assertThat(edited.getJSONObject("art").getJSONArray("hero").getJSONObject(0).getString("fill")).isEqualTo("#0000FF")
        assertThat(JSONObject(GenThemeEdit.withColor(theme, "foam", "#445566")).getJSONObject("palette").getString("foam")).isEqualTo("#445566AA")
    }

    @Test
    fun `the white of an eye stays when the text colour changes`() {
        val edited = JSONObject(GenThemeEdit.withColor(theme, "ink", "#00FF00"))
        assertThat(edited.getJSONObject("parts").getJSONObject("dock").getString("text")).isEqualTo("#00FF00")
        assertThat(edited.getJSONObject("art").getJSONArray("hero").getJSONObject(1).getString("fill")).isEqualTo("#FFFFFF")
    }

    @Test
    fun `a font changes and the weight stays`() {
        val type = JSONObject(GenThemeEdit.withFont(theme, "title", "Lobster")).getJSONObject("type")
        assertThat(type.getJSONObject("title").toString()).isEqualTo("""{"font":"Lobster","weight":700}""")
        assertThat(JSONObject(GenThemeEdit.withFont(theme, "body", "Lora")).getJSONObject("type").getJSONObject("body").getString("font")).isEqualTo("Lora")
    }
}
