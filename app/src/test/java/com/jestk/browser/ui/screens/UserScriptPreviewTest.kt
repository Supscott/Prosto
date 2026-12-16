package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.model.UserScriptFile
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The user script list and editor on a phone-sized canvas, in Russian at large fonts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ru-w393dp-h852dp-xhdpi")
class UserScriptPreviewTest {
    private fun script(
        id: String,
        name: String,
        match: String,
    ) = UserScript(id = id, code = "// ==UserScript==\n// @name $name\n// @match $match\n// @grant GM_addStyle\n// ==/UserScript==\n\ndocument.body.style.zoom = '1.1';")

    private val scripts =
        listOf(
            script("a", "Широкая Википедия", "https://*.wikipedia.org/*"),
            script("b", "Hide the sidebar on a very long script name", "https://news.example.com/articles/*")
                .copy(isEnabled = false, workspaceIds = setOf(Workspace.DEFAULT_WORK_ID)),
            UserScript(id = "c", code = "alert(1)"),
        )

    private fun list(
        fileName: String,
        mode: ThemeMode,
        shown: List<UserScript>,
    ) {
        renderComposePreview(fileName, width = 786, height = 1704, fontScale = 1.3f) {
            JestkBrowserTheme(themeMode = mode) {
                SettingsScreen(
                    uiState = BrowserUiState(activeScreen = ScreenType.SETTINGS, userScripts = shown),
                    onEvent = {},
                    initialCategory = SettingsCategory.ADVANCED,
                )
            }
        }
    }

    @Test
    fun renderList() {
        list("user_scripts_light.png", ThemeMode.LIGHT, scripts)
        list("user_scripts_dark.png", ThemeMode.DARK, scripts)
        list("user_scripts_empty.png", ThemeMode.LIGHT, emptyList())
    }

    @Test
    fun renderFileButtons() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            renderComposePreview("user_scripts_buttons_${mode.name.lowercase()}.png", width = 786, height = 900, fontScale = 1.3f) {
                JestkBrowserTheme(themeMode = mode) {
                    Surface {
                        Column(Modifier.padding(16.dp)) {
                            SettingsUserScriptsSection(BrowserUiState(userScripts = scripts.take(1)), {}, isSupported = true)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun renderFileRefusal() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            renderComposePreview("user_scripts_refused_${mode.name.lowercase()}.png", width = 786, height = 1704, fontScale = 1.3f) {
                JestkBrowserTheme(themeMode = mode) {
                    UserScriptRefusedCard(UserScriptFile.TooLarge, onClose = {})
                }
            }
        }
    }

    @Test
    fun renderEditor() {
        listOf(ThemeMode.LIGHT to scripts[1], ThemeMode.DARK to null).forEach { (mode, script) ->
            renderComposePreview("user_scripts_editor_${mode.name.lowercase()}.png", width = 786, height = 1704, fontScale = 1.3f) {
                JestkBrowserTheme(themeMode = mode) {
                    UserScriptEditor(script, Workspace.DEFAULT_WORKSPACES, { _, _ -> }, {}, {})
                }
            }
        }
    }
}
