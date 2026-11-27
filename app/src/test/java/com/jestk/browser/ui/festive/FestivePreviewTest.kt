package com.jestk.browser.ui.festive

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.DarkDockSurface
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.prostoSkyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** PRO-181 mock stage: renders the New Year components alone and around stand-ins for the dock and home page. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FestivePreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val snowTime = 2300L
    private val garlandTime = 1300L

    private fun capture(
        widthDp: Int,
        heightDp: Int,
        isDark: Boolean,
        fileName: String,
        scale: Float = 1f,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density * scale, fontScale)) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                        Box(Modifier.size(widthDp.dp, heightDp.dp).prostoSkyBackground(isDark = isDark)) { content() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val decor = composeRule.activity.window.decorView
        val full = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(android.graphics.Canvas(full))
        val pxPerDp = composeRule.activity.resources.displayMetrics.density * scale
        val bitmap =
            Bitmap.createBitmap(
                full,
                0,
                0,
                minOf(full.width, (widthDp * pxPerDp).toInt()),
                minOf(full.height, (heightDp * pxPerDp).toInt()),
            )
        val file = File("build/$fileName")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertThat(file.length()).isGreaterThan(0L)
    }

    @Composable
    private fun Favicon(letter: String, color: Color) {
        Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(color), contentAlignment = Alignment.Center) {
            Text(letter, color = Color.White, fontSize = with(LocalDensity.current) { 11.dp.toSp() }, maxLines = 1)
        }
    }

    private val faviconColors = listOf(Color(0xFF4285F4), Color(0xFF24292E), Color(0xFFFF4500), Color(0xFF111111))

    @Composable
    private fun StandInDock(isDark: Boolean) {
        val capsule = RoundedCornerShape(32.dp)
        val dockBg = if (isDark) DarkDockSurface.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.8f)
        val pillBg = if (isDark) DarkDockSurface else Color.White
        val pillWidth = 128.dp
        val clock = remember { mutableLongStateOf(garlandTime) }
        // Snow band behind the whole dock, as in the app: it starts above the dock and runs below it.
        Box(Modifier.offset(x = (-20).dp, y = (-10).dp).width(380.dp).height(70.dp)) {
            SnowfallLayer(config = SnowfallConfig.Dock, isDark = isDark, frozenTimeMillis = snowTime)
        }
        Box(Modifier.width(340.dp).height(50.dp).shadow(6.dp, capsule).clip(capsule).background(dockBg))
        Row(
            Modifier.width(340.dp).height(50.dp).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(pillWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Row(
                    Modifier
                        .offset(y = (-2).dp)
                        .fillMaxWidth()
                        .height(42.dp)
                        .hungGarland(isDark, clock, twinkle = true)
                        .shadow(2.dp, RoundedCornerShape(21.dp))
                        .clip(RoundedCornerShape(21.dp))
                        .background(pillBg)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Favicon("E", faviconColors[0])
                    Text("example.com", fontSize = 13.sp, maxLines = 1, softWrap = false,color = if (isDark) Color(0xFF3FD0C6) else Color(0xFF077670))
                }
            }
            for (i in 0 until 4) {
                OrnamentBall(i + 1, isDark = isDark, capAngle = ornamentCapAngle("tab-$i".hashCode())) { Favicon("ABCD"[i].toString(), faviconColors[i]) }
            }
        }
    }

    @Composable
    private fun StandInHome(isDark: Boolean) {
        val card = if (isDark) Color(0xFF171D1C) else Color.White
        val text = if (isDark) Color(0xFFDEE4E2) else Color(0xFF16201E)
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 64.dp), verticalArrangement = Arrangement.spacedBy(30.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .snowCap(isDark, cornerRadius = 27.dp, capHeight = 7.dp, seed = 1)
                    .shadow(3.dp, RoundedCornerShape(27.dp))
                    .clip(RoundedCornerShape(27.dp))
                    .background(card),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text("Search or enter address", Modifier.padding(start = 20.dp), color = text.copy(alpha = 0.6f), fontSize = 15.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("G", "H", "R", "W").forEachIndexed { i, letter ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            Modifier
                                .size(64.dp)
                                .let { if (i != 2) it.snowCap(isDark, cornerRadius = 18.dp, capHeight = 6.dp, seed = 10 + i) else it }
                                .shadow(2.dp, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .background(card),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(faviconColors[i]), contentAlignment = Alignment.Center) {
                                Text(letter, color = Color.White, fontSize = 15.sp)
                            }
                        }
                        Text(listOf("Google", "GitHub", "Reddit", "Wiki")[i], color = text, fontSize = 12.sp)
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .snowCap(isDark, cornerRadius = 20.dp, capHeight = 8.dp, seed = 5)
                    .clip(RoundedCornerShape(20.dp))
                    .background(card)
                    .border(BorderStroke(1.dp, text.copy(alpha = 0.08f)), RoundedCornerShape(20.dp))
                    .padding(16.dp),
            ) {
                Text("1 200 trackers blocked", color = text, fontSize = 16.sp)
            }
        }
        SnowfallLayer(config = SnowfallConfig.Home, isDark = isDark, frozenTimeMillis = snowTime)
    }

    @Composable
    private fun ComponentsSheet(isDark: Boolean) {
        val card = if (isDark) Color(0xFF171D1C) else Color.White
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until 7) {
                    OrnamentBall(i, isDark = isDark) { Favicon("ABCDEFG"[i].toString(), faviconColors[i % 4]) }
                }
            }
            val clock = remember { mutableLongStateOf(garlandTime) }
            Box(
                Modifier
                    .width(150.dp)
                    .height(42.dp)
                    .hungGarland(isDark, clock, twinkle = true)
                    .shadow(2.dp, RoundedCornerShape(21.dp))
                    .clip(RoundedCornerShape(21.dp))
                    .background(card),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.padding(top = 8.dp).size(70.dp, 34.dp).snowCap(isDark, 12.dp, seed = 3).clip(RoundedCornerShape(12.dp)).background(card))
                Box(Modifier.padding(top = 8.dp).size(70.dp, 34.dp).snowCap(isDark, 17.dp, seed = 4).clip(RoundedCornerShape(17.dp)).background(card))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(70.dp, 80.dp).clip(RoundedCornerShape(10.dp)).background(card)) {
                    SnowfallLayer(config = SnowfallConfig.Dock, isDark = isDark, frozenTimeMillis = snowTime)
                }
                Box(Modifier.size(70.dp, 80.dp).clip(RoundedCornerShape(10.dp)).background(card)) {
                    SnowfallLayer(config = SnowfallConfig.Home, isDark = isDark, frozenTimeMillis = snowTime)
                }
            }
        }
    }

    @Test
    fun dockLight() = capture(380, 90, false, "festive_dock_light.png") {
        Box(Modifier.padding(start = 20.dp, top = 22.dp)) { StandInDock(false) }
    }

    @Test
    fun dockDark() = capture(380, 90, true, "festive_dock_dark.png") {
        Box(Modifier.padding(start = 20.dp, top = 22.dp)) { StandInDock(true) }
    }

    @Test
    fun dockDarkLargeFont() = capture(380, 90, true, "festive_dock_dark_font13.png", fontScale = 1.3f) {
        Box(Modifier.padding(start = 20.dp, top = 22.dp)) { StandInDock(true) }
    }

    @Test
    fun homeLight() = capture(360, 480, false, "festive_home_light.png") { StandInHome(false) }

    @Test
    fun homeDark() = capture(360, 480, true, "festive_home_dark.png") { StandInHome(true) }

    @Test
    fun componentsLight() = capture(190, 290, false, "festive_components_light.png", scale = 2f) { ComponentsSheet(false) }

    @Test
    fun componentsDark() = capture(190, 290, true, "festive_components_dark.png", scale = 2f) { ComponentsSheet(true) }
}
