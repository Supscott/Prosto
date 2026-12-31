package com.jestk.browser.data.theme

import com.jestk.browser.domain.model.ThemeParseResult
import com.jestk.browser.domain.model.ThemeSkin
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric for a working org.json. */
@RunWith(RobolectricTestRunner::class)
class ThemeTemplateCodecTest {
    private val json =
        """{"schemaVersion":1,"name":"Grey","skin":"retro","mode":"light",
        "colors":{"background":"#008080","panel":"#C0C0C0","content":"#000000",
        "accent":"#000080","accentContent":"#FFFFFF","outline":"#404040"},
        "scene":"none","decor":"none","effect":{"type":"none","intensity":0}}"""

    @Test
    fun `json is read into a template`() {
        val result = ThemeTemplateCodec.decode(json) as ThemeParseResult.Valid
        assertEquals(ThemeSkin.RETRO, result.template.skin)
        assertEquals(0xC0C0C0, result.template.colors.panel)
    }

    @Test
    fun `broken or oversized input is refused without a crash`() {
        val refused = ThemeParseResult.Invalid("json")
        assertEquals(refused, ThemeTemplateCodec.decode("{\"schemaVersion\":"))
        assertEquals(refused, ThemeTemplateCodec.decode("[1]"))
        assertEquals(refused, ThemeTemplateCodec.decode(json + " ".repeat(4_000)))
    }
}
