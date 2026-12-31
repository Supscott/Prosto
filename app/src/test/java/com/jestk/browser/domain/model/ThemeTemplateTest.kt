package com.jestk.browser.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTemplateTest {
    private val colors = mapOf(
        "background" to "#0B0E1D",
        "panel" to "#171C33",
        "content" to "#F1F2FA",
        "accent" to "#F4AE6B",
        "accentContent" to "#0B0E1D",
        "outline" to "#cfe6f2",
    )
    private val fields: Map<String, Any?> = mapOf(
        "schemaVersion" to 1,
        "name" to "Quiet orbit",
        "skin" to "space",
        "mode" to "dark",
        "colors" to colors,
        "scene" to "ringed-planet",
        "decor" to "none",
        "effect" to mapOf("type" to "stars", "intensity" to 0.3),
    )

    private fun invalid(field: String, change: Pair<String, Any?>) =
        assertEquals(ThemeParseResult.Invalid(field), ThemeTemplate.parse(fields + change))

    @Test
    fun `a complete template is read`() {
        val expected = ThemeTemplate(
            name = "Quiet orbit",
            skin = ThemeSkin.SPACE,
            mode = ThemeTemplateMode.DARK,
            colors = ThemeColors(0x0B0E1D, 0x171C33, 0xF1F2FA, 0xF4AE6B, 0x0B0E1D, 0xCFE6F2),
            scene = "ringed-planet",
            decor = ThemeTemplate.NONE,
            effect = ThemeEffect(ThemeEffectType.STARS, 0.3f),
        )
        assertEquals(ThemeParseResult.Valid(expected), ThemeTemplate.parse(fields))
    }

    @Test
    fun `an unknown version or skin is unsupported, even with fields of its own`() {
        assertEquals(ThemeParseResult.Unsupported, ThemeTemplate.parse(fields + ("schemaVersion" to 2) + ("shape" to "x")))
        assertEquals(ThemeParseResult.Unsupported, ThemeTemplate.parse(fields + ("skin" to "neon")))
    }

    @Test
    fun `unknown fields are refused`() {
        invalid("css", "css" to "body{}")
        invalid("colors", "colors" to colors + ("shadow" to "#000000"))
        invalid("effect", "effect" to mapOf("type" to "snow", "intensity" to 1, "speed" to 2))
    }

    @Test
    fun `values out of bounds are refused`() {
        invalid("schemaVersion", "schemaVersion" to "1")
        invalid("name", "name" to " ")
        invalid("name", "name" to "x".repeat(41))
        invalid("mode", "mode" to "auto")
        invalid("colors", "colors" to colors + ("panel" to "#FFF"))
        invalid("colors", "colors" to colors - "outline")
        invalid("scene", "scene" to "https://example.com/a.png")
        invalid("decor", "decor" to null)
        invalid("effect", "effect" to mapOf("type" to "stars", "intensity" to 1.5))
        invalid("effect", "effect" to mapOf("type" to "fire", "intensity" to 0.5))
        invalid("effect", "effect" to mapOf("type" to "stars", "intensity" to Double.NaN))
    }
}
