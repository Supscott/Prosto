package com.jestk.browser.domain.model

/**
 * A look of the browser's own interface as plain data: a [skin] supplies shapes and art, the rest
 * tunes it. It holds no links, styles or code, so a downloaded or generated theme cannot run anything.
 * Build one with [ThemeTemplate.parse] from untrusted input.
 */
data class ThemeTemplate(
    val name: String,
    val skin: ThemeSkin,
    val mode: ThemeTemplateMode,
    val colors: ThemeColors,
    /** A home scene of the skin, or [NONE]. The skin ignores a name it does not have. */
    val scene: String,
    /** A decoration of the skin, or [NONE]. */
    val decor: String,
    val effect: ThemeEffect,
    val schemaVersion: Int = SCHEMA_VERSION,
) {
    companion object {
        const val SCHEMA_VERSION = 1
        const val NONE = "none"
        const val MAX_NAME_LENGTH = 40

        private val Fields = setOf("schemaVersion", "name", "skin", "mode", "colors", "scene", "decor", "effect")
        private val ColorFields = setOf("background", "panel", "content", "accent", "accentContent", "outline")
        private val EffectFields = setOf("type", "intensity")
        private val Token = Regex("[a-z0-9][a-z0-9-]{0,39}")
        private val Rgb = Regex("#[0-9A-Fa-f]{6}")

        /**
         * Validates the decoded fields of a template. A version or a skin this build does not know is
         * [ThemeParseResult.Unsupported], checked first: a newer format may carry new fields. Anything
         * else out of shape, an unknown field included, is [ThemeParseResult.Invalid].
         */
        fun parse(fields: Map<String, Any?>): ThemeParseResult {
            val version = fields["schemaVersion"] as? Int ?: return ThemeParseResult.Invalid("schemaVersion")
            if (version != SCHEMA_VERSION) return ThemeParseResult.Unsupported
            val skinName = fields["skin"] as? String ?: return ThemeParseResult.Invalid("skin")
            val skin = ThemeSkin.entries.firstOrNull { it.key == skinName } ?: return ThemeParseResult.Unsupported

            (fields.keys - Fields).firstOrNull()?.let { return ThemeParseResult.Invalid(it) }
            val name = (fields["name"] as? String)?.takeIf { it.isNotBlank() && it.length <= MAX_NAME_LENGTH }
                ?: return ThemeParseResult.Invalid("name")
            val mode = ThemeTemplateMode.entries.firstOrNull { it.key == fields["mode"] }
                ?: return ThemeParseResult.Invalid("mode")
            val colors = colors(fields["colors"]) ?: return ThemeParseResult.Invalid("colors")
            val scene = token(fields["scene"]) ?: return ThemeParseResult.Invalid("scene")
            val decor = token(fields["decor"]) ?: return ThemeParseResult.Invalid("decor")
            val effect = effect(fields["effect"]) ?: return ThemeParseResult.Invalid("effect")
            return ThemeParseResult.Valid(ThemeTemplate(name, skin, mode, colors, scene, decor, effect))
        }

        private fun token(value: Any?): String? = (value as? String)?.takeIf(Token::matches)

        private fun colors(value: Any?): ThemeColors? {
            val map = value as? Map<*, *> ?: return null
            if (map.keys != ColorFields) return null
            val rgb = ColorFields.associateWith { key ->
                (map[key] as? String)?.takeIf(Rgb::matches)?.drop(1)?.toInt(16) ?: return null
            }
            return ThemeColors(
                background = rgb.getValue("background"),
                panel = rgb.getValue("panel"),
                content = rgb.getValue("content"),
                accent = rgb.getValue("accent"),
                accentContent = rgb.getValue("accentContent"),
                outline = rgb.getValue("outline"),
            )
        }

        private fun effect(value: Any?): ThemeEffect? {
            val map = value as? Map<*, *> ?: return null
            if (map.keys != EffectFields) return null
            val type = ThemeEffectType.entries.firstOrNull { it.key == map["type"] } ?: return null
            val intensity = (map["intensity"] as? Number)?.toFloat()?.takeIf { it in 0f..1f } ?: return null
            return ThemeEffect(type, intensity)
        }
    }
}

enum class ThemeSkin(val key: String) {
    BASE("base"),
    WINTER("winter"),
    SPACE("space"),
    PIXEL("pixel"),
    RETRO("retro"),
}

enum class ThemeTemplateMode(val key: String) { LIGHT("light"), DARK("dark") }

/** Colours as 0xRRGGBB. */
data class ThemeColors(
    val background: Int,
    val panel: Int,
    val content: Int,
    val accent: Int,
    val accentContent: Int,
    val outline: Int,
)

data class ThemeEffect(val type: ThemeEffectType, val intensity: Float)

enum class ThemeEffectType(val key: String) {
    NONE("none"),
    SNOW("snow"),
    STARS("stars"),
    RAIN("rain"),
    LEAVES("leaves"),
}

/** What [ThemeTemplate.parse] made of the input. Only [Valid] changes the look; the rest keep the base one. */
sealed interface ThemeParseResult {
    data class Valid(val template: ThemeTemplate) : ThemeParseResult

    data object Unsupported : ThemeParseResult

    data class Invalid(val field: String) : ThemeParseResult
}
