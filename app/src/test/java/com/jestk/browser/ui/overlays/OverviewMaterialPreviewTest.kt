package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.components.LocalDockPromptAnimateEnter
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h812dp-xhdpi")
class OverviewMaterialPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val folder = TabFolder(id = "f1", title = "Research", color = 0xFF8B5CF6.toInt())

    private val tabs =
        listOf(
            Tab(id = "1", url = "https://kotlinlang.org", title = "Kotlin docs", isActive = true),
            Tab(id = "2", url = "https://github.com", title = "GitHub"),
            Tab(id = "3", url = "https://example.com", title = "Private", isIncognito = true),
            Tab(id = "4", url = "https://android.com", title = "Android", folderId = "f1"),
            Tab(id = "5", url = "https://google.com", title = "Google", folderId = "f1"),
            Tab(id = "6", url = "", title = ""),
        )

    private val events = mutableListOf<BrowserUiEvent>()

    private fun setGrid(themeMode: ThemeMode = ThemeMode.LIGHT, fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalDockPromptAnimateEnter provides false,
            ) {
                JestkBrowserTheme(themeMode = themeMode) {
                    TabOverviewGrid(
                        uiState = BrowserUiState(tabs = tabs, folders = listOf(folder), activeTabId = "1"),
                        onEvent = { events.add(it) },
                    )
                }
            }
        }
    }

    @Test
    fun closeAll_asksFirst() {
        setGrid()

        composeRule.onNodeWithContentDescription("Close All").performClick()
        assertThat(events).doesNotContain(BrowserUiEvent.CloseAllTabs)
        composeRule.capturePreview("overview_close_all_light.png")

        composeRule.onNodeWithTag("close_all_tabs_cancel_button").performClick()
        composeRule.onNodeWithTag("close_all_tabs_confirm_button").assertDoesNotExist()
        assertThat(events).doesNotContain(BrowserUiEvent.CloseAllTabs)

        composeRule.onNodeWithContentDescription("Close All").performClick()
        composeRule.onNodeWithTag("close_all_tabs_confirm_button").performClick()
        assertThat(events).containsExactly(BrowserUiEvent.CloseAllTabs)
    }

    @Test
    fun closeAllPrompt_dark() {
        setGrid(ThemeMode.DARK, fontScale = 1.3f)
        composeRule.onNodeWithContentDescription("Close All").performClick()
        composeRule.capturePreview("overview_close_all_dark_large_font.png")
    }

    @Test
    fun search_replacesTheCapsuleButtonsAndFilters() {
        setGrid()

        composeRule.onNodeWithContentDescription("Search in tabs").performClick()
        composeRule.onNodeWithContentDescription("Close All").assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).performTextInput("git")
        composeRule.onNodeWithText("1 of 6 tabs").assertExists()
        composeRule.capturePreview("overview_search_light.png")

        // The capsule's back closes the search, not the overview.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("6 tabs").assertExists()
        assertThat(events).doesNotContain(BrowserUiEvent.DismissOverlay)

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertThat(events).containsExactly(BrowserUiEvent.DismissOverlay)
    }

    @Test
    fun newTabButton_opensATabAndLeaves() {
        setGrid()
        composeRule.onNodeWithTag("tab_overview_new_tab").performClick()
        assertThat(events).containsExactly(BrowserUiEvent.OpenNewTab(""), BrowserUiEvent.DismissOverlay).inOrder()
    }

    @Test
    fun grid_light() {
        setGrid()
        composeRule.capturePreview("overview_grid_light.png")
    }

    @Test
    fun grid_dark() {
        setGrid(ThemeMode.DARK)
        composeRule.capturePreview("overview_grid_dark.png")
    }

    @Test
    fun grid_expandedFolder_largeFont() {
        setGrid(fontScale = 1.3f)
        composeRule.onNodeWithTag("folder_card_f1").performClick()
        composeRule.capturePreview("overview_grid_folder_large_font.png")
    }

    @Test
    @Config(qualifiers = "ru-w393dp-h812dp-xhdpi")
    fun grid_russian() {
        setGrid(fontScale = 1.15f)
        composeRule.capturePreview("overview_grid_ru.png")
    }

    @Test
    @Config(qualifiers = "ru-w393dp-h812dp-xhdpi")
    fun workspaces_russian() = renderWorkspaces("overview_workspaces_ru.png", ThemeMode.LIGHT, 1.15f)

    @Test
    fun workspaces_light() = renderWorkspaces("overview_workspaces_light.png", ThemeMode.LIGHT, 1f)

    @Test
    fun workspaces_dark() = renderWorkspaces("overview_workspaces_dark.png", ThemeMode.DARK, 1f)

    @Test
    fun workspaces_largeFont() = renderWorkspaces("overview_workspaces_large_font.png", ThemeMode.LIGHT, 1.3f)

    private fun renderWorkspaces(fileName: String, themeMode: ThemeMode, fontScale: Float) {
        val wsTabs =
            listOf(
                Tab(id = "p1", url = "https://kotlinlang.org", title = "Kotlin Coroutines guide", isActive = true),
                Tab(id = "p2", url = "https://github.com", title = "GitHub"),
                Tab(id = "w1", url = "", title = "", workspaceId = Workspace.DEFAULT_WORK_ID, isActive = true),
            )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                JestkBrowserTheme(themeMode = themeMode) {
                    // The app paints this backdrop around the live page.
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                        WorkspacesOverviewScreen(
                            uiState =
                                BrowserUiState(
                                    workspaces = listOf(Workspace.DEFAULT_PERSONAL, Workspace.DEFAULT_WORK),
                                    activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                                    tabs = wsTabs.take(2),
                                    allTabs = wsTabs,
                                    activeTabId = "p1",
                                ),
                            onEvent = {},
                        )
                    }
                }
            }
        }
        composeRule.capturePreview(fileName)
    }
}
