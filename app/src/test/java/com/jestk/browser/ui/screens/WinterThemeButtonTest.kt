package com.jestk.browser.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.festive.FestiveState
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h900dp-xhdpi")
class WinterThemeButtonTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<BrowserUiEvent>()

    private fun show(inSeason: Boolean, enabled: Boolean, category: SettingsCategory? = null) {
        composeRule.setContent {
            JestkBrowserTheme {
                CompositionLocalProvider(LocalFestiveState provides FestiveState(inSeason, enabled)) {
                    SettingsScreen(uiState = BrowserUiState(), onEvent = { events += it }, initialCategory = category)
                }
            }
        }
    }

    @Test
    fun inSeason_themeOff_offersTheThemeAtTheTopOfSettings() {
        show(inSeason = true, enabled = false)
        composeRule.capturePreview("winter_button_off.png")

        composeRule.onNodeWithText("Try winter theme").performClick()

        assertThat(events).contains(SetFestiveThemeEnabled(true))
    }

    @Test
    fun inSeason_themeOn_offersToTurnItOff() {
        show(inSeason = true, enabled = true)
        composeRule.capturePreview("winter_button_on.png")

        composeRule.onNodeWithText("Turn off winter theme").performClick()

        assertThat(events).contains(SetFestiveThemeEnabled(false))
    }

    @Test
    fun inSeason_appearanceHasNoThemesGroup() {
        show(inSeason = true, enabled = false, category = SettingsCategory.APPEARANCE)

        composeRule.onNodeWithTag("winter_theme_button").assertDoesNotExist()
    }

    @Test
    fun afterTheSeason_theRootHasNoButton() {
        show(inSeason = false, enabled = true)

        composeRule.onNodeWithTag("winter_theme_button").assertDoesNotExist()
    }

    @Test
    fun afterTheSeason_theButtonLivesUnderAppearanceTheme() {
        show(inSeason = false, enabled = false, category = SettingsCategory.APPEARANCE)
        composeRule.capturePreview("winter_button_appearance.png")

        composeRule.onNodeWithTag("winter_theme_button").assertExists()
    }
}
