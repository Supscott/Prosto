package com.jestk.browser.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DynamicBarColorsTest {

    private val red = Color(0xFFE53935)
    private val white = Color.White
    private val darkTeal = Color(0xFF06201D)

    private fun resolve(
        isDark: Boolean,
        top: Color?,
        bottom: Color?,
        isDockAtTop: Boolean = false,
        isNeutral: Boolean = false,
    ) = DynamicBarColors.resolve(
        isDark = isDark,
        isHomeOrNeutralScreen = isNeutral,
        isDockAtTop = isDockAtTop,
        topThemeColor = top?.toArgb(),
        bottomThemeColor = bottom?.toArgb(),
    )

    private fun flat(color: Color) = ResolvedBarColors(color, color, color, color)

    @Test
    fun resolve_neutralScreens_keepThePlainThemeBackground() {
        assertThat(resolve(isDark = false, red, red, isNeutral = true)).isEqualTo(flat(ProstoCanvasFloor))
        assertThat(resolve(isDark = true, red, red, isDockAtTop = true, isNeutral = true))
            .isEqualTo(flat(DarkBackground))
    }

    @Test
    fun resolve_bottomStrip_fadesFromTheSiteColorToTheTheme() {
        for (color in listOf(red, white, darkTeal)) {
            val light = resolve(isDark = false, color, color)
            assertThat(light.bottomPageColor).isEqualTo(color)
            assertThat(light.bottomScreenColor).isEqualTo(ProstoCanvasFloor)

            // A bright site keeps its real colour at the page's edge in the dark theme too.
            val dark = resolve(isDark = true, color, color)
            assertThat(dark.bottomPageColor).isEqualTo(color)
            assertThat(dark.bottomScreenColor).isEqualTo(DarkBackground)
        }
    }

    @Test
    fun resolve_navigationBarIcons_followTheThemeWhateverTheSite() {
        for (color in listOf(red, white, darkTeal, null)) {
            assertThat(resolve(isDark = false, color, color).isAppearanceLightNavigationBars).isTrue()
            assertThat(resolve(isDark = true, color, color).isAppearanceLightNavigationBars).isFalse()
        }
    }

    @Test
    fun resolve_dockAtTop_fadesTheTopStripAndKeepsThemeStatusIcons() {
        val dark = resolve(isDark = true, white, darkTeal, isDockAtTop = true)
        assertThat(dark.topPageColor).isEqualTo(white)
        assertThat(dark.topScreenColor).isEqualTo(DarkBackground)
        assertThat(dark.isAppearanceLightStatusBars).isFalse()

        val light = resolve(isDark = false, darkTeal, darkTeal, isDockAtTop = true)
        assertThat(light.topPageColor).isEqualTo(darkTeal)
        assertThat(light.topScreenColor).isEqualTo(ProstoCanvasFloor)
        assertThat(light.isAppearanceLightStatusBars).isTrue()
    }

    @Test
    fun resolve_dockAtBottom_paintsTheStatusBarFlatWithTheSiteColor() {
        val result = resolve(isDark = false, red, white)

        assertThat(result.topPageColor).isEqualTo(red)
        assertThat(result.topScreenColor).isEqualTo(red)
        assertThat(result.isAppearanceLightStatusBars).isFalse()
        assertThat(result.bottomPageColor).isEqualTo(white)
    }

    @Test
    fun resolve_dockAtBottom_darkTheme_brightStatusBarFallsBackToTheTheme() {
        val result = resolve(isDark = true, white, white)

        assertThat(result.topPageColor).isEqualTo(DarkBackground)
        assertThat(result.topScreenColor).isEqualTo(DarkBackground)
    }

    @Test
    fun resolve_missingBottomColorFallsBackToTopColor() {
        assertThat(resolve(isDark = false, red, bottom = null).bottomPageColor).isEqualTo(red)
    }

    @Test
    fun resolve_noSiteColorsGiveTheThemeBackground() {
        assertThat(resolve(isDark = false, top = null, bottom = null)).isEqualTo(flat(ProstoCanvasFloor))
        assertThat(resolve(isDark = true, top = null, bottom = null, isDockAtTop = true))
            .isEqualTo(flat(DarkBackground))
    }
}
