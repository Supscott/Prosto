package com.jestk.browser.ui.festive

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Glyph colour on an ornament's light inner disc, in both themes. */
val FestiveDiscTint = Color(0xFF3F4947)

/** Colours of the New Year theme (PRO-181). Dark-theme variants are slightly deeper. */
internal object FestiveColors {
    private val ornamentLight =
        listOf(
            Color(0xFFD32F2F), // red
            Color(0xFFF2B01E), // gold
            Color(0xFF2E9E5B), // green
            Color(0xFF2F7FD8), // blue
            Color(0xFFB0BEC5), // silver
        )
    private val ornamentDark =
        listOf(
            Color(0xFFB71C1C),
            Color(0xFFD99A0B),
            Color(0xFF1F7A45),
            Color(0xFF1F5FB0),
            Color(0xFF8E9BA6),
        )

    /** Bulb colours the garland cycles through. */
    private val bulbs =
        listOf(
            Color(0xFFFF4D4D),
            Color(0xFFFFC53D),
            Color(0xFF3DDC84),
            Color(0xFF4DA3FF),
            Color(0xFFD16BFF),
        )

    private val coolRim = Color(0xFFC9D6E3)

    /** Falling flakes: white; on light a thin blue-grey rim keeps them visible on white and mint. */
    fun flake(isDark: Boolean): Color = if (isDark) Color.White.copy(alpha = 0.85f) else Color.White

    fun flakeRim(isDark: Boolean): Color = if (isDark) Color.Transparent else coolRim

    fun capFill(isDark: Boolean): Color = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFFF4F8FC)

    /** Underside shade of a cap: it separates the snow from a white card below it. */
    fun capShadow(isDark: Boolean): Color = if (isDark) Color.Black.copy(alpha = 0.35f) else coolRim

    fun capOutline(isDark: Boolean): Color = if (isDark) Color.Transparent else coolRim

    fun ornamentColor(index: Int, isDark: Boolean): Color =
        (if (isDark) ornamentDark else ornamentLight)[Math.floorMod(index, ornamentLight.size)]

    /** Smooth cycle through the bulb colours; [position] wraps around at 1. */
    fun bulbColor(position: Float): Color {
        val scaled = (position - kotlin.math.floor(position)) * bulbs.size
        val from = scaled.toInt().coerceIn(0, bulbs.size - 1)
        val to = (from + 1) % bulbs.size
        return lerp(bulbs[from], bulbs[to], scaled - from)
    }
}
