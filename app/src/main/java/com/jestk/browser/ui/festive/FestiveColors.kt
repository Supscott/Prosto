package com.jestk.browser.ui.festive

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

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

    val ornamentCount: Int get() = ornamentLight.size

    /** Falling flakes: white on dark, pale blue-grey on light, where white would vanish. */
    fun flake(isDark: Boolean): Color = if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFFB8C7D9)

    fun capFill(isDark: Boolean): Color = if (isDark) Color.White.copy(alpha = 0.88f) else Color.White

    fun capShadow(isDark: Boolean): Color =
        if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF5F7790).copy(alpha = 0.24f)

    fun capOutline(isDark: Boolean): Color = if (isDark) Color.Transparent else Color(0xFFB4C4D6)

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

/** Stable palette index for a tab: the same id always gets the same ball. */
fun ornamentIndexFor(tabId: String): Int = Math.floorMod(tabId.hashCode(), FestiveColors.ornamentCount)
