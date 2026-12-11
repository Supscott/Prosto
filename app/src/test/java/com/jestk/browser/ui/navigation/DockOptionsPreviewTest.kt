package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.screens.SettingsCategory
import com.jestk.browser.ui.screens.SettingsScreen
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The dock with each switch of PRO-447, and the Settings rows that set them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ru-w393dp-h852dp-xhdpi")
class DockOptionsPreviewTest {
    private val variants =
        listOf(
            DockOptions(),
            DockOptions(showSearchButton = false),
            DockOptions(showCloseButton = false),
            DockOptions(showAddress = true),
            DockOptions(showSearchButton = false, showCloseButton = false, showAddress = true),
        )

    private fun state(options: DockOptions): BrowserUiState {
        val url = "https://www.example.com/docs/getting-started?lang=ru"
        return BrowserUiState(
            tabs =
                listOf(
                    Tab(id = "1", url = "https://duckduckgo.com", title = "DuckDuckGo"),
                    Tab(id = "2", url = url, title = "Getting started with the documentation", isActive = true),
                    Tab(id = "3", url = "https://github.com", title = "GitHub"),
                ),
            activeTabId = "2",
            currentUrl = url,
            pageTitle = "Getting started with the documentation",
            settings = BrowserSettings(dockOptions = options),
        )
    }

    @Test
    fun renderDockVariants() {
        listOf(ThemeMode.LIGHT to 1f, ThemeMode.DARK to 1.3f).forEach { (mode, scale) ->
            renderComposePreview("dock_options_${mode.name.lowercase()}.png", width = 786, height = 1150, fontScale = scale) {
                JestkBrowserTheme(themeMode = mode) {
                    Column(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        variants.forEach { UnifiedBottomBar(uiState = state(it), onEvent = {}) }
                        // The address-bar layouts follow the same switches.
                        listOf(DockOptions(), DockOptions(showCloseButton = false, showAddress = true)).forEach {
                            AddressBar(uiState = state(it).run { copy(settings = settings.copy(dockLayout = DockLayout.ADDRESS_TOP)) }, onEvent = {})
                        }
                    }
                }
            }
        }
    }

    @Test
    fun renderSettingsRowsLargeFont() {
        renderComposePreview("dock_options_settings_ru_1_3.png", width = 786, height = 1704, fontScale = 1.3f) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    uiState = BrowserUiState(activeScreen = ScreenType.SETTINGS, isDefaultBrowser = false),
                    onEvent = {},
                    initialCategory = SettingsCategory.APPEARANCE,
                )
            }
        }
    }
}
