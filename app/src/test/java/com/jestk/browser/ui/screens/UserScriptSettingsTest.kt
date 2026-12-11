package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetUserScriptEnabled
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
class UserScriptSettingsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private val saved = mutableListOf<Pair<String, Set<String>?>>()
    private val script =
        UserScript(id = "a", code = "// ==UserScript==\n// @name Wide\n// @match https://a.com/*\n// ==/UserScript==\n")

    @Test
    fun theListNamesEachScriptAndItsSwitchSendsTheChange() {
        composeRule.setContent {
            JestkBrowserTheme {
                Column {
                    SettingsUserScriptsSection(BrowserUiState(userScripts = listOf(script)), { events += it }, isSupported = true)
                }
            }
        }

        composeRule.onNodeWithText("Wide").assertExists()
        composeRule.onNodeWithText("https://a.com/*").assertExists()
        composeRule.onNodeWithContentDescription("Wide").performClick()

        assertThat(events).containsExactly(SetUserScriptEnabled("a", false))
    }

    @Test
    fun aNewScriptCanBeSavedOnceItHasCodeAndLimitedToOneWorkspace() {
        composeRule.setContent {
            JestkBrowserTheme {
                UserScriptEditor(
                    script = null,
                    workspaces = Workspace.DEFAULT_WORKSPACES,
                    onSave = { code, ids -> saved += code to ids },
                    onDelete = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithTag("user_script_code").performTextInput("alert(1)")
        composeRule.onNodeWithText("All workspaces").performScrollTo().performClick()
        composeRule.onNodeWithText("Work").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").assertIsEnabled().performClick()

        assertThat(saved).containsExactly("alert(1)" to setOf(Workspace.DEFAULT_PERSONAL_ID))
    }

    @Test
    fun aLimitToADeletedWorkspaceCanBeLiftedWhenOneWorkspaceIsLeft() {
        composeRule.setContent {
            JestkBrowserTheme {
                UserScriptEditor(
                    script = script.copy(workspaceIds = setOf("deleted")),
                    workspaces = Workspace.DEFAULT_WORKSPACES.take(1),
                    onSave = { code, ids -> saved += code to ids },
                    onDelete = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("All workspaces").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performClick()

        assertThat(saved).containsExactly(script.code to null)
    }

    @Test
    fun theEditorScrollsToTheCursorOfALongPaste() {
        composeRule.setContent {
            JestkBrowserTheme {
                UserScriptEditor(script = null, workspaces = emptyList(), onSave = { _, _ -> }, onDelete = {}, onDismiss = {})
            }
        }

        composeRule.onNodeWithTag("user_script_code").performTextInput("a();\n".repeat(200))
        composeRule.waitForIdle()

        val scroll = composeRule.onNodeWithTag("user_script_scroll").fetchSemanticsNode()
        assertThat(scroll.config[SemanticsProperties.VerticalScrollAxisRange].value()).isGreaterThan(0f)
    }
}
