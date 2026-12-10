package com.jestk.browser.ui.festive

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Glyph colour on an ornament's light inner disc, in both themes. */
val FestiveDiscTint = Color(0xFF3F4947)

/** Material 3 tones 30, 40 and 80 of one ornament colour (PRO-465). */
private class OrnamentTones(val t30: Color, val t40: Color, val t80: Color)

/** Colours of the winter theme (PRO-181, flat ornaments PRO-465). */
internal object FestiveColors {
    /** Red, gold, green, blue, silver: the order the dock and the garland cycle through. */
    private val ornaments =
        listOf(
            OrnamentTones(Color(0xFF8C1D18), Color(0xFFB3261E), Color(0xFFF2B8B5)),
            OrnamentTones(Color(0xFF5E4200), Color(0xFF7C5800), Color(0xFFF7BD48)),
            OrnamentTones(Color(0xFF00522C), Color(0xFF006D3D), Color(0xFF7ADAA0)),
            OrnamentTones(Color(0xFF00497E), Color(0xFF0B61A4), Color(0xFF9FCAFF)),
            OrnamentTones(Color(0xFF3B4851), Color(0xFF52606A), Color(0xFFBAC8D3)),
        )

    /** Dark gold's body is lighter than tone 30, which reads as brown on the dark dock (PRO-465). */
    private val darkGoldBodyIndex = 1

    /** Body colour of ornament [index]: tone 80 in light, tone 30 in dark (dark gold: halfway from tone 40 to 80). */
    fun ornamentBody(index: Int, isDark: Boolean): Color {
        val i = Math.floorMod(index, ornaments.size)
        val tones = ornaments[i]
        return when {
            !isDark -> tones.t80
            i == darkGoldBodyIndex -> lerp(tones.t40, tones.t80, 0.5f)
            else -> tones.t30
        }
    }

    /** Accent colour (cap, hook, ribbon, bow, cuff, clapper): tone 40 in light, tone 80 in dark. */
    fun ornamentAccent(index: Int, isDark: Boolean): Color {
        val tones = ornaments[Math.floorMod(index, ornaments.size)]
        return if (isDark) tones.t80 else tones.t40
    }

    /** Bulb colours the garland cycles through. */
    private val bulbs =
        listOf(
            Color(0xFFFF4D4D),
            Color(0xFFFFC53D),
            Color(0xFF3DDC84),
            Color(0xFF4DA3FF),
            Color(0xFFD16BFF),
        )

    /** Background of the active Settings button: white snow and text stay readable on it. */
    val buttonNight = Color(0xFF1F5FB0)

    private val coolRim = Color(0xFFC9D6E3)

    /** Falling flakes: white; on light a thin blue-grey rim keeps them visible on white and mint. */
    fun flake(isDark: Boolean): Color = if (isDark) Color.White.copy(alpha = 0.85f) else Color.White

    fun flakeRim(isDark: Boolean): Color = if (isDark) Color.Transparent else coolRim

    fun capFill(isDark: Boolean): Color = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFFF4F8FC)

    /** Underside shade of a cap: it separates the snow from a white card below it. */
    fun capShadow(isDark: Boolean): Color = if (isDark) Color.Black.copy(alpha = 0.35f) else coolRim

    fun capOutline(isDark: Boolean): Color = if (isDark) Color.Transparent else coolRim

    /** The fixed colour of garland bulb [index]: red, gold, green, blue, purple, repeating. */
    fun bulbColor(index: Int): Color = bulbs[Math.floorMod(index, bulbs.size)]
}
