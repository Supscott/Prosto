package com.jestk.browser.ui.views

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenWorkspaceTitleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dispatchedEvents = mutableListOf<BrowserUiEvent>()

    @Test
    fun homeScreen_displaysActiveWorkspaceName_whenActiveWorkspacePresent() {
        val testWorkspace = Workspace(
            id = "w_custom",
            name = "Design Studio",
            color = 0xFF9C27B0.toInt(),
            position = 0,
        )
        val state = BrowserUiState(
            workspaces = listOf(testWorkspace),
            activeWorkspaceId = "w_custom",
        )

        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state,
                    onEvent = { dispatchedEvents.add(it) },
                )
            }
        }

        composeRule.onNodeWithText("Design Studio").assertExists()
        composeRule.onNodeWithText("Where to next?").assertDoesNotExist()
    }

    @Test
    fun homeScreen_clickingWorkspaceTitle_dispatchesOpenWorkspacesOverview() {
        val testWorkspace = Workspace(
            id = "w_personal",
            name = "Personal",
            color = 0xFF2196F3.toInt(),
            position = 0,
        )
        val state = BrowserUiState(
            workspaces = listOf(testWorkspace),
            activeWorkspaceId = "w_personal",
        )

        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state,
                    onEvent = { dispatchedEvents.add(it) },
                )
            }
        }

        composeRule.onNodeWithTag("workspace_title").performClick()
        assertThat(dispatchedEvents).contains(BrowserUiEvent.OpenWorkspacesOverview)
    }

    @Test
    fun homeScreen_displaysHomeGreeting_whenActiveWorkspaceIsNull() {
        val state = BrowserUiState(
            workspaces = emptyList(),
            activeWorkspaceId = "",
        )

        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state,
                    onEvent = { dispatchedEvents.add(it) },
                )
            }
        }

        composeRule.onNodeWithText("Where to next?").assertExists()
    }

    @Test
    fun renderHomeScreen_withWorkspaceTheming_previews() {
        val workspace = Workspace(
            id = "work",
            name = "Work Context",
            color = 0xFFF59E0B.toInt(), // Amber
            position = 1,
        )
        val state = BrowserUiState(
            workspaces = listOf(workspace),
            activeWorkspaceId = "work",
        )

        val outputFile = renderComposePreview("home_screen_workspace_theming_preview.png", width = 440, height = 956) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state,
                    onEvent = {}
                )
            }
        }

        assertThat(outputFile.exists()).isTrue()
        assertThat(outputFile.length()).isGreaterThan(0L)
    }
}
