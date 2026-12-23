package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import com.jestk.browser.domain.model.SimpleWindow
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The bar of a window without a dock (APP-650): a plain site, a long host posing as another one, and scrolled. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SimpleWindowBarPreviewTest {

    private fun state(url: String, isFull: Boolean = true) =
        BrowserUiState(
            activeTabId = "t",
            currentUrl = url,
            simpleWindows = mapOf("t" to SimpleWindow(url)),
            isBottomBarVisible = isFull,
        )

    private fun render(name: String, mode: ThemeMode) {
        val states =
            listOf(
                state("https://gazette.com/embankment"),
                state("https://paypal.com.account-check.a-very-long-evil-site-name.net/login"),
                state("http://neverssl.com/"),
                state("https://gazette.com/embankment", isFull = false),
            )
        renderComposePreview("$name.png", width = 360, height = 260) {
            JestkBrowserTheme(themeMode = mode) {
                Surface {
                    Column(verticalArrangement = Arrangement.Top) { states.forEach { SimpleWindowLayer(it, onEvent = {}) } }
                }
            }
        }
    }

    @Test
    fun light() = render("simple_window_bar_light", ThemeMode.LIGHT)

    @Test
    fun dark() = render("simple_window_bar_dark", ThemeMode.DARK)

    @Test
    fun largeFont() {
        RuntimeEnvironment.setFontScale(1.3f)
        render("simple_window_bar_large_font", ThemeMode.LIGHT)
    }
}
