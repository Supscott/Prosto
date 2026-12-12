package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.Density
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.testing.capturePreview
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the lifted dock with its menu (PRO-173): light, dark, a large font in Russian and a top dock. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h260dp-xxhdpi")
class DockMenuPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun render(
        name: String,
        mode: ThemeMode = ThemeMode.LIGHT,
        fontScale: Float = 1f,
        layout: DockLayout = DockLayout.TAB_PILL,
    ) {
        val state =
            BrowserUiState(
                tabs =
                    listOf(
                        Tab(id = "1", url = "https://example.com", title = "Example Domain", isActive = true),
                        Tab(id = "2", url = "https://duckduckgo.com", title = "DuckDuckGo"),
                    ),
                activeTabId = "1",
                currentUrl = "https://example.com",
                pageTitle = "Example Domain",
                isMenuExpanded = true,
                settings = BrowserSettings(dockLayout = layout),
            )
        composeRule.setContent {
            val base = LocalDensity.current
            JestkBrowserTheme(themeMode = mode) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                        contentAlignment = if (layout.isDockAtTop) Alignment.TopCenter else Alignment.BottomCenter,
                    ) {
                        UnifiedBottomBar(uiState = state, onEvent = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.capturePreview(name)
    }

    @Test
    fun light() = render("dock_menu_light.png")

    @Test
    fun dark() = render("dock_menu_dark.png", mode = ThemeMode.DARK)

    @Test
    @Config(qualifiers = "ru-w360dp-h260dp-xxhdpi")
    fun russianLargeFont() = render("dock_menu_ru_large.png", fontScale = 1.3f)

    @Test
    fun topDock() = render("dock_menu_top.png", layout = DockLayout.DOCK_TOP)
}
