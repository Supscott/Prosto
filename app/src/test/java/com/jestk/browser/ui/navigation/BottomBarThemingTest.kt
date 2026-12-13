package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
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
class BottomBarThemingTest {

    private companion object {
        // The preview takes pixels: 411 × 180 dp at the xxhdpi of this class.
        const val PREVIEW_WIDTH_PX = 411 * 3
        const val PREVIEW_HEIGHT_PX = 180 * 3
    }

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleTabs = listOf(
        Tab(id = "tab1", url = "https://example.com", title = "Example Domain", isActive = true),
        Tab(id = "tab2", url = "https://kotlinlang.org", title = "Kotlin", isActive = false),
    )

    @Test
    fun unifiedBottomBar_rendersWithWorkspaceTheming_nodesExist() {
        val workspace = Workspace(
            id = "w_amber",
            name = "Work Amber",
            color = 0xFFF59E0B.toInt(),
            position = 1,
        )
        val state = BrowserUiState(
            workspaces = listOf(workspace),
            activeWorkspaceId = "w_amber",
            tabs = sampleTabs,
            activeTabId = "tab1",
            currentUrl = "https://example.com",
            pageTitle = "Example Domain",
        )

        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    UnifiedBottomBar(
                        uiState = state,
                        onEvent = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dock_capsule").assertExists()
        composeRule.onNodeWithTag("tab_tab1").assertExists()
    }

    @Test
    fun renderBottomBar_withDifferentWorkspaceColors_previews() {
        val colorsToTest = listOf(
            "blue" to 0xFF2196F3.toInt(),
            "amber" to 0xFFF59E0B.toInt(),
            "purple" to 0xFF9C27B0.toInt(),
            "emerald" to 0xFF10B981.toInt(),
        )

        for ((name, colorVal) in colorsToTest) {
            val workspace = Workspace(
                id = "w_$name",
                name = "Space $name",
                color = colorVal,
            )
            val state = BrowserUiState(
                workspaces = listOf(workspace),
                activeWorkspaceId = "w_$name",
                tabs = sampleTabs,
                activeTabId = "tab1",
                currentUrl = "https://example.com",
                pageTitle = "Example Domain",
            )

            // Render Light mode
            val fileLight = renderComposePreview(
                fileName = "bottom_bar_workspace_${name}_light.png",
                width = PREVIEW_WIDTH_PX,
                height = PREVIEW_HEIGHT_PX,
                content = {
                    JestkBrowserTheme(themeMode = ThemeMode.LIGHT, workspaceColor = colorVal) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            UnifiedBottomBar(
                                uiState = state,
                                onEvent = {}
                            )
                        }
                    }
                },
            )
            assertThat(fileLight.exists()).isTrue()
            assertThat(fileLight.length()).isGreaterThan(0L)

            // Render Dark mode
            val fileDark = renderComposePreview(
                fileName = "bottom_bar_workspace_${name}_dark.png",
                width = PREVIEW_WIDTH_PX,
                height = PREVIEW_HEIGHT_PX,
                content = {
                    JestkBrowserTheme(themeMode = ThemeMode.DARK, workspaceColor = colorVal) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            UnifiedBottomBar(
                                uiState = state,
                                onEvent = {}
                            )
                        }
                    }
                },
            )
            assertThat(fileDark.exists()).isTrue()
            assertThat(fileDark.length()).isGreaterThan(0L)
        }
    }
}
