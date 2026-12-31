package com.jestk.browser.domain.model

/**
 * House rules for generated themes: the style is free, only what makes a screen look cheap or unreadable is softened.
 * Bevels and grain stay in a style that asks for them ([GenDepth.PERIOD]).
 */
object GenThemeTaste {
    private const val PANEL_RADIUS = 28f
    private const val SHADOW_ALPHA = .45f
    private const val MAX_LAYERS = 5
    private val PANELS = setOf("dock", "menu", "homeCard")

    fun apply(theme: GenTheme): GenTheme {
        if (theme.depth == GenDepth.PERIOD) return theme
        return theme.copy(parts = theme.parts.mapValues { (name, part) -> part.copy(layers = layers(name, part, theme.palette)) })
    }

    private fun layers(name: String, part: GenPart, palette: Map<String, String>) =
        part.layers.map { soften(name, it, palette) }.filter { it.isVisible() }.take(MAX_LAYERS)

    private fun soften(name: String, layer: GenLayer, palette: Map<String, String>): GenLayer {
        val panel = name in PANELS
        val capsule = panel && (layer.shape == "pill" || layer.shape == "circle")
        return layer.copy(
            shape = if (capsule) "round" else layer.shape,
            sizes = when {
                capsule -> listOf(PANEL_RADIUS)
                panel && layer.shape == "round" -> layer.sizes.map { it.coerceAtMost(PANEL_RADIUS) }
                else -> layer.sizes
            },
            bevel = null,
            pattern = layer.pattern?.takeIf { it.kind != "noise" },
            shadows = layer.shadows.take(2).map { soften(it, palette) },
        )
    }

    private fun soften(shadow: GenShadow, palette: Map<String, String>) = shadow.copy(
        color = if (shadow.blur > 4f) fade(palette[shadow.color] ?: shadow.color) else shadow.color,
        dx = shadow.dx.coerceIn(-6f, 6f),
        dy = shadow.dy.coerceIn(-6f, 14f),
        blur = shadow.blur.coerceAtMost(36f),
    )

    private fun fade(color: String): String {
        val digits = color.removePrefix("#")
        if (!color.startsWith("#") || digits.length < 6) return color
        val alpha = digits.drop(6).toIntOrNull(16) ?: 255
        return "#" + digits.take(6) + minOf(alpha, (SHADOW_ALPHA * 255).toInt()).toString(16).padStart(2, '0')
    }

    private fun GenLayer.isVisible() =
        fill != null || gradient != null || stroke != null || pattern != null || shadows.isNotEmpty() || drawing != null
}
