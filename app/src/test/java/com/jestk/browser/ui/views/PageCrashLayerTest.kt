package com.jestk.browser.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ReloadTab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val URL = "https://films.example.com/watch?v=1"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class PageCrashLayerTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val crashed = BrowserUiState(
        tabs = listOf(Tab(id = "a", url = URL)),
        activeTabId = "a",
        currentUrl = URL,
        activeOverlay = OverlayType.NONE,
        crashedTabIds = setOf("a"),
    )

    @Test
    fun theButtonReloadsTheTabAndNoTouchReachesThePageUnderneath() {
        val events = mutableListOf<BrowserUiEvent>()
        var pageTaps = 0
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().testTag("page").clickable { pageTaps++ })
                PageCrashLayer(crashed, onEvent = { events.add(it) })
            }
        }

        composeRule.onNodeWithTag("page").performTouchInput { click(topLeft.copy(x = 5f, y = 5f)) }
        composeRule.onNode(hasClickAction() and !hasTestTag("page")).performClick()

        assertThat(pageTaps).isEqualTo(0)
        assertThat(events).containsExactly(ReloadTab("a"))
    }

    @Test
    fun renderOverAPage() {
        render("page_crash_light.png", isDark = false)
        render("page_crash_dark.png", isDark = true)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xxhdpi")
    fun renderRussianLargeFont() {
        render("page_crash_ru_large_font_light.png", isDark = false, fontScale = 1.3f)
    }

    private fun render(fileName: String, isDark: Boolean, fontScale: Float? = null) {
        renderComposePreview(fileName, width = 1080, height = 2220, fontScale = fontScale) {
            CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                Box(Modifier.fillMaxSize().background(Color.Red)) {
                    PageCrashLayer(crashed, onEvent = {})
                }
            }
        }
    }
}
