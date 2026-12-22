package com.jestk.browser.ui.app

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The strip's colour changes without composing its reader, but the icons on it must still follow. */
@RunWith(RobolectricTestRunner::class)
class SystemBarIconsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun page(topColor: Int) = BrowserUiState(
        tabs = listOf(Tab(id = "a", url = "https://a.test/", title = "A", themeColor = topColor)),
        activeTabId = "a",
        currentUrl = "https://a.test/",
    )

    private fun areStatusIconsDark(): Boolean = composeRule.runOnIdle {
        val window = composeRule.activity.window
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
    }

    @Test
    fun theIconsFollowTheColourOfThePageWhenItsFadeEnds() {
        var uiState by mutableStateOf(page(Color.BLACK))
        composeRule.setContent { JestkBrowserTheme(ThemeMode.LIGHT) { rememberSystemBarsEffects(uiState, isDark = false) } }
        assertThat(areStatusIconsDark()).isFalse()

        composeRule.runOnIdle { uiState = page(Color.WHITE) }
        assertThat(areStatusIconsDark()).isTrue()

        composeRule.runOnIdle { uiState = page(Color.BLACK) }
        assertThat(areStatusIconsDark()).isFalse()
    }

    @Test
    fun overADarkPhotoInTheLightThemeOnlyTheStatusIconsTurnLight() {
        val home =
            BrowserUiState(
                workspaces = listOf(Workspace(id = "p", name = "Personal", color = 0xFF6750A4.toInt(), position = 0, wallpapers = listOf("a.dark.webp"))),
                activeWorkspaceId = "p",
                tabs = listOf(Tab(id = "h", url = "", title = "")),
                activeTabId = "h",
                homeWallpapers = mapOf("h" to "a.dark.webp"),
            )
        composeRule.setContent { JestkBrowserTheme(ThemeMode.LIGHT) { rememberSystemBarsEffects(home, isDark = false) } }

        assertThat(areStatusIconsDark()).isFalse()
        val areNavigationIconsDark =
            composeRule.runOnIdle {
                val window = composeRule.activity.window
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars
            }
        assertThat(areNavigationIconsDark).isTrue()
    }
}
