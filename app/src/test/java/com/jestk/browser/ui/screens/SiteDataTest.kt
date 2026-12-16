package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SiteDataSize
import com.jestk.browser.domain.model.SiteDataState
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.ClearSiteData
import com.jestk.browser.ui.viewmodel.LoadSiteData
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
// Legacy graphics loses taps on the rounded last row of a grouped list.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SiteDataTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()

    private fun show(state: SiteDataState) =
        composeRule.setContent {
            JestkBrowserTheme {
                Column { SiteDataRow(Workspace.DEFAULT_WORKSPACES, state) { events += it } }
            }
        }

    @Test
    fun aWorkspaceIsChosenFromTheListAndThenWhatToClear() {
        show(
            SiteDataState(
                sizes =
                    mapOf(
                        Workspace.DEFAULT_PERSONAL_ID to SiteDataSize(2L * 1024 * 1024, 3L * 1024 * 1024),
                        Workspace.DEFAULT_WORK_ID to null,
                    ),
            ),
        )

        composeRule.onNodeWithText("Site data").performClick()
        composeRule.onNodeWithText("Data 2.0 MB · Cache 3.0 MB").assertExists()
        composeRule.onNodeWithText("Size unknown").assertExists()
        composeRule.onNodeWithText("Personal").performClick()

        composeRule.onNodeWithText("Cache").performClick()
        composeRule.onNodeWithText("Clear").assertIsNotEnabled()
        composeRule.onNodeWithText("Cookies and site data").performClick()
        composeRule.onNodeWithText("Clear").assertIsEnabled().performClick()

        assertThat(events)
            .containsExactly(LoadSiteData, ClearSiteData(Workspace.DEFAULT_PERSONAL_ID, siteData = true, cache = false))
            .inOrder()
    }

    @Test
    fun withoutProfilesThereIsOneRowForAllWorkspaces() {
        show(SiteDataState(isPerWorkspace = false, sizes = mapOf("" to SiteDataSize(0, 0))))

        composeRule.onNodeWithText("Site data").performClick()

        composeRule.onNodeWithText("All workspaces").assertExists()
        composeRule.onNodeWithText("Data 0 B · Cache 0 B").assertExists()
        composeRule.onNodeWithText("Personal").assertDoesNotExist()
    }
}
