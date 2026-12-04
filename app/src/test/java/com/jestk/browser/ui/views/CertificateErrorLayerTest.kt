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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val BAD_URL = "https://wrong.host.badssl.com/?c=1"
private const val WIDTH_PX = 1080
private const val HEIGHT_PX = 2220

/** The screen as the main viewport hosts it (PRO-338). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class CertificateErrorLayerTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val shown = BrowserUiState(
        tabs = listOf(Tab(id = "a", url = BAD_URL)),
        activeTabId = "a",
        currentUrl = BAD_URL,
        activeOverlay = OverlayType.NONE,
        certificateErrorsByTab = mapOf("a" to CertificateError(BAD_URL, pageUnderneath = null)),
    )

    @Test
    fun goBackIsASystemBackPressAndNoTouchReachesThePageUnderneath() {
        val events = mutableListOf<BrowserUiEvent>()
        var pageTaps = 0
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().testTag("page").clickable { pageTaps++ })
                CertificateErrorLayer(shown, onEvent = { events.add(it) })
            }
        }

        composeRule.onNodeWithTag("page").performTouchInput { click(topLeft.copy(x = 5f, y = 5f)) }
        composeRule.onNode(hasClickAction() and !hasTestTag("page")).performClick()

        assertThat(pageTaps).isEqualTo(0)
        assertThat(events).containsExactly(BrowserUiEvent.HandleBackPress)
    }

    @Test
    fun renderOverAPage() {
        render("certificate_error_layer_light.png", isDark = false)
        render("certificate_error_layer_dark.png", isDark = true)
        render("certificate_error_layer_large_font_light.png", isDark = false, fontScale = 1.3f)
    }

    private fun render(fileName: String, isDark: Boolean, fontScale: Float? = null) {
        renderComposePreview(fileName, width = WIDTH_PX, height = HEIGHT_PX, fontScale = fontScale) {
            CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                Box(Modifier.fillMaxSize().background(Color.Red)) {
                    CertificateErrorLayer(shown, onEvent = {})
                }
            }
        }
    }
}
