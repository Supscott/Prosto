package com.jestk.browser.ui.app

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.theme.DynamicBarColors
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val FRAME_WIDTH_DP = 360
private const val FRAME_HEIGHT_DP = 240

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PageStripsPreviewTest {

    private val sites = listOf(Color(0xFFFAFAFA), Color(0xFF111418), Color(0xFFE53935))

    private class Layout(
        val title: String,
        val isDockShown: Boolean,
        val navigationBar: Int,
        val isDockAtTop: Boolean = false,
    )

    private val layouts = listOf(
        Layout("dock, gestures", isDockShown = true, navigationBar = 24),
        Layout("dock, 3 buttons", isDockShown = true, navigationBar = 48),
        Layout("hidden, gestures", isDockShown = false, navigationBar = 24),
        Layout("hidden, 3 buttons", isDockShown = false, navigationBar = 48),
        Layout("dock at top", isDockShown = true, navigationBar = 24, isDockAtTop = true),
        Layout("dock at top, hidden", isDockShown = false, navigationBar = 24, isDockAtTop = true),
    )

    @Composable
    private fun Frame(mode: ThemeMode, site: Color, layout: Layout) {
        JestkBrowserTheme(themeMode = mode) {
            val colors = DynamicBarColors.resolve(
                isDark = mode == ThemeMode.DARK,
                isHomeOrNeutralScreen = false,
                isDockAtTop = layout.isDockAtTop,
                topThemeColor = site.toArgb(),
                bottomThemeColor = site.toArgb(),
                defaultBg = MaterialTheme.colorScheme.surface,
            )
            val chrome = if (layout.isDockShown) DockTopAboveNavBar else 0.dp
            val statusBar = 24.dp
            val chromeTop = if (layout.isDockAtTop) chrome else 0.dp
            val chromeBottom = if (layout.isDockAtTop) 0.dp else chrome
            Box(Modifier.size(FRAME_WIDTH_DP.dp, FRAME_HEIGHT_DP.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawPageStrips(
                        colors = colors,
                        statusBar = statusBar.toPx(),
                        chromeTop = chromeTop.toPx(),
                        navigationBar = layout.navigationBar.dp.toPx(),
                        chromeBottom = chromeBottom.toPx(),
                    )
                }
                // The page itself, over its viewport.
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(top = statusBar + chromeTop, bottom = layout.navigationBar.dp + chromeBottom)
                        .background(site),
                )
                if (layout.isDockShown) {
                    UnifiedBottomBar(
                        uiState = BrowserUiState(
                            tabs = listOf(Tab(id = "1", url = "https://example.org", title = "Example", isActive = true)),
                            activeTabId = "1",
                        ),
                        onEvent = {},
                        modifier = Modifier
                            .align(if (layout.isDockAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                            .padding(
                                top = if (layout.isDockAtTop) 24.dp else 0.dp,
                                bottom = if (layout.isDockAtTop) 0.dp else layout.navigationBar.dp,
                            ),
                    )
                }
                NavigationBar(mode, layout.navigationBar, Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    /** A stand-in for the system's handle or buttons, in the icon colour the theme asks for. */
    @Composable
    private fun NavigationBar(mode: ThemeMode, height: Int, modifier: Modifier) {
        val icon = if (mode == ThemeMode.DARK) Color(0xFFE0E0E0) else Color(0xFF44474E)
        Box(modifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) {
            if (height < 48) {
                Box(Modifier.size(108.dp, 4.dp).background(icon, RoundedCornerShape(2.dp)))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(64.dp)) {
                    repeat(3) { Box(Modifier.size(14.dp).background(icon, RoundedCornerShape(7.dp))) }
                }
            }
        }
    }

    private fun renderGrid(mode: ThemeMode, fileName: String) {
        val density = 2
        val labelDp = 24
        val gapDp = 8
        renderComposePreview(
            fileName = fileName,
            width = (FRAME_WIDTH_DP + gapDp) * sites.size * density,
            height = (FRAME_HEIGHT_DP + labelDp) * layouts.size * density,
        ) {
            Column(Modifier.fillMaxSize().background(Color(0xFF8A8A8A))) {
                layouts.forEach { layout ->
                    Text(layout.title, color = Color.White, modifier = Modifier.height(labelDp.dp).padding(start = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(gapDp.dp)) {
                        sites.forEach { site -> Box(Modifier.width(FRAME_WIDTH_DP.dp)) { Frame(mode, site, layout) } }
                    }
                }
            }
        }
    }

    @Test
    fun renderLightTheme() = renderGrid(ThemeMode.LIGHT, "page_strips_light.png")

    @Test
    fun renderDarkTheme() = renderGrid(ThemeMode.DARK, "page_strips_dark.png")

    @Test
    fun strips_meetThePageInTheSiteColorAndEndInTheThemeColor() {
        val site = Color(0xFFE53935)
        val theme = Color(0xFF101418)
        val colors = DynamicBarColors.resolve(
            isDark = true,
            isHomeOrNeutralScreen = false,
            isDockAtTop = true,
            topThemeColor = site.toArgb(),
            bottomThemeColor = site.toArgb(),
            defaultBg = theme,
        )
        // Page viewport from 24 + 80 = 104 px to 400 - 48 = 352 px; no chrome at the bottom.
        val file = renderComposePreview("page_strips_pixels.png", width = 100, height = 400) {
            Canvas(Modifier.fillMaxSize()) {
                drawPageStrips(colors, statusBar = 24f, chromeTop = 80f, navigationBar = 48f, chromeBottom = 0f)
            }
        }
        val bitmap = BitmapFactory.decodeFile(file.path)
        fun assertColor(y: Int, expected: Color) {
            val pixel = Color(bitmap.getPixel(50, y))
            // Gradient pixels are sampled at their middle and dithered: allow a few levels.
            assertThat(pixel.red).isWithin(0.03f).of(expected.red)
            assertThat(pixel.green).isWithin(0.03f).of(expected.green)
            assertThat(pixel.blue).isWithin(0.03f).of(expected.blue)
        }

        assertColor(0, theme)
        assertColor(23, theme)
        assertColor(103, site)
        assertColor(200, site)
        assertColor(352, site)
        assertColor(399, theme)
        assertThat(bitmap.getPixel(50, 376)).isNotEqualTo(site.toArgb())
        assertThat(bitmap.getPixel(50, 376)).isNotEqualTo(theme.toArgb())
    }

    @Test
    fun strips_keepTheThemeColorUnderTheStatusIconsWithoutADock() {
        val site = Color(0xFF111418)
        val theme = Color(0xFFF8F9FF)
        val colors = DynamicBarColors.resolve(
            isDark = false,
            isHomeOrNeutralScreen = false,
            isDockAtTop = true,
            topThemeColor = site.toArgb(),
            bottomThemeColor = site.toArgb(),
            defaultBg = theme,
        )
        val file = renderComposePreview("page_strips_hidden_top.png", width = 100, height = 400) {
            Canvas(Modifier.fillMaxSize()) {
                drawPageStrips(colors, statusBar = 100f, chromeTop = 0f, navigationBar = 48f, chromeBottom = 0f)
            }
        }
        val bitmap = BitmapFactory.decodeFile(file.path)

        listOf(0, 50, 69).forEach { y -> assertThat(Color(bitmap.getPixel(50, y)).red).isWithin(0.03f).of(theme.red) }
        assertThat(Color(bitmap.getPixel(50, 99)).red).isWithin(0.05f).of(site.red)
    }
}
