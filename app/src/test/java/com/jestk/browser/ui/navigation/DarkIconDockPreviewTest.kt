package com.jestk.browser.ui.navigation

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.CoilIdleTracker
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.components.DARK_ICON_BACKDROP_TAG
import com.jestk.browser.ui.festive.FestiveState
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.theme.DarkDockSurface
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import androidx.compose.ui.graphics.Color as ComposeColor

/**
 * PRO-276: an almost black icon in the dock, the New Year theme off. First row: the real dock.
 * Second row: the expanded pill, the compact pill, a loaded and an unloaded inactive tab. Each
 * `SiteFavicon` call site in the dock is checked for the backdrop on its own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DarkIconDockPreviewTest {
    private companion object {
        const val DOCK = "dock"
        const val EXPANDED_PILL = "expanded_pill"
        const val COMPACT_PILL = "compact_pill"
        const val LOADED_TAB = "loaded_tab"
        const val UNLOADED_TAB = "unloaded_tab"
        const val ORNAMENT_TAB = "ornament_tab"
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    @After
    fun tearDown() = CoilIdleTracker.uninstall()

    /** Shaped like GitHub's mark: a near black disc with a transparent figure cut out. */
    private fun blackIcon(): String {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawCircle(32f, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF24292E.toInt() })
        val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        canvas.drawCircle(32f, 28f, 16f, hole)
        canvas.drawRect(24f, 36f, 40f, 64f, hole)
        val file = File(composeRule.activity.cacheDir, "black.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    private fun capture(isDark: Boolean, fileName: String, fontScale: Float = 1f, incognitoActive: Boolean = false) {
        val icon = blackIcon()
        val tabs =
            listOf(
                Tab(id = "t1", title = "GitHub", url = "https://github.com", faviconUrl = icon),
                Tab(id = "t2", title = "GitHub issues", url = "https://github.com/issues", faviconUrl = icon),
                Tab(id = "t3", title = "Secret", url = "https://secret.example", faviconUrl = icon, isIncognito = true),
            )
        val activeId = if (incognitoActive) "t3" else "t1"
        val dockIsDark = isDark || incognitoActive
        val coil = CoilIdleTracker.install(composeRule.activity)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalVibrationFeedback provides vibration,
                LocalDensity provides Density(density.density, fontScale),
            ) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides dockIsDark) {
                        val pillColor = if (dockIsDark) DarkDockSurface else ComposeColor.White
                        Column(
                            Modifier.width(380.dp).background(MaterialTheme.colorScheme.surface),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val state = BrowserUiState(tabs = tabs.map { it.copy(isActive = it.id == activeId) }, activeTabId = activeId)
                            Box(Modifier.testTag(DOCK)) { UnifiedBottomBar(uiState = state, onEvent = {}) }
                            Row(
                                Modifier.width(380.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(false, true).forEach { compact ->
                                    ActiveTabPill(
                                        title = "GitHub",
                                        domain = "github.com",
                                        url = "https://github.com",
                                        faviconUrl = icon,
                                        isHome = false,
                                        backgroundColor = pillColor,
                                        isDark = dockIsDark,
                                        onOpenSearch = {},
                                        onClose = {},
                                        onShare = {},
                                        isCompact = compact,
                                        modifier = Modifier
                                            .width(if (compact) 38.dp else 180.dp)
                                            .testTag(if (compact) COMPACT_PILL else EXPANDED_PILL),
                                    )
                                }
                                listOf(true, false).forEach { loaded ->
                                    InactiveTabButton(
                                        tab = tabs[1],
                                        isDark = dockIsDark,
                                        isLoaded = loaded,
                                        onClick = {},
                                        onClose = {},
                                        modifier = Modifier.testTag(if (loaded) LOADED_TAB else UNLOADED_TAB),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        val px = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (380 * px).toInt(), cropHeightPx = (112 * px).toInt())
    }

    private fun backdropsIn(container: String): Int =
        composeRule
            .onAllNodes(hasTestTag(DARK_ICON_BACKDROP_TAG) and hasAnyAncestor(hasTestTag(container)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .size

    private fun assertBackdrops(expected: Boolean) {
        // The real dock holds the active pill and two inactive tabs.
        assertThat(backdropsIn(DOCK)).isEqualTo(if (expected) 3 else 0)
        listOf(EXPANDED_PILL, COMPACT_PILL, LOADED_TAB, UNLOADED_TAB).forEach {
            assertWithMessage(it).that(backdropsIn(it)).isEqualTo(if (expected) 1 else 0)
        }
    }

    @Test
    fun light() {
        capture(false, "dark_icon_dock_light.png")
        assertBackdrops(false)
    }

    @Test
    fun dark() {
        capture(true, "dark_icon_dock_dark.png")
        assertBackdrops(true)
    }

    @Test
    fun darkLargeFont() = capture(true, "dark_icon_dock_dark_font13.png", fontScale = 1.3f)

    @Test
    fun incognitoActiveInLightTheme() {
        capture(false, "dark_icon_dock_incognito_active.png", incognitoActive = true)
        assertBackdrops(true)
    }

    /** The festive fade is at its default of 1, so the ornament is fully on. */
    @Test
    fun darkOrnament_hasNoBackdrop_unlikeThePlainTab() {
        val tab = Tab(id = "t1", title = "GitHub", url = "https://github.com", faviconUrl = blackIcon())
        val coil = CoilIdleTracker.install(composeRule.activity)
        composeRule.setContent {
            Row {
                listOf(ORNAMENT_TAB to FestiveState(inSeason = true, enabled = true), LOADED_TAB to FestiveState.Off)
                    .forEach { (tag, festive) ->
                        CompositionLocalProvider(LocalFestiveState provides festive) {
                            InactiveTabButton(tab = tab, isDark = true, onClick = {}, onClose = {}, modifier = Modifier.testTag(tag))
                        }
                    }
            }
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        composeRule.waitForIdle()

        assertThat(backdropsIn(ORNAMENT_TAB)).isEqualTo(0)
        assertThat(backdropsIn(LOADED_TAB)).isEqualTo(1)
    }
}
