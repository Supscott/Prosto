package com.jestk.browser.ui.overlays

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.DarkSurfaceVariant
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** PRO-444: the workspace sheet with its JavaScript and desktop User-Agent switches. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class WorkspaceEditSheetPreviewTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var saved: WebPrefs? = null

    @Test
    fun editSheet_light() {
        show(isDark = false, workspace = Workspace.DEFAULT_PERSONAL)
        capture("workspace_sheet_edit_light.png")
    }

    @Test
    fun editSheet_dark() {
        show(isDark = true, workspace = Workspace.DEFAULT_PERSONAL.copy(webPrefs = WebPrefs(javaScript = false, desktopUa = true)))
        capture("workspace_sheet_edit_dark.png")
    }

    @Test
    @Config(qualifiers = "ru-w411dp-h891dp-xhdpi", fontScale = 1.3f)
    fun editSheet_largeFontRussian() {
        show(isDark = false, workspace = Workspace.DEFAULT_PERSONAL)
        capture("workspace_sheet_edit_ru_large_font.png")
    }

    @Test
    fun createSheet_light() {
        show(isDark = false, workspace = null)
        capture("workspace_sheet_create_light.png")
    }

    @Test
    fun switches_showTheDefaultsAndAreSaved() {
        show(isDark = false, workspace = Workspace.DEFAULT_PERSONAL)
        composeTestRule.onNodeWithTag("workspace_javascript_switch").assertIsDisplayed().assertIsOn().performClick()
        composeTestRule.onNodeWithTag("workspace_desktop_ua_switch").assertIsDisplayed().assertIsOff().performClick()

        composeTestRule.onNodeWithTag("workspace_save_button").performScrollTo().performClick()

        assertThat(saved).isEqualTo(WebPrefs(javaScript = false, desktopUa = true))
    }

    private fun show(isDark: Boolean, workspace: Workspace?) {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Box(Modifier.fillMaxSize().background(if (isDark) DarkSurfaceVariant else Color.White))
                WorkspaceEditBottomSheet(
                    isDark = isDark,
                    workspace = workspace,
                    isLastWorkspace = false,
                    onDismiss = {},
                    onSave = { _, _, webPrefs -> saved = webPrefs },
                    onDelete = {},
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    /** A ModalBottomSheet lives in its own dialog window, drawn here over the page. */
    private fun capture(fileName: String) {
        val page = composeTestRule.activity.window.decorView
        val dialog = checkNotNull(ShadowDialog.getLatestDialog().window).decorView
        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        page.draw(canvas)
        dialog.draw(canvas)

        val outputFile = File("build/reports/previews/$fileName")
        outputFile.parentFile?.mkdirs()
        outputFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
