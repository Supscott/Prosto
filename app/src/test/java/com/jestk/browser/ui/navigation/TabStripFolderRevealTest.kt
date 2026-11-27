package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabStripFolderRevealTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val vibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val listState = LazyListState()

    // Eight plain tabs, then a folder at the end of the strip.
    private val plainTabs = (1..8).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") }
    private val folderTabs =
        (1..6).map { Tab(id = "member$it", title = "Member $it", url = "https://work$it.com", folderId = "f1") }
    private val folder = TabFolder(id = "f1", title = "Work", color = 0xFF2196F3.toInt(), isCollapsed = true)

    private val uiState = mutableStateOf(
        BrowserUiState(
            tabs = plainTabs + folderTabs,
            folders = listOf(folder),
            activeTabId = "tab6",
            currentUrl = "https://example6.com",
            pageTitle = "Tab 6",
        ),
    )

    private fun render() {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                    Box(Modifier.width(360.dp).height(50.dp)) {
                        TabStripRow(
                            uiState = uiState.value,
                            lazyListState = listState,
                            onEvent = { event ->
                                if (event is BrowserUiEvent.ToggleFolderCollapse) {
                                    uiState.value = uiState.value.copy(folders = listOf(folder.copy(isCollapsed = false)))
                                }
                            },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun bounds(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    @Test
    fun openingAFolderAtTheStripEnd_keepsTheActiveTabInsideTheStrip() {
        render()
        // The folder indicator is the last of the nine items: scroll to the very end of the strip.
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(8)
        composeRule.waitForIdle()
        val strip = bounds("dock_tab_strip")
        val leftBefore = activeLeft()
        assertThat(leftBefore).isAtLeast(strip.left)

        composeRule.onNodeWithTag("folder_indicator_f1").performClick()
        composeRule.waitForIdle()

        val active = composeRule.onNodeWithTag("tab_tab6").fetchSemanticsNode()
        // The strip moved to show the folder, but the active tab did not leave it. Unclipped position:
        // boundsInRoot would hide a tab that is cut off.
        assertThat(activeLeft()).isLessThan(leftBefore)
        assertThat(activeLeft()).isAtLeast(strip.left)
        assertThat(activeLeft() + active.size.width).isAtMost(strip.right)
        composeRule.onNodeWithTag("tab_member1").assertExists()
    }

    private fun activeLeft() = composeRule.onNodeWithTag("tab_tab6").fetchSemanticsNode().positionInRoot.x
}
