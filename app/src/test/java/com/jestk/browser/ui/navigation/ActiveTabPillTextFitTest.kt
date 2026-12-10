package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertWithMessage
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * PRO-272: an uncapped, settled pill is as wide as its text, so "Home" never fades.
 * The dock is 412 dp wide: on a narrower one the 45% cap clips "Home" at a large font, and it fades.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h470dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActiveTabPillTextFitTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun homeFitsLight() = assertHomeFits(isDark = false, fontScale = 1f, "dock_home_active_light.png")

    @Test
    fun homeFitsDark() = assertHomeFits(isDark = true, fontScale = 1f, "dock_home_active_dark.png")

    @Test
    fun homeFitsLightLargeFont() = assertHomeFits(isDark = false, fontScale = 1.3f, "dock_home_active_light_font13.png")

    @Test
    fun homeFitsDarkLargeFont() = assertHomeFits(isDark = true, fontScale = 1.3f, "dock_home_active_dark_font13.png")

    private fun assertHomeFits(isDark: Boolean, fontScale: Float, fileName: String) {
        val tabs =
            listOf(
                Tab(id = "home", title = "Home", url = "about:blank", isActive = true),
                Tab(id = "t2", title = "GitHub", url = "https://github.com"),
            )
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                        Box(
                            Modifier.width(412.dp).height(90.dp).background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            UnifiedBottomBar(uiState = BrowserUiState(tabs = tabs, activeTabId = "home"), onEvent = {})
                        }
                    }
                }
            }
        }
        val density = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (412 * density).toInt(), cropHeightPx = (90 * density).toInt())

        val layouts = mutableListOf<TextLayoutResult>()
        composeRule
            .onNodeWithText("Home", useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(layouts)
        val layout = layouts.single()
        assertWithMessage("intrinsic=${layout.multiParagraph.maxIntrinsicWidth} layout=${layout.size.width} density=$density")
            .that(layout.multiParagraph.maxIntrinsicWidth - layout.size.width)
            .isAtMost(density)
    }
}
