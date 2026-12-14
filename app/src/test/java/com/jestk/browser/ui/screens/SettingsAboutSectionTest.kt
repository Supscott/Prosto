package com.jestk.browser.ui.screens

import android.app.Application
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsAboutSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Google Play requires the policy to be reachable from inside the app. */
    @Test
    fun thePrivacyPolicyRowOpensThePolicyPage() {
        composeRule.setContent {
            JestkBrowserTheme {
                Column {
                    SettingsAboutSection(
                        uiState = BrowserUiState(),
                        onEvent = {},
                        context = LocalContext.current,
                        appVersion = "1.0",
                    )
                }
            }
        }

        composeRule.onNodeWithText("Privacy policy").performClick()
        composeRule.waitForIdle()

        val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertThat(started.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(started.dataString).isEqualTo("https://prostobrowser.com/privacy")
    }
}
