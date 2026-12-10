package com.jestk.browser.ui.festive

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.CoilIdleTracker
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * PRO-261: the real dock and home page in the middle of the theme's fade. The dock strip shows, top to
 * bottom, the fade at 1, 0.5 and 0 (still visible, so nothing may be drawn).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FestiveFadePreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private val on = FestiveState(inSeason = true, enabled = true)

    private val tabs =
        listOf(
            Tab(id = "t1", title = "Example", url = "https://example.com", isActive = true),
            Tab(id = "t2", title = "GitHub", url = "https://github.com", faviconUrl = "https://github.com/favicon.ico"),
            Tab(id = "t3", title = "News", url = "https://news.example"),
            Tab(id = "t4", title = "Reddit", url = "https://reddit.com", faviconUrl = "https://reddit.com/favicon.ico"),
            Tab(id = "t5", title = "Wikipedia", url = "https://wikipedia.org"),
        )

    @After
    fun tearDown() = CoilIdleTracker.uninstall()

    private fun capture(
        widthDp: Int,
        heightDp: Int,
        isDark: Boolean,
        fileName: String,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        val coil = CoilIdleTracker.install(composeRule.activity)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalVibrationFeedback provides vibration,
                LocalDensity provides Density(density.density, fontScale),
                LocalFestiveState provides on,
            ) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                        Box(Modifier.width(widthDp.dp).height(heightDp.dp).background(MaterialTheme.colorScheme.surface)) { content() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        val px = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (widthDp * px).toInt(), cropHeightPx = (heightDp * px).toInt())
    }

    private fun dockStrip(isDark: Boolean, fileName: String, fontScale: Float = 1f) =
        capture(380, 270, isDark, fileName, fontScale) {
            Column {
                listOf(1f, 0.5f, 0f).forEach { value ->
                    val fade = remember { mutableFloatStateOf(value) }
                    CompositionLocalProvider(LocalFestiveFade provides fade) {
                        Box(Modifier.width(380.dp).height(90.dp), contentAlignment = Alignment.BottomCenter) {
                            UnifiedBottomBar(uiState = BrowserUiState(tabs = tabs, activeTabId = "t1"), onEvent = {})
                        }
                    }
                }
            }
        }

    private fun home(isDark: Boolean, fileName: String, fontScale: Float = 1f) =
        capture(412, 760, isDark, fileName, fontScale) {
            val state =
                BrowserUiState(
                    blockedAdsCount = 14L,
                    blockedTrackersCount = 1200L,
                    favorites =
                        listOf(
                            FavoriteItem(1, "Google", "https://google.com"),
                            FavoriteItem(2, "GitHub", "https://github.com"),
                        ),
                )
            val fade = remember { mutableFloatStateOf(0.5f) }
            CompositionLocalProvider(LocalFestiveFade provides fade) {
                HomeScreen(uiState = state, onEvent = {}, isPreview = true)
            }
        }

    @Test
    fun dockLight() = dockStrip(false, "festive_fade_dock_light.png")

    @Test
    fun dockDark() = dockStrip(true, "festive_fade_dock_dark.png")

    @Test
    fun dockDarkLargeFont() = dockStrip(true, "festive_fade_dock_dark_font13.png", fontScale = 1.3f)

    @Test
    fun homeLight() = home(false, "festive_fade_home_light.png")

    @Test
    fun homeDark() = home(true, "festive_fade_home_dark.png")

    @Test
    fun homeDarkLargeFont() = home(true, "festive_fade_home_dark_font13.png", fontScale = 1.3f)
}
