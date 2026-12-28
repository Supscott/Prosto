package com.jestk.browser.data.theme

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.GenDepth
import com.jestk.browser.domain.model.GenThemeTaste
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GenThemeCodecTest {
    private val colors = """"palette":{"background":"#fff","surface":"#eee","ink":"#111","muted":"#777","accent":"#e11d48"}"""

    @Test
    fun `a reply without colours or parts is refused`() {
        assertThat(GenThemeCodec.decode("""{"parts":{}}""")).isNull()
        assertThat(GenThemeCodec.decode("{$colors}")).isNull()
        assertThat(GenThemeCodec.decode("""{"palette":{"ink":"#111"},"parts":{}}""")).isNull()
        assertThat(GenThemeCodec.decode("sorry, I can't")).isNull()
        assertThat(GenThemeCodec.decode(" ".repeat(GenThemeCodec.MAX_LENGTH + 1))).isNull()
    }

    @Test
    fun `numbers are clamped and broken shapes left out`() {
        val theme = GenThemeCodec.decode(
            """{$colors,"layout":{"dockCurve":900,"tiles":"spiral"},"art":{"hero":[{"d":"javascript:1"},{"circle":[1,2,3],"fill":"accent"}]},
            "parts":{"dock":{"layers":[{"shape":"round","size":9999,"fill":"accent","shadow":{"color":"#000","blur":500}}]}}}""",
        )!!
        assertThat(theme.layout.dockCurve).isEqualTo(14f)
        assertThat(theme.hero).hasSize(1)
        val layer = theme.part("dock").layers.single()
        assertThat(layer.sizes).containsExactly(200f)
        assertThat(layer.shadows.single().blur).isEqualTo(40f)
    }

    @Test
    fun `bevels stay only in a period style`() {
        fun theme(depth: String) = GenThemeCodec.decode(
            """{$colors,"look":{"depth":"$depth"},"parts":{"tab":{"layers":[{"shape":"rect","fill":"accent","bevel":{"light":"#fff"}}]}}}""",
        )!!
        assertThat(GenThemeTaste.apply(theme("flat")).part("tab").layers.single().bevel).isNull()
        assertThat(theme("period").depth).isEqualTo(GenDepth.PERIOD)
        assertThat(GenThemeTaste.apply(theme("period")).part("tab").layers.single().bevel).isNotNull()
    }
}
