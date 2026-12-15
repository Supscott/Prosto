package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.ReducedMotion
import com.jestk.browser.testing.capturePreview
import org.robolectric.RuntimeEnvironment
import com.jestk.browser.ui.theme.DockTheme
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The audio badge on hidden tabs that keep playing (PRO-524): normal and incognito circles, light, dark, large font. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h700dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabAudioBadgePreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private val titles = listOf("example.com", "github.com", "wikipedia.org", "habr.com", "youtube.com", "kernel.org", "mozilla.org")

    private fun tabs(folderId: String? = null) =
        titles.mapIndexed { i, title ->
            Tab(id = "t$i", title = title, url = "https://$title", folderId = folderId.takeIf { i == 3 || i == 4 })
        }

    private fun render(
        fileName: String,
        isDark: Boolean = false,
        fontScale: Float = 1f,
        width: Dp = 393.dp,
        height: Dp = 96.dp,
        isIncognito: Boolean = false,
        state: BrowserUiState = BrowserUiState(tabs = tabs(), activeTabId = "t3"),
    ) {
        ReducedMotion.disableAnimations(RuntimeEnvironment.getApplication())
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale),
                LocalVibrationFeedback provides vibration,
            ) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    val page = MaterialTheme.colorScheme.surface
                    DockTheme(isIncognito = isIncognito) {
                        Box(
                            Modifier.width(width).height(height).background(page),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            UnifiedBottomBar(uiState = state, onEvent = {}, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        val px = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (width.value * px).toInt(), cropHeightPx = (height.value * px).toInt())
    }

    private fun menuState() =
        BrowserUiState(tabs = tabs(), activeTabId = "t2", isMenuExpanded = true, activeOverlay = OverlayType.TAB_GRID)

    private fun folderState() =
        BrowserUiState(
            tabs = tabs(folderId = "f"),
            activeTabId = "t3",
            folders = listOf(TabFolder(id = "f", title = "Work", color = 0xFF10B981.toInt())),
        )

    private fun playing(incognito: Boolean = false) =
        BrowserUiState(
            tabs = tabs().map { it.copy(isIncognito = incognito && it.id == "t1") },
            activeTabId = "t3",
            playingTabIds = setOf("t1", "t2", "t4"),
        )

    @Test
    fun light() = render("audio_badge_light.png", state = playing())

    @Test
    fun dark() = render("audio_badge_dark.png", isDark = true, state = playing())

    @Test
    fun largeFontNarrow() = render("audio_badge_font13.png", fontScale = 1.3f, width = 360.dp, state = playing())

    @Test
    fun incognitoTab() = render("audio_badge_incognito.png", state = playing(incognito = true))
}
