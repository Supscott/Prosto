package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DockSwipeOpened
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The dock's swipe (PRO-173): a short one shows the menu under the dock, a long pull released past the
 * threshold opens the workspaces. With the dock on top everything is mirrored.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BottomBarSwipeUpTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private lateinit var sheet: DockSheetState

    private var state by mutableStateOf(
        BrowserUiState(
            tabs =
                listOf(
                    Tab(id = "tab1", url = "https://example.com", title = "Example", isActive = true),
                    Tab(id = "tab2", url = "https://duckduckgo.com", title = "DDG", isActive = false),
                ),
            activeTabId = "tab1",
            currentUrl = "https://example.com",
            pageTitle = "Example",
        ),
    )

    private fun string(id: Int): String = RuntimeEnvironment.getApplication().getString(id)

    private fun show(layout: DockLayout = DockLayout.TAB_PILL) {
        state = state.copy(settings = BrowserSettings(dockLayout = layout))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val density = LocalDensity.current
                sheet = androidx.compose.runtime.remember { DockSheetState(density) }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = if (layout.isDockAtTop) Alignment.TopCenter else Alignment.BottomCenter,
                ) {
                    UnifiedBottomBar(
                        uiState = state,
                        onEvent = { event ->
                            events += event
                            if (event is BrowserUiEvent.SetMenuExpanded) state = state.copy(isMenuExpanded = event.expanded)
                        },
                        sheet = sheet,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun onStrip(gesture: TouchInjectionScope.() -> Unit) {
        composeRule.onNodeWithTag("dock_capsule").performTouchInput(gesture)
        composeRule.waitForIdle()
    }

    /** A drag slow enough to be no flick, [up] dp towards the screen's middle for a bottom dock. */
    private fun TouchInjectionScope.slowDrag(up: Float) {
        down(center)
        repeat(10) { moveBy(Offset(0f, -(up / 10).dp.toPx()), delayMillis = 100) }
        advanceEventTime(200)
        up()
    }

    private fun opened() = events.filterIsInstance<BrowserUiEvent.OpenWorkspacesOverview>()

    private fun menuChanges() = events.filterIsInstance<BrowserUiEvent.SetMenuExpanded>().map { it.expanded }

    @Test
    fun shortSwipe_opensTheMenuUnderTheDock() {
        show()
        composeRule.onNodeWithText(string(R.string.downloads_title)).assertDoesNotExist()

        onStrip { slowDrag(up = 70f) }

        assertThat(menuChanges()).containsExactly(true)
        assertThat(opened()).isEmpty()
        assertThat(sheet.travelPx).isWithin(1f).of(sheet.menuHeightPx)
        composeRule.onNodeWithText(string(R.string.downloads_title)).assertIsDisplayed()
        val menuTop = composeRule.onNodeWithTag("dock_menu").fetchSemanticsNode().boundsInRoot.top
        val dockBottom = composeRule.onNodeWithTag("dock_bar").fetchSemanticsNode().boundsInRoot.bottom
        assertThat(menuTop).isAtLeast(dockBottom)
    }

    @Test
    fun flick_opensOnlyTheMenu() {
        show()

        onStrip { swipeUp(startY = bottom, endY = bottom - 150.dp.toPx(), durationMillis = 100) }

        assertThat(menuChanges()).containsExactly(true)
        assertThat(opened()).isEmpty()
    }

    @Test
    fun longPull_opensTheWorkspacesOnRelease() {
        show()

        onStrip {
            down(center)
            repeat(14) { moveBy(Offset(0f, -20.dp.toPx()), delayMillis = 60) }
        }
        assertThat(opened()).isEmpty()
        composeRule.onNodeWithText(string(R.string.dock_pull_release)).assertIsDisplayed()

        onStrip { up() }

        assertThat(opened()).hasSize(1)
        assertThat(menuChanges()).isEmpty()
        assertThat(sheet.travelPx).isEqualTo(0f)
    }

    @Test
    fun pullTakenBackBeforeRelease_opensNoWorkspaces() {
        show()

        onStrip {
            down(center)
            repeat(14) { moveBy(Offset(0f, -20.dp.toPx()), delayMillis = 60) }
            repeat(8) { moveBy(Offset(0f, 20.dp.toPx()), delayMillis = 100) }
            advanceEventTime(200)
            up()
        }

        assertThat(opened()).isEmpty()
        assertThat(menuChanges()).containsExactly(true)
    }

    @Test
    fun pullShortOfTheThreshold_saysToPullFurther() {
        show()

        onStrip {
            down(center)
            repeat(7) { moveBy(Offset(0f, -20.dp.toPx()), delayMillis = 60) }
        }

        composeRule.onNodeWithText(string(R.string.dock_pull_more)).assertIsDisplayed()
        assertThat(sheet.liftPx).isLessThan(sheet.travelPx)
    }

    @Test
    fun tinySwipeAndDownwardSwipe_doNothing() {
        show()

        onStrip { slowDrag(up = 30f) }
        onStrip { slowDrag(up = -40f) }

        assertThat(events).isEmpty()
        assertThat(sheet.travelPx).isEqualTo(0f)
    }

    @Test
    fun swipeDownOnTheOpenMenu_closesIt() {
        show()
        onStrip { slowDrag(up = 70f) }
        events.clear()

        onStrip { slowDrag(up = -80f) }

        assertThat(menuChanges()).containsExactly(false)
        assertThat(sheet.travelPx).isEqualTo(0f)
    }

    @Test
    fun onlyASwipeThatOpensSomethingIsReported() {
        show()

        onStrip { slowDrag(up = 70f) }
        onStrip { slowDrag(up = -80f) }
        onStrip { swipeUp(startY = bottom, endY = bottom - 150.dp.toPx(), durationMillis = 100) }

        assertThat(events.filter { it == DockSwipeOpened }).hasSize(2)
    }

    @Test
    fun menuClosedFromOutside_lowersTheDock() {
        show()
        onStrip { slowDrag(up = 70f) }

        state = state.copy(isMenuExpanded = false)
        composeRule.waitForIdle()

        assertThat(sheet.travelPx).isEqualTo(0f)
    }

    @Test
    fun menuItem_runsItsEventAndClosesTheMenu() {
        show()
        onStrip { slowDrag(up = 70f) }
        events.clear()

        composeRule.onNodeWithText(string(R.string.downloads_title)).performClick()

        assertThat(events).containsExactly(BrowserUiEvent.OpenDownloads, BrowserUiEvent.SetMenuExpanded(false)).inOrder()
    }

    @Test
    fun talkBackOpensTheMenuWithoutASwipe() {
        show()

        composeRule.onNodeWithTag("dock_bar").performSemanticsAction(SemanticsActions.OnClick)

        assertThat(events.filterIsInstance<BrowserUiEvent.ToggleMenu>()).hasSize(1)
    }

    @Test
    fun topDock_swipesDownAndShowsTheMenuAboveIt() {
        show(DockLayout.DOCK_TOP)

        onStrip { slowDrag(up = -70f) }

        assertThat(menuChanges()).containsExactly(true)
        val menuBottom = composeRule.onNodeWithTag("dock_menu").fetchSemanticsNode().boundsInRoot.bottom
        val dockTop = composeRule.onNodeWithTag("dock_bar").fetchSemanticsNode().boundsInRoot.top
        assertThat(menuBottom).isAtMost(dockTop)
    }

    @Test
    fun searchButton_opensSearchInNewTab() {
        show()

        composeRule.onNodeWithTag("dock_search_button").performClick()

        val searchEvents = events.filterIsInstance<BrowserUiEvent.OpenSearch>()
        assertThat(searchEvents).hasSize(1)
        assertThat(searchEvents.first().openInNewTab).isTrue()
        assertThat(opened()).isEmpty()
    }

    @Test
    fun dockSwipeUpGesture_reportsUpwardTravelAndRelease() {
        var lastTravel = 0f
        var started = 0
        var endedVelocity: Float? = null
        var endedCancelled: Boolean? = null

        composeRule.setContent {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .testTag("custom_capsule")
                        .dockSwipeUpGesture(
                            onDragStart = { started++ },
                            onDrag = { lastTravel = it },
                            onDragEnd = { velocity, cancelled ->
                                endedVelocity = velocity
                                endedCancelled = cancelled
                            },
                        ),
            )
        }

        composeRule.onNodeWithTag("custom_capsule").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, -10.dp.toPx()), delayMillis = 16) }
        }
        assertThat(started).isEqualTo(1)
        assertThat(lastTravel).isGreaterThan(0f)
        assertThat(endedVelocity).isNull()

        composeRule.onNodeWithTag("custom_capsule").performTouchInput { up() }
        composeRule.waitForIdle()

        assertThat(endedCancelled).isFalse()
        assertThat(endedVelocity!!).isGreaterThan(0f)
    }
}
