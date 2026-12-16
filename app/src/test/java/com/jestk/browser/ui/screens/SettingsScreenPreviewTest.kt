package com.jestk.browser.ui.screens

import androidx.compose.ui.test.onNodeWithTag
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.domain.model.TabFolder
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.ui.viewmodel.SetPageTextZoom
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenPreviewTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun state() = BrowserUiState(activeScreen = ScreenType.SETTINGS, isDefaultBrowser = false)

    private fun show(
        category: SettingsCategory?,
        onEvent: (BrowserUiEvent) -> Unit = {},
    ) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(uiState = state(), onEvent = onEvent, initialCategory = category)
            }
        }
    }

    @Test
    fun settingsRoot_listsAllCategories() {
        show(null)

        composeRule.onNodeWithText("Appearance").assertExists()
        composeRule.onNodeWithText("Browsing").assertExists()
        composeRule.onNodeWithText("Search").assertExists()
        composeRule.onNodeWithText("Protection").assertExists()
        composeRule.onNodeWithText("Advanced").assertExists()
        composeRule.onNodeWithText("About Prosto").assertExists()
        composeRule.onNodeWithText("Ad blocking, cookies, tracking").assertExists()
    }

    @Test
    fun settingsRoot_opensCategoryOnClick() {
        show(null)

        composeRule.onNodeWithText("Browsing").performScrollTo().performClick()
        composeRule.onNodeWithText("Vibration").assertExists()
        composeRule.onNodeWithText("Save to").assertExists()
    }

    @Test
    fun settingsRoot_quickTilesEmitToggleEvents() {
        val events = mutableListOf<BrowserUiEvent>()
        show(null) { events += it }

        composeRule.onNodeWithText("Ad Blocker").performClick()
        composeRule.onNodeWithText("Theme").performClick()
        composeRule.onNodeWithText("Clean YouTube Player").performClick()

        assertThat(events).contains(BrowserUiEvent.SetAdBlockerEnabled(!state().settings.isAdBlockerEnabled))
        assertThat(events).contains(BrowserUiEvent.SetThemeMode(state().settings.themeMode.next()))
        assertThat(events).contains(BrowserUiEvent.SetCleanYouTubePlayerEnabled(!state().settings.isCleanYouTubePlayerEnabled))
    }

    @Test
    fun settingsRoot_feedbackButtonOpensFeedbackSheet() {
        var capturedEvent: BrowserUiEvent? = null
        show(null) { capturedEvent = it }

        composeRule.onNodeWithText("Send feedback").performScrollTo().performClick()
        assertThat(capturedEvent).isEqualTo(BrowserUiEvent.OpenFeedbackSheet)
    }

    @Test
    fun settingsRoot_showsAppVersionUnderFeedbackButton() {
        show(null) {}

        composeRule.onNodeWithText("Version ", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsRoot_backDismissesOverlay() {
        var capturedEvent: BrowserUiEvent? = null
        show(null) { capturedEvent = it }

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertThat(capturedEvent).isEqualTo(BrowserUiEvent.DismissOverlay)
    }

    @Test
    fun settingsCategory_backReturnsToRoot() {
        var capturedEvent: BrowserUiEvent? = null
        show(SettingsCategory.APPEARANCE) { capturedEvent = it }

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Ad blocking, cookies, tracking").assertExists()
        assertThat(capturedEvent).isNull()
    }

    @Test
    fun browsingCategory_showsVibrationToggle() {
        show(SettingsCategory.BROWSING)

        composeRule.onNodeWithText("Vibration").assertExists()
    }

    @Test
    fun appearanceCategory_showsGrayTabsToggle() {
        show(SettingsCategory.APPEARANCE)

        composeRule.onNodeWithText("Gray unloaded tabs").assertExists()
        composeRule.onNodeWithText("Show inactive tabs not loaded in RAM in gray").assertExists()
    }

    @Test
    fun appearanceCategory_colorSwatchRecolorsActiveWorkspace() {
        var capturedEvent: BrowserUiEvent? = null
        show(SettingsCategory.APPEARANCE) { capturedEvent = it }
        val color = TabFolder.PALETTE.last()

        composeRule.onNodeWithTag("settings_workspace_color_$color").performScrollTo().performClick()

        assertThat(capturedEvent).isEqualTo(BrowserUiEvent.UpdateWorkspace(Workspace.DEFAULT_PERSONAL.copy(color = color)))
    }

    @Test
    fun protectionCategory_showsTrackingAndAutoConsentToggles() {
        show(SettingsCategory.PROTECTION)

        composeRule.onNodeWithText("Tracking Protection").assertExists()
        composeRule.onNodeWithText("Auto-dismiss cookie banners").assertExists()
        composeRule.onNodeWithText("Automatically reject tracking cookies and dismiss consent popups").assertExists()
    }

    @Test
    fun aboutCategory_showsFeedbackOptionAndTriggersEvent() {
        var capturedEvent: BrowserUiEvent? = null
        show(SettingsCategory.ABOUT) { capturedEvent = it }

        composeRule.onNodeWithText("Message, Discord, Telegram and GitHub").assertExists()
        composeRule.onNodeWithText("Feedback & Community").performScrollTo().performClick()
        assertThat(capturedEvent).isEqualTo(BrowserUiEvent.OpenFeedbackSheet)
    }

    @Test
    fun renderSettingsScreenLightPreview() = render("settings_screen_light_preview", ThemeMode.LIGHT, null, false)

    @Test
    fun renderSettingsScreenDarkPreview() = render("settings_screen_dark_preview", ThemeMode.DARK, null, true)

    @Test
    fun renderSettingsAppearanceLightPreview() = render("settings_appearance_light_preview", ThemeMode.LIGHT, SettingsCategory.APPEARANCE, false)

    @Test
    fun renderSettingsAppearanceDarkPreview() = render("settings_appearance_dark_preview", ThemeMode.DARK, SettingsCategory.APPEARANCE, true)

    @Test
    fun renderSettingsSearchLightPreview() = render("settings_search_light_preview", ThemeMode.LIGHT, SettingsCategory.SEARCH, false)

    @Test
    fun renderSettingsSearchDarkPreview() = render("settings_search_dark_preview", ThemeMode.DARK, SettingsCategory.SEARCH, true)

    @Test
    fun renderSettingsProtectionLightPreview() =
        render("settings_protection_light_preview", ThemeMode.LIGHT, SettingsCategory.PROTECTION, false)

    @Test
    fun renderSettingsProtectionDarkPreview() =
        render("settings_protection_dark_preview", ThemeMode.DARK, SettingsCategory.PROTECTION, true)

    @Test
    fun renderSettingsAboutLightPreview() = render("settings_about_light_preview", ThemeMode.LIGHT, SettingsCategory.ABOUT, false)

    @Test
    fun renderSettingsAboutDarkPreview() = render("settings_about_dark_preview", ThemeMode.DARK, SettingsCategory.ABOUT, true)

    private fun render(
        name: String,
        mode: ThemeMode,
        category: SettingsCategory?,
        isDefaultBrowser: Boolean,
    ) {
        val uiState = BrowserUiState(activeScreen = ScreenType.SETTINGS, isDefaultBrowser = isDefaultBrowser)

        renderComposePreview("$name.png", width = 440, height = 956) {
            JestkBrowserTheme(themeMode = mode) {
                SettingsScreen(uiState = uiState, onEvent = {}, initialCategory = category)
            }
        }
    }

    @Test
    fun appearance_textSizeSliderSendsTheValueItIsReleasedAt() {
        val events = mutableListOf<BrowserUiEvent>()
        show(SettingsCategory.APPEARANCE) { events += it }

        composeRule.onNodeWithText("100%").performScrollTo()
        composeRule.onNodeWithContentDescription("Text size").performSemanticsAction(SemanticsActions.SetProgress) { it(150f) }

        composeRule.onNodeWithText("150%").assertExists()
        assertThat(events).containsExactly(SetPageTextZoom(150))
    }

    @Test
    @Config(sdk = [35], qualifiers = "ru-w393dp-h852dp-xhdpi")
    fun appearance_textSizePreviews() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            renderComposePreview("settings_text_size_${mode.name.lowercase()}.png", width = 786, height = 1704, fontScale = 1.3f) {
                JestkBrowserTheme(themeMode = mode) {
                    SettingsScreen(
                        uiState = state().copy(settings = BrowserSettings(pageTextZoom = 130)),
                        onEvent = {},
                        initialCategory = SettingsCategory.APPEARANCE,
                    )
                }
            }
        }
    }

}
