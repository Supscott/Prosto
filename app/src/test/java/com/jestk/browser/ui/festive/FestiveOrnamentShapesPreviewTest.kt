package com.jestk.browser.ui.festive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.prostoSkyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** PRO-244 mock stage: every ornament shape (rows) in every palette colour (columns). */
@RunWith(RobolectricTestRunner::class)
// Wide enough for the grid at density scale 2.
@Config(qualifiers = "w500dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FestiveOrnamentShapesPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val faviconColors = listOf(Color(0xFF4285F4), Color(0xFF24292E), Color(0xFFFF4500), Color(0xFF111111))
    private val capAngles = listOf(-45f, -20f, 0f, 20f, 45f)

    private fun capture(isDark: Boolean, fileName: String) {
        val widthDp = 236
        val heightDp = 244
        val scale = 2f
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density * scale, 1f)) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                        Box(Modifier.size(widthDp.dp, heightDp.dp).prostoSkyBackground(isDark = isDark)) { ShapesGrid(isDark) }
                    }
                }
            }
        }
        val pxPerDp = composeRule.activity.resources.displayMetrics.density * scale
        composeRule.capturePreview(
            fileName,
            cropWidthPx = (widthDp * pxPerDp).toInt(),
            cropHeightPx = (heightDp * pxPerDp).toInt(),
        )
    }

    @Composable
    private fun ShapesGrid(isDark: Boolean) {
        Column(Modifier.padding(start = 10.dp, top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OrnamentShape.entries.forEachIndexed { row, shape ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (color in 0 until 5) {
                        OrnamentBall(color, isDark = isDark, capAngle = capAngles[(row + color) % 5], shape = shape) {
                            Favicon(color)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Favicon(index: Int) {
        Box(
            Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(faviconColors[index % faviconColors.size]),
            contentAlignment = Alignment.Center,
        ) {
            Text("ABCDE"[index].toString(), color = Color.White, fontSize = with(LocalDensity.current) { 11.dp.toSp() }, maxLines = 1)
        }
    }

    @Test
    fun shapesLight() = capture(false, "festive_ornament_shapes_light.png")

    @Test
    fun shapesDark() = capture(true, "festive_ornament_shapes_dark.png")
}
