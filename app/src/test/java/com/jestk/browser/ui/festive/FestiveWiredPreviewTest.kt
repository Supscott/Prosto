package com.jestk.browser.ui.festive

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import com.jestk.browser.testing.CoilIdleTracker
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.navigation.TabCircleButton
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * PRO-181: the New Year theme on the real dock and the real home screen. [FestiveState.motionAllowed]
 * stays false, so the clocks hold one static frame (an endless frame loop would keep the test from idling).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FestiveWiredPreviewTest {
    private companion object {
        const val UNLOADED = "unloaded"
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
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
                            Modifier.width(widthDp.dp).height(heightDp.dp).background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.BottomCenter,
                        ) { content() }
                    }
                }
            }
        }
        val px = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (widthDp * px).toInt(), cropHeightPx = (heightDp * px).toInt())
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

    /** PRO-522: the dock frost, light and dark at fontScale 1.3 (dockLight and dockDark show it too). */
    @Test
    fun dockFrostLight() = dock(false, "PRO-522-frost-light.png")

    @Test
    fun dockFrostDarkLargeFont() = dock(true, "PRO-522-frost-dark-font13.png", fontScale = 1.3f)

    @Test
    fun dockWithIncognitoActive() = dock(false, "festive_real_dock_incognito_active.png", activeId = "t3")

    /** The real inactive chip in each shape with a site icon; the last has none and keeps its letter. */
    private fun captureChipShapes(isDark: Boolean, fileName: String, fontScale: Float = 1f) {
        val ids = OrnamentShape.entries.map { shape -> (0..999).map { "tab-$it" }.first { ornamentShapeFor(it.hashCode()) == shape } }
        val chips =
            ids.mapIndexed { i, id -> Tab(id = id, title = "Site", url = "https://s$i.com", faviconUrl = "https://s$i.com/favicon.ico") } +
                Tab(id = "plain", title = "News", url = "https://news.example")
        captureChips(chips, 300, isDark, fileName, fontScale)
    }

    /** Tabs whose id starts with [UNLOADED] are drawn as unloaded. */
    private fun captureChips(chips: List<Tab>, widthDp: Int, isDark: Boolean, fileName: String, fontScale: Float) {
        val coil = CoilIdleTracker.install(composeRule.activity)
        try {
            composeRule.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale), LocalFestiveState provides on) {
                    JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                        CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                            Row(
                                Modifier.width(widthDp.dp).height(60.dp).background(MaterialTheme.colorScheme.surface),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                chips.forEachIndexed { i, tab ->
                                    TabCircleButton(
                                        tab = tab,
                                        isDark = isDark,
                                        isLoaded = !tab.id.startsWith(UNLOADED),
                                        onClick = {},
                                        onClose = {},
                                        modifier = Modifier.festiveOrnament(i, tab.id),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            composeRule.waitForIdle()
            coil.awaitIdle()
            val px = composeRule.activity.resources.displayMetrics.density
            composeRule.capturePreview(fileName, cropWidthPx = (widthDp * px).toInt(), cropHeightPx = (60 * px).toInt())
        } finally {
            CoilIdleTracker.uninstall()
        }
    }

    @Test
    fun chipShapesLight() = captureChipShapes(false, "festive_chip_shapes_light.png")

    @Test
    fun chipShapesDark() = captureChipShapes(true, "festive_chip_shapes_dark.png")

    @Test
    fun chipShapesDarkLargeFont() = captureChipShapes(true, "festive_chip_shapes_dark_font13.png", fontScale = 1.3f)

    private fun iconFile(name: String, width: Int, height: Int, draw: Canvas.() -> Unit): String {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).draw()
        val file = File(composeRule.activity.cacheDir, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    /**
     * PRO-250: white, wide, dark and opaque-white-with-a-logo icons, then the white and wide ones
     * unloaded. Only the first and the fifth get the slate backdrop.
     */
    private fun captureIconKinds(isDark: Boolean, fileName: String, fontScale: Float = 1f) {
        fun paint(argb: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb }
        val white =
            iconFile("white", 64, 64) {
                drawCircle(32f, 32f, 32f, paint(Color.WHITE))
                val hole = paint(Color.TRANSPARENT).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
                drawCircle(32f, 28f, 16f, hole)
                drawRect(24f, 36f, 40f, 64f, hole)
            }
        val wide =
            iconFile("wide", 96, 48) {
                drawColor(0xFF1E88E5.toInt())
                drawCircle(48f, 24f, 16f, paint(Color.YELLOW))
            }
        val dark = iconFile("dark", 64, 64) { drawCircle(32f, 32f, 28f, paint(0xFF202020.toInt())) }
        val logoOnWhite =
            iconFile("logo_on_white", 64, 64) {
                drawColor(Color.WHITE)
                drawRect(16f, 16f, 48f, 48f, paint(0xFF202020.toInt()))
            }
        val icons = listOf("a" to white, "b" to wide, "c" to dark, "d" to logoOnWhite, "$UNLOADED-a" to white, "$UNLOADED-b" to wide)
        val chips = icons.map { (id, path) -> Tab(id = id, title = "Site", url = "https://$id.example", faviconUrl = path) }
        captureChips(chips, 300, isDark, fileName, fontScale)
    }

    @Test
    fun iconKindsLight() = captureIconKinds(false, "festive_icon_kinds_light.png")

    @Test
    fun iconKindsDark() = captureIconKinds(true, "festive_icon_kinds_dark.png")

    @Test
    fun iconKindsDarkLargeFont() = captureIconKinds(true, "festive_icon_kinds_dark_font13.png", fontScale = 1.3f)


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
    fun homeOutOfSeasonWithThemeOff_hasNoToggle() {
        capture(412, 300, false, "festive_real_home_out_of_season.png", festive = FestiveState(inSeason = false, enabled = false)) {
            HomeScreen(uiState = home, onEvent = {}, isPreview = true)
        }

        composeRule.onNodeWithTag("festive_theme_toggle").assertDoesNotExist()
    }

    @Test
    fun homeOutOfSeasonWithThemeOn_keepsTheToggle() {
        capture(412, 300, false, "festive_real_home_out_of_season_on.png", festive = FestiveState(inSeason = false, enabled = true)) {
            HomeScreen(uiState = home, onEvent = {}, isPreview = true)
        }

        composeRule.onNodeWithTag("festive_theme_toggle").assertExists()
    }

    @Test
    fun toggleTap_sendsTheOppositeValue() {
        val events = mutableListOf<BrowserUiEvent>()
        capture(412, 300, false, "festive_real_home_toggle_tap.png", festive = on) {
            HomeScreen(uiState = home, onEvent = { events += it }, isPreview = true)
        }

        composeRule.onNodeWithContentDescription("Winter theme: on").assertIsDisplayed().performClick()

        assertThat(events).contains(SetFestiveThemeEnabled(false))
    }
}
