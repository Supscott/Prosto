package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.DockTheme
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The address bar over the circle-only dock, regular and incognito (PRO-440). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h700dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddressBarPreviewTest {
    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private fun state(incognito: Boolean) =
        BrowserUiState(
            tabs = listOf("example.com", "github.com", "wikipedia.org", "habr.com").mapIndexed { i, host ->
                Tab(id = "t$i", title = host, url = "https://$host", isIncognito = incognito && i < 2)
            },
            activeTabId = "t1",
            currentUrl = "https://github.com/prosto/browser",
            pageTitle = "A rather long page title that does not fit in one line of the bar",
            settings = BrowserSettings(dockLayout = DockLayout.ADDRESS_TOP),
        )

    private fun render(fileName: String, theme: ThemeMode, fontScale: Float = 1f) {
        renderComposePreview(fileName, width = 1179, height = 1100, fontScale = fontScale) {
            CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                JestkBrowserTheme(themeMode = theme) {
                    Column(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(false, true).forEach { incognito ->
                            DockTheme(isIncognito = incognito) {
                                AddressBar(uiState = state(incognito), onEvent = {})
                                UnifiedBottomBar(uiState = state(incognito), onEvent = {})
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun light() = render("address_bar_light.png", ThemeMode.LIGHT)

    @Test
    fun darkLargeFont() = render("address_bar_dark_font13.png", ThemeMode.DARK, fontScale = 1.3f)
}
