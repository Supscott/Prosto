package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.capturePreview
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
class WorkspacesOverviewScreenPreviewTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val sampleTabs = listOf(
        Tab(id = "p1", url = "https://personal.com", title = "Personal Tab 1", workspaceId = Workspace.DEFAULT_PERSONAL_ID, isActive = true),
        Tab(id = "p2", url = "https://news.com", title = "Personal Tab 2", workspaceId = Workspace.DEFAULT_PERSONAL_ID),
        Tab(id = "w1", url = "https://work.com", title = "Work Tab 1", workspaceId = Workspace.DEFAULT_WORK_ID, isActive = true),
    )

    private val sampleWorkspaces = listOf(
        Workspace.DEFAULT_PERSONAL,
        Workspace.DEFAULT_WORK,
    )

    @Test
    fun overview_rendersWorkspaceCardsAndAddButton() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = listOf(Workspace.DEFAULT_PERSONAL),
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        // Must display screen container and close button
        composeTestRule.onNodeWithTag("workspaces_overview_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workspaces_overview_close_button").assertIsDisplayed()

        // Must display Personal workspace card
        composeTestRule.onNodeWithTag("workspace_card_${Workspace.DEFAULT_PERSONAL_ID}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Personal").assertIsDisplayed()

        composeTestRule.onNodeWithTag("add_workspace_button").assertIsDisplayed()
    }

    @Test
    fun overview_tappingCard_dispatchesSwitchWorkspaceAndCloseEvents() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        // Click on the Personal card (already active)
        composeTestRule.onNodeWithTag("workspace_card_${Workspace.DEFAULT_PERSONAL_ID}").performClick()
        composeTestRule.waitForIdle()
        assertThat(events).contains(BrowserUiEvent.CloseWorkspacesOverview)
    }

    @Test
    fun overview_clickingCloseButton_dispatchesCloseWorkspacesOverview() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("workspaces_overview_close_button").performClick()
        // Close is dispatched once the live app has expanded back to full screen.
        composeTestRule.waitForIdle()
        assertThat(events).containsExactly(BrowserUiEvent.CloseWorkspacesOverview)
    }

    @Test
    fun overview_swipeDown_closesOverviewAndSelectsCenteredWorkspace() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("workspaces_carousel_box").performTouchInput {
            down(center)
            moveBy(Offset(0f, 200f), delayMillis = 100)
            up()
        }
        composeTestRule.waitForIdle()
        assertThat(events).contains(BrowserUiEvent.CloseWorkspacesOverview)
    }

    @Test
    fun overview_tappingOtherWorkspaceCard_switchesAfterExpanding() {
        val events = mutableListOf<BrowserUiEvent>()
        val switcher = WorkspaceSwitcherState()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = { events.add(it) },
                    switcher = switcher,
                )
            }
        }
        composeTestRule.waitForIdle()
        assertThat(switcher.progress.value).isEqualTo(1f)

        // The neighbour card peeks in from the right edge; tap its visible left part.
        composeTestRule.onNodeWithTag("workspace_card_${Workspace.DEFAULT_WORK_ID}").performTouchInput {
            click(Offset(3f, centerY))
        }
        composeTestRule.waitForIdle()

        assertThat(events).contains(BrowserUiEvent.SwitchWorkspace(Workspace.DEFAULT_WORK_ID))
        // Until the switch closes the overview, the live app, still on the page being left, is hidden.
        assertThat(switcher.liveAlpha).isEqualTo(0f)
        assertThat(events).doesNotContain(BrowserUiEvent.CloseWorkspacesOverview)
    }

    @Test
    fun overview_smallSwipeDown_doesNotCloseOverview() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("workspaces_carousel_box").performTouchInput {
            down(center)
            moveBy(Offset(0f, 20f), delayMillis = 200)
            up()
        }

        assertThat(events).doesNotContain(BrowserUiEvent.CloseWorkspacesOverview)
    }

    @Test
    fun overview_clickingNewWorkspaceButton_opensNewWorkspaceSheet() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = listOf(Workspace.DEFAULT_PERSONAL),
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("add_workspace_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workspace_name_input").assertExists()
        composeTestRule.onNodeWithTag("workspace_save_button").assertExists()
    }

    @Test
    fun overview_clickingCardOptions_opensEditWorkspaceSheet() {
        val events = mutableListOf<BrowserUiEvent>()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                    ),
                    onEvent = { events.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("workspace_options_${Workspace.DEFAULT_PERSONAL_ID}").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("workspace_name_input").assertExists()
        composeTestRule.onNodeWithTag("workspace_save_button").assertExists()
        composeTestRule.onNodeWithTag("workspace_delete_button").assertExists()
    }

    @Test
    fun overview_rendersLightTheme() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs,
                        allTabs = sampleTabs,
                    ),
                    onEvent = {},
                )
            }
        }
        composeTestRule.onNodeWithTag("workspaces_overview_screen").assertIsDisplayed()
    }

    @Test
    fun overview_rendersDarkTheme() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs,
                        allTabs = sampleTabs,
                    ),
                    onEvent = {},
                )
            }
        }
        composeTestRule.onNodeWithTag("workspaces_overview_screen").assertIsDisplayed()
    }

    @Test
    fun overview_displaysActiveWebTabTitleAndIndexCounter() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = listOf(Workspace.DEFAULT_PERSONAL),
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = {},
                )
            }
        }

        // Active tab is p1 ("Personal Tab 1")
        composeTestRule.onNodeWithText("Personal Tab 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tab 1 of 2").assertIsDisplayed()
    }

    @Test
    fun overview_displaysHomeTab_whenActiveTabIsHome() {
        val homeTabs = listOf(
            Tab(id = "h1", url = "", title = "Home", workspaceId = Workspace.DEFAULT_PERSONAL_ID, isActive = true)
        )
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = listOf(Workspace.DEFAULT_PERSONAL),
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = homeTabs,
                        allTabs = homeTabs,
                    ),
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tab 1 of 1").assertIsDisplayed()
    }

    @Test
    fun overview_displaysNoTabs_whenWorkspaceHasNoTabs() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = listOf(Workspace.DEFAULT_PERSONAL),
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = emptyList(),
                        allTabs = emptyList(),
                    ),
                    onEvent = {},
                )
            }
        }

        composeTestRule.onNodeWithText("No open tabs").assertIsDisplayed()
    }

    /** A short, wide window must not shrink the cards to a few tens of dp (PRO-462). */
    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun overview_inLandscape_keepsReadableCards() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(
                    uiState = BrowserUiState(
                        workspaces = sampleWorkspaces,
                        activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID,
                        tabs = sampleTabs.filter { it.workspaceId == Workspace.DEFAULT_PERSONAL_ID },
                        allTabs = sampleTabs,
                    ),
                    onEvent = {},
                )
            }
        }

        composeTestRule.capturePreview("workspaces_landscape.png")
        composeTestRule.onNodeWithTag("workspace_card_${Workspace.DEFAULT_PERSONAL_ID}").assertWidthIsAtLeast(160.dp)
    }

    @Test
    fun overview_rightToLeft_livePageFollowsItsCard() {
        val switcher = WorkspaceSwitcherState()
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    WorkspacesOverviewScreen(
                        uiState = BrowserUiState(workspaces = sampleWorkspaces, activeWorkspaceId = Workspace.DEFAULT_PERSONAL_ID),
                        onEvent = {},
                        switcher = switcher,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workspaces_carousel_box").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(width * 0.05f, 0f), delayMillis = 32) }
        }
        composeTestRule.waitForIdle()

        val card = composeTestRule.onNodeWithTag("workspace_card_${Workspace.DEFAULT_PERSONAL_ID}").fetchSemanticsNode()
        assertThat(card.positionInRoot.x).isGreaterThan(composeTestRule.activity.window.decorView.width * 0.2f)
        assertThat(switcher.activeCardRect.left).isWithin(2f).of(card.positionInRoot.x)
    }

    /** A third of a split screen: the header, the footer and the button take all of its height. */
    @Test
    @Config(qualifiers = "w360dp-h230dp-land-mdpi")
    fun overview_veryShortWindow_keepsThePageUpright() {
        val switcher = WorkspaceSwitcherState()
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                WorkspacesOverviewScreen(uiState = BrowserUiState(), onEvent = {}, switcher = switcher)
            }
        }
        composeTestRule.waitForIdle()

        assertThat(switcher.liveRect.width).isGreaterThan(0f)
        assertThat(switcher.liveRect.height).isGreaterThan(0f)
    }
}
