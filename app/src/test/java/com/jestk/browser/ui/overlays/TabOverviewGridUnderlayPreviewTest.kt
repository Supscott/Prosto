package com.jestk.browser.ui.overlays

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** PRO-217: the expanded-folder underlay must wrap its member cards (rendered through the real grid). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h800dp-mdpi")
class TabOverviewGridUnderlayPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val folder = TabFolder(id = "f1", title = "Research", color = 0xFF2196F3.toInt())

    private fun tabs(): List<Tab> =
        listOf(
            Tab(id = "1", url = "https://example.com/1", title = "Tab 1", isActive = true),
            Tab(id = "2", url = "https://example.com/2", title = "Tab 2", folderId = "f1"),
            Tab(id = "3", url = "https://example.com/3", title = "Tab 3", folderId = "f1"),
            Tab(id = "4", url = "https://example.com/4", title = "Tab 4", folderId = "f1"),
            Tab(id = "5", url = "https://example.com/5", title = "Tab 5"),
        )

    private fun render(fileName: String, themeMode: ThemeMode, fontScale: Float = 1.0f) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                JestkBrowserTheme(themeMode = themeMode) {
                    TabOverviewGrid(
                        uiState = BrowserUiState(tabs = tabs(), folders = listOf(folder), activeTabId = "1"),
                        onEvent = {},
                    )
                }
            }
        }
        composeRule.onNodeWithTag("folder_header_f1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // The window is sized by the class qualifiers, so the grid is laid out once, at its real size.
        val view = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val file = File("build/$fileName")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertThat(file.length()).isGreaterThan(0L)
    }

    @Test
    fun renderTabOverviewExpandedFolderLightPreview() {
        render("tab_overview_expanded_folder_light_preview.png", ThemeMode.LIGHT)
    }

    @Test
    fun renderTabOverviewExpandedFolderDarkPreview() {
        render("tab_overview_expanded_folder_dark_preview.png", ThemeMode.DARK)
    }
}
