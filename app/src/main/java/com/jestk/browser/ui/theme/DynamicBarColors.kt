package com.jestk.browser.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The colours of the two strips between the page and the screen's edges. In each, the colour at the
 * page's edge fades into the colour at the screen's edge; equal ones give a flat strip.
 */
data class ResolvedBarColors(
    val topPageColor: Color,
    val topScreenColor: Color,
    val bottomPageColor: Color,
    val bottomScreenColor: Color,
) {
    val isAppearanceLightStatusBars: Boolean get() = topScreenColor.luminance() > 0.5f
    val isAppearanceLightNavigationBars: Boolean get() = bottomScreenColor.luminance() > 0.5f
}

object DynamicBarColors {
    /**
     * In Dark Theme, only website colors darker than this threshold fill the flat top strip.
     * Brighter website colors fallback to the neutral background to prevent glaring contrasts.
     */
    const val DARK_MODE_LUMINANCE_THRESHOLD: Float = 0.3f

    /**
     * Resolves the strip colours from the theme and the colours sampled at the page's edges.
     *
     * The bottom strip (dock area and navigation bar) starts from the site's real colour and ends in
     * the theme's [defaultBg], so the navigation bar never follows the page. With the dock at the top
     * the top strip does the same; otherwise the status bar is painted flat with the site's colour.
     */
    fun resolve(
        isDark: Boolean,
        isHomeOrNeutralScreen: Boolean,
        isDockAtTop: Boolean,
        topThemeColor: Int?,
        bottomThemeColor: Int?,
        defaultBg: Color = if (isDark) DarkBackground else ProstoCanvasFloor,
    ): ResolvedBarColors {
        if (isHomeOrNeutralScreen) {
            return ResolvedBarColors(defaultBg, defaultBg, defaultBg, defaultBg)
        }

        val topSiteColor = topThemeColor?.let { Color(it) }
        val topPageColor =
            when {
                topSiteColor == null -> defaultBg
                isDockAtTop -> topSiteColor
                isDark && topSiteColor.luminance() >= DARK_MODE_LUMINANCE_THRESHOLD -> defaultBg
                else -> topSiteColor
            }

        return ResolvedBarColors(
            topPageColor = topPageColor,
            topScreenColor = if (isDockAtTop) defaultBg else topPageColor,
            bottomPageColor = (bottomThemeColor ?: topThemeColor)?.let { Color(it) } ?: defaultBg,
            bottomScreenColor = defaultBg,
        )
    }
}
