package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** PRO-347: the pill under the certificate error screen, and the fill before the first response. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h470dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActiveTabPillLoadStatesPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun certificateLight() = certificate(isDark = false, fontScale = 1f, "dock_pill_certificate_light.png")

    @Test
    fun certificateDark() = certificate(isDark = true, fontScale = 1f, "dock_pill_certificate_dark.png")

    @Test
    fun certificateLightLargeFont() = certificate(isDark = false, fontScale = 1.3f, "dock_pill_certificate_light_font13.png")

    @Test
    @Config(qualifiers = "ru-rRU-w412dp-h470dp-xxhdpi")
    fun certificateRussianDarkLargeFont() = certificate(
        isDark = true,
        fontScale = 1.3f,
        "dock_pill_certificate_ru_dark_font13.png",
        heading = "Соединение не защищено",
    )

    @Test
    fun runningFillMovesLight() = runningFill(isDark = false, "light")

    @Test
    fun runningFillMovesDark() = runningFill(isDark = true, "dark")

    @Test
    fun runningFillMovesLightLargeFont() = runningFill(isDark = false, "light_font13", fontScale = 1.3f)

    private fun certificate(isDark: Boolean, fontScale: Float, fileName: String, heading: String = "Connection is not secure") {
        val bad = "https://wrong.host.badssl.com/"
        val state = state(bad).copy(certificateErrorsByTab = mapOf("a" to CertificateError(bad, pageUnderneath = null)))
        setDock(isDark, fontScale) { state }

        capture(fileName)

        composeRule.onNodeWithText(heading, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("wrong.host.badssl.com", useUnmergedTree = true).assertExists()
    }

    private fun runningFill(isDark: Boolean, theme: String, fontScale: Float = 1f) {
        // The titles are still the typed addresses: the pill and the dock show their hosts.
        val typed = state("https://wrong.host.badssl.com/")
        val waiting = typed.copy(
            tabs = typed.tabs + Tab(id = "c", title = "https://www.example.com", url = "https://www.example.com"),
            isLoading = true,
            loadingProgress = 0.1f,
            awaitingResponseTabIds = setOf("a"),
        )
        var state by mutableStateOf(waiting)
        composeRule.mainClock.autoAdvance = false
        setDock(isDark, fontScale) { state }

        composeRule.mainClock.advanceTimeBy(200)
        val early = capture("dock_pill_running_${theme}_1.png")
        // The title and the domain line.
        composeRule.onAllNodesWithText("wrong.host.badssl.com", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithText("W", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("E", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("example.com", useUnmergedTree = true).assertExists()
        composeRule.mainClock.advanceTimeBy(500)
        val later = capture("dock_pill_running_${theme}_2.png")
        assertThat(pixels(later)).isNotEqualTo(pixels(early))

        // The page starts: the segment travels to the percentage fill from where it is.
        state = waiting.copy(loadingProgress = 0.6f, awaitingResponseTabIds = emptySet())
        composeRule.mainClock.advanceTimeBy(100)
        capture("dock_pill_running_${theme}_3_handover.png")
        composeRule.mainClock.advanceTimeBy(1_000)
        val settled = capture("dock_pill_running_${theme}_4_percent.png")
        composeRule.mainClock.advanceTimeBy(500)
        assertThat(pixels(capture("dock_pill_running_${theme}_4_percent.png"))).isEqualTo(pixels(settled))
    }

    private fun state(url: String) = BrowserUiState(
        tabs = listOf(
            Tab(id = "a", title = url, url = url, isActive = true),
            Tab(id = "b", title = "GitHub", url = "https://github.com"),
        ),
        activeTabId = "a",
        currentUrl = url,
        pageTitle = url,
    )

    private fun setDock(isDark: Boolean, fontScale: Float, state: () -> BrowserUiState) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
                        Box(
                            Modifier.width(412.dp).height(90.dp).background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            UnifiedBottomBar(uiState = state(), onEvent = {})
                        }
                    }
                }
            }
        }
    }

    private fun capture(fileName: String): File {
        val density = composeRule.activity.resources.displayMetrics.density
        return composeRule.capturePreview(fileName, cropWidthPx = (412 * density).toInt(), cropHeightPx = (90 * density).toInt())
    }

    private fun pixels(file: File): List<Int> {
        val bitmap = BitmapFactory.decodeFile(file.path)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.toList()
    }
}
