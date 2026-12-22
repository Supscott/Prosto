package com.jestk.browser.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetHintSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Hints screen of Settings: one row per switch (PRO-494). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsHintsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var hints by mutableStateOf(HintSettings())

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    private fun show(category: SettingsCategory? = SettingsCategory.HINTS) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    uiState = BrowserUiState(settings = BrowserSettings(hints = hints)),
                    onEvent = { if (it is SetHintSettings) hints = it.hints },
                    initialCategory = category,
                )
            }
        }
    }

    private fun row(title: Int) = composeRule.onNodeWithText(string(title)).performScrollTo()

    private val switches = mapOf(
        R.string.hint_dock_swipe_title to Hint.DOCK_SWIPE,
        R.string.hint_tab_group_title to Hint.TAB_GROUP,
        R.string.hint_tutorial_card_title to Hint.TUTORIAL_CARD,
        R.string.hint_update_card_title to Hint.UPDATE_CARD,
        R.string.hint_feedback_card_title to Hint.FEEDBACK_CARD,
        R.string.hint_open_in_app_question_title to Hint.OPEN_IN_APP_QUESTION,
        R.string.hint_fullscreen_exit_title to Hint.FULLSCREEN_EXIT,
    )

    @Test
    fun eachRowTurnsItsOwnHintOffAndOn() {
        show()

        switches.forEach { (title, hint) ->
            row(title).assertIsOn().performClick()
            composeRule.waitForIdle()
            assertThat(hints).isEqualTo(HintSettings(off = setOf(hint)))

            row(title).assertIsOff().performClick()
            composeRule.waitForIdle()
            assertThat(hints).isEqualTo(HintSettings())
        }
    }

    @Test
    fun masterOff_keepsTheSeparateValuesAndLocksThem() {
        hints = HintSettings(off = setOf(Hint.TAB_GROUP))
        show()

        row(R.string.hints_master_title).assertIsOn().performClick()
        composeRule.waitForIdle()

        assertThat(hints).isEqualTo(HintSettings(isEnabled = false, off = setOf(Hint.TAB_GROUP)))
        row(R.string.hint_tab_group_title).assertIsOff().assertIsNotEnabled()
        row(R.string.hint_dock_swipe_title).assertIsOn().assertIsNotEnabled()

        row(R.string.hints_master_title).performClick()
        composeRule.waitForIdle()

        row(R.string.hint_tab_group_title).assertIsOff().assertIsEnabled()
    }

    @Test
    fun bannerRow_opensTheExistingSwitchAndBackReturns() {
        show()

        row(R.string.hint_open_in_app_title).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.open_in_apps_setting_title)).assertIsOn()

        composeRule.onNodeWithContentDescription(string(R.string.action_back)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.hints_master_title)).assertExists()
    }

    private fun render(suffix: String, fontScale: Float, state: HintSettings, height: Int = 1560) {
        ThemeMode.entries.filter { it != ThemeMode.SYSTEM }.forEach { mode ->
            val name = "settings_hints_${suffix}_${mode.name.lowercase()}.png"
            renderComposePreview(name, width = 720, height = height, fontScale = fontScale) {
                JestkBrowserTheme(themeMode = mode) {
                    SettingsScreen(
                        uiState = BrowserUiState(settings = BrowserSettings(themeMode = mode, hints = state)),
                        onEvent = {},
                        initialCategory = SettingsCategory.HINTS,
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "xhdpi")
    fun renderEnglish() {
        render("en", 1f, HintSettings(off = setOf(Hint.FEEDBACK_CARD)))
        render("en_master_off", 1f, HintSettings(isEnabled = false, off = setOf(Hint.FEEDBACK_CARD)))
    }

    @Test
    @Config(qualifiers = "ru-xhdpi")
    fun renderRussianLargeFont() {
        // Taller than the screen, to see every row.
        render("ru_1_3", 1.3f, HintSettings(), height = 2500)
    }
}
