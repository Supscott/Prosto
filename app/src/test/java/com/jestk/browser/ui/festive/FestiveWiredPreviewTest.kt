package com.jestk.browser.ui.festive

import android.graphics.Bitmap
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.prostoSkyBackground
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * PRO-181: the New Year theme on the real dock and the real home screen. The animator scale is set
 * to 0 so the clocks hold one static frame (an endless frame loop would keep the test from idling).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FestiveWiredPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    @Before
    fun freezeAnimations() {
        Settings.Global.putFloat(
            composeRule.activity.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
    }

    private val tabs =
        listOf(
            Tab(id = "t1", title = "Example", url = "https://example.com"),
            Tab(id = "t2", title = "GitHub", url = "https://github.com"),
            Tab(id = "t3", title = "Secret page", url = "https://secret.example", isIncognito = true),
            Tab(id = "t4", title = "Reddit", url = "https://reddit.com"),
            Tab(id = "t5", title = "Wikipedia", url = "https://wikipedia.org"),
        )

    private fun capture(
        widthDp: Int,
        heightDp: Int,
        isDark: Boolean,
        fileName: String,
        fontScale: Float = 1f,
        festive: FestiveState,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalVibrationFeedback provides vibration,
                LocalDensity provides Density(density.density, fontScale),
                LocalFestiveState provides festive,
            ) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                        Box(
                            Modifier.width(widthDp.dp).height(heightDp.dp).prostoSkyBackground(isDark = isDark),
                            contentAlignment = Alignment.BottomCenter,
                        ) { content() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val decor = composeRule.activity.window.decorView
        val full = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(android.graphics.Canvas(full))
        val px = composeRule.activity.resources.displayMetrics.density
        val bitmap =
            Bitmap.createBitmap(full, 0, 0, minOf(full.width, (widthDp * px).toInt()), minOf(full.height, (heightDp * px).toInt()))
        val file = File("build/$fileName")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertThat(file.length()).isGreaterThan(0L)
    }

    private val on = FestiveState(inSeason = true, enabled = true)

    private fun dock(isDark: Boolean, fileName: String, activeId: String = "t1", fontScale: Float = 1f) =
        capture(380, 90, isDark, fileName, fontScale, on) {
            val state = BrowserUiState(tabs = tabs.map { it.copy(isActive = it.id == activeId) }, activeTabId = activeId)
            CompositionLocalProvider(LocalIsDarkTheme provides (isDark || activeId == "t3")) {
                UnifiedBottomBar(uiState = state, onEvent = {})
            }
        }

    @Test
    fun dockLight() = dock(false, "festive_real_dock_light.png")

    @Test
    fun dockDark() = dock(true, "festive_real_dock_dark.png")

    @Test
    fun dockDarkLargeFont() = dock(true, "festive_real_dock_dark_font13.png", fontScale = 1.3f)

    @Test
    fun dockWithIncognitoActive() = dock(false, "festive_real_dock_incognito_active.png", activeId = "t3")

    private val home =
        BrowserUiState(
            blockedAdsCount = 14L,
            blockedTrackersCount = 1200L,
            favorites =
                listOf(
                    FavoriteItem(1, "Google", "https://google.com"),
                    FavoriteItem(2, "GitHub", "https://github.com"),
                    FavoriteItem(3, "Reddit", "https://reddit.com"),
                    FavoriteItem(4, "Wikipedia", "https://wikipedia.org"),
                ),
        )

    @Test
    fun homeLight() = capture(412, 760, false, "festive_real_home_light.png", festive = on) {
        HomeScreen(uiState = home, onEvent = {}, isPreview = true)
    }

    @Test
    fun homeDark() = capture(412, 760, true, "festive_real_home_dark.png", festive = on) {
        HomeScreen(uiState = home, onEvent = {}, isPreview = true)
    }

    @Test
    fun homeSwitchedOff_showsMutedToggleAndNoSnow() =
        capture(412, 400, false, "festive_real_home_off_light.png", festive = FestiveState(inSeason = true, enabled = false)) {
            HomeScreen(uiState = home, onEvent = {}, isPreview = true)
        }

    @Test
    fun homeOutOfSeason_hasNoToggle() {
        capture(412, 300, false, "festive_real_home_out_of_season.png", festive = FestiveState(inSeason = false, enabled = true)) {
            HomeScreen(uiState = home, onEvent = {}, isPreview = true)
        }

        composeRule.onNodeWithTag("festive_theme_toggle").assertDoesNotExist()
    }

    @Test
    fun toggleTap_sendsTheOppositeValue() {
        val events = mutableListOf<BrowserUiEvent>()
        capture(412, 300, false, "festive_real_home_toggle_tap.png", festive = on) {
            HomeScreen(uiState = home, onEvent = { events += it }, isPreview = true)
        }

        composeRule.onNodeWithContentDescription("New Year theme: on").assertIsDisplayed().performClick()

        assertThat(events).contains(SetFestiveThemeEnabled(false))
    }
}
