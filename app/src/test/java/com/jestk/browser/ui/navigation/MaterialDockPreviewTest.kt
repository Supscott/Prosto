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
import com.jestk.browser.testing.capturePreview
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

/** The Material 3 dock and dock menu (PRO-442): strip with hidden tabs on both sides, a folder, the menu. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h700dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaterialDockPreviewTest {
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

    @Test
    fun light() = render("m3_dock_light.png")

    @Test
    fun dark() = render("m3_dock_dark.png", isDark = true)

    @Test
    fun narrowLargeFont() = render("m3_dock_narrow_font13.png", fontScale = 1.3f, width = 360.dp)

    @Test
    fun incognito() =
        render(
            "m3_dock_incognito.png",
            isIncognito = true,
            state = BrowserUiState(tabs = tabs().map { it.copy(isIncognito = it.id == "t3" || it.id == "t4") }, activeTabId = "t3"),
        )

    @Test
    fun folder() = render("m3_dock_folder.png", state = folderState())

    @Test
    fun menuLight() = render("m3_dock_menu_light.png", height = 420.dp, state = menuState())

    @Test
    fun menuDarkLargeFont() =
        render("m3_dock_menu_dark_font13.png", isDark = true, fontScale = 1.3f, height = 460.dp, state = menuState())
}
