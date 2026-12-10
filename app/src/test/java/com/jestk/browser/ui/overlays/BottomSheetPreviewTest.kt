package com.jestk.browser.ui.overlays

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** Draws the shown sheets over a page: the scrim above them stays plain. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class BottomSheetPreviewTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun feedbackSheet_light() = capture("sheet_feedback_light.png", isDark = false) { FeedbackSheet() }

    @Test
    fun feedbackSheet_dark() = capture("sheet_feedback_dark.png", isDark = true) { FeedbackSheet() }

    @Test
    @Config(fontScale = 1.3f)
    fun feedbackSheet_largeFont() = capture("sheet_feedback_large_font.png", isDark = false) { FeedbackSheet() }

    @Test
    fun folderSheet_light() = capture("sheet_folder_light.png", isDark = false) { FolderSheet() }

    @Test
    fun folderSheet_dark() = capture("sheet_folder_dark.png", isDark = true) { FolderSheet() }

    @Test
    @Config(fontScale = 1.3f)
    fun folderSheet_largeFont() = capture("sheet_folder_large_font.png", isDark = false) { FolderSheet() }

    @Test
    fun tabGridSheet_light() = capture("sheet_tab_grid_light.png", isDark = false) { TabGridSheet() }

    @Test
    @Config(fontScale = 1.3f)
    fun tabGridSheet_darkLargeFont() = capture("sheet_tab_grid_dark_large_font.png", isDark = true) { TabGridSheet() }

    @Composable
    private fun FeedbackSheet() {
        FeedbackBottomSheet(onDismiss = {}, onFeedbackSubmitted = {})
    }

    @Composable
    private fun FolderSheet() {
        FolderEditBottomSheet(onDismiss = {}, onSave = { _, _ -> }, initialTitle = "Work")
    }

    @Composable
    private fun TabGridSheet() {
        TabGridContextMenuBottomSheet(
            tab = Tab(id = "t", url = "https://example.com", title = "Example Domain", workspaceId = "w"),
            availableWorkspaces = listOf(Workspace.DEFAULT_PERSONAL),
            onMoveToWorkspace = {},
            onCloseTab = {},
            onDismiss = {},
        )
    }

    private fun capture(fileName: String, isDark: Boolean, sheet: @Composable () -> Unit) {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Box(Modifier.fillMaxSize().background(if (isDark) Color(0xFF1E293B) else Color.White))
                sheet()
            }
        }
        composeTestRule.waitForIdle()

        // A ModalBottomSheet lives in its own dialog window, drawn here over the page.
        val page = composeTestRule.activity.window.decorView
        val dialog = checkNotNull(ShadowDialog.getLatestDialog().window).decorView
        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        page.draw(canvas)
        dialog.draw(canvas)

        val outputFile = File("build/reports/previews/$fileName")
        outputFile.parentFile?.mkdirs()
        outputFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // The top strip of the screen is above every sheet: it must be one plain dim colour.
        val strip = IntArray(bitmap.width * SCRIM_STRIP_PX)
        bitmap.getPixels(strip, 0, bitmap.width, 0, 0, bitmap.width, SCRIM_STRIP_PX)
        assertThat(strip.distinct()).hasSize(1)
    }

    private companion object {
        const val SCRIM_STRIP_PX = 120
    }
}
