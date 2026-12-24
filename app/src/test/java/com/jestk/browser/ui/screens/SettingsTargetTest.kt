package com.jestk.browser.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Settings opened from a feature tip shows the control the tip is about. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp")
class SettingsTargetTest {
    @get:Rule
    val rule = createComposeRule()

    private fun open(target: SettingsTarget) = rule.setContent {
        JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { SettingsScreen(uiState = BrowserUiState(), onEvent = {}, initialTarget = target) }
    }

    private fun assertShown(id: Int) {
        rule.waitForIdle()
        rule.onNodeWithText(RuntimeEnvironment.getApplication().getString(id)).assertIsDisplayed()
    }

    @Test
    fun theDockLayoutIsScrolledIntoView() {
        open(SettingsTarget.DOCK)

        assertShown(R.string.dock_layout_title)
    }

    @Test
    fun thePreviewsSwitchIsScrolledIntoView() {
        open(SettingsTarget.TAB_PREVIEWS)

        assertShown(R.string.dock_previews_title)
    }
}
