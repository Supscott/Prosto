package com.jestk.browser.ui.gentheme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.jestk.browser.domain.model.GenLayer
import com.jestk.browser.domain.model.GenPart
import com.jestk.browser.domain.model.GenTheme

/** What a colour word means in the part being painted: "site" and "text" differ from place to place. */
internal data class InkContext(val site: Color? = null, val text: Color? = null)

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
}

/** Reads the colours of a theme and keeps its text readable. */
internal class ThemeInk(theme: GenTheme) {
    private val palette = theme.palette.mapNotNull { (name, value) -> parseHex(value)?.let { name to it } }.toMap()

    val background = named("background", Color.White)
    val surface = named("surface", Color.White)
    val ink = named("ink", Color.Black)
    val muted = named("muted", Color.Gray)
    val accent = named("accent", Color.DarkGray)

    fun named(name: String, default: Color): Color = palette[name] ?: default

    fun color(ref: String?, context: InkContext = InkContext()): Color? = when (ref) {
        null, "", "none", "transparent" -> null
        SITE -> context.site ?: accent
        "text" -> context.text ?: ink
        else -> palette[ref] ?: parseHex(ref)
    }

    /** The colour text of this part lies on: its large layers over [base]. */
    fun backgroundOf(part: GenPart, base: Color, context: InkContext = InkContext()): Color =
        part.layers.filter(::coversPart).fold(base) { below, layer ->
            val colors = layer.gradient?.colors?.mapNotNull { color(it, context) }?.takeIf { it.isNotEmpty() }
            val top = colors?.let(::average) ?: color(layer.fill, context)
            top?.copy(alpha = top.alpha * layer.opacity)?.compositeOver(below) ?: below
        }

    /** [wanted] if it can be read on [background], else the nearest darker or lighter tone that can. */
    fun readable(wanted: Color, background: Color, minimum: Float = TEXT_CONTRAST): Color {
        val solid = wanted.compositeOver(background)
        if (contrast(solid, background) >= minimum) return wanted
        val target = if (contrast(Color.Black, background) >= contrast(Color.White, background)) Color.Black else Color.White
        for (step in 1..10) {
            val tone = lerp(solid, target, step / 10f)
            if (contrast(tone, background) >= minimum) return tone
        }
        return target
    }

    private fun coversPart(layer: GenLayer): Boolean =
        layer.strip == null && layer.drawing == null && layer.inset[0] + layer.inset[2] <= 26f && layer.inset[1] + layer.inset[3] <= 40f

    private fun average(colors: List<Color>) = Color(
        red = colors.map { it.red }.average().toFloat(),
        green = colors.map { it.green }.average().toFloat(),
        blue = colors.map { it.blue }.average().toFloat(),
        alpha = colors.map { it.alpha }.average().toFloat(),
    )

    companion object {
        /** The colour word for the site a tile or tab stands for. */
        const val SITE = "site"
        const val TEXT_CONTRAST = 4.5f
        const val ICON_CONTRAST = 3f

        fun parseHex(text: String): Color? {
            val digits = text.trim().removePrefix("#")
            if (digits.length == text.trim().length) return null
            val full = if (digits.length < 6) digits.map { "$it$it" }.joinToString("") else digits
            val value = full.toLongOrNull(16) ?: return null
            return when (full.length) {
                6 -> Color(0xFF000000 or value)
                8 -> Color(((value and 0xFF) shl 24) or (value shr 8))
                else -> null
            }
        }
    }
}
