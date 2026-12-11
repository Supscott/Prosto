package com.jestk.browser.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.ui.views.pageViewportInsets
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole screen of every dock layout: a page (a tinted box stands for the WebView) and Home. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DockLayoutScreenPreviewTest {
    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private fun state(layout: DockLayout, isHome: Boolean, isMenuExpanded: Boolean) =
        BrowserUiState(
            tabs = listOf("example.com", "github.com", "wikipedia.org").mapIndexed { i, host ->
                Tab(id = "t$i", title = host, url = "https://$host")
            },
            activeTabId = "t1",
            currentUrl = "https://github.com",
            pageTitle = "GitHub: where the code lives",
            activeOverlay = if (isHome) OverlayType.HOME else OverlayType.NONE,
            isMenuExpanded = isMenuExpanded,
            settings = BrowserSettings(dockLayout = layout),
        )

    private fun render(
        name: String,
        layout: DockLayout,
        theme: ThemeMode = ThemeMode.LIGHT,
        fontScale: Float = 1f,
        isHome: Boolean = false,
        isMenuExpanded: Boolean = false,
    ) {
        val state = state(layout, isHome, isMenuExpanded)
        renderComposePreview("dock_layout_screen_$name.png", width = 1179, height = 2340, fontScale = fontScale) {
            CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                JestkBrowserTheme(themeMode = theme) {
                    val switcher = rememberWorkspaceSwitcherState()
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                        if (isHome) {
                            HomeScreen(uiState = state, onEvent = {}, modifier = Modifier.fillMaxSize())
                        } else {
                            Box(Modifier.pageViewportInsets(state.pageChrome())) {
                                Column(
                                    Modifier.fillMaxSize().background(Color(0xFF808080).copy(alpha = 0.18f)).padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("Page starts here", color = MaterialTheme.colorScheme.onSurface)
                                    Text("Page ends here", color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                        DockHost(state, {}, isShown = true, workspaceSwitcher = switcher, pagePressCount = { 0 })
                    }
                }
            }
        }
    }

    @Test
    fun addressTop() = render("address_top", DockLayout.ADDRESS_TOP)

    @Test
    fun addressTopDark() = render("address_top_dark", DockLayout.ADDRESS_TOP, ThemeMode.DARK, fontScale = 1.3f)

    @Test
    fun dockTop() = render("dock_top", DockLayout.DOCK_TOP)

    @Test
    fun dockTopHome() = render("dock_top_home", DockLayout.DOCK_TOP, ThemeMode.DARK, fontScale = 1.3f, isHome = true)

    @Test
    fun dockTopMenu() = render("dock_top_menu", DockLayout.DOCK_TOP, isMenuExpanded = true)

    @Test
    fun addressBottomDark() = render("address_bottom_dark", DockLayout.ADDRESS_BOTTOM, ThemeMode.DARK)
}
