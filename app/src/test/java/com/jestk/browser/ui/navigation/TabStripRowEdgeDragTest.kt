package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the user sees while a tab is dragged into the left-edge auto-scroll is the floating copy
 * of the tab, not its (hidden) slot in the row: the slot jumps by whole tabs as the strip
 * scrolls and the order changes, but the floating copy must follow the finger.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TabStripRowEdgeDragTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()

    private val noVibration = object : VibrationFeedback {
        override fun tick() = Unit
        override fun confirm() = Unit
    }

    private fun render(dockWidth: Dp, activeTabId: String, tabCount: Int = 8) {
        events.clear()
        val tabs = (1..tabCount).map { index ->
            Tab(
                id = "tab$index",
                url = "https://$index.example",
                title = "Tab $index",
                isActive = "tab$index" == activeTabId,
            )
        }
        val state =
            BrowserUiState(
                tabs = tabs,
                activeTabId = activeTabId,
                currentUrl = tabs.first { it.id == activeTabId }.url,
                pageTitle = tabs.first { it.id == activeTabId }.title,
            )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides noVibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.width(dockWidth).height(DockCapsuleHeight)) {
                        TabStripRow(uiState = state, onEvent = { events += it })
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
    }

    /** The finger's x at each frame whose floating-copy position went into the list [dragToEdgeAndHold] returns. */
    private val fingerXs = mutableListOf<Float>()
    private var fingerX = 0f

    private fun overlayLeft(): Float? =
        composeRule.onAllNodesWithTag(DRAG_OVERLAY_TEST_TAG, useUnmergedTree = true)
            .fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.left

    /**
     * Drags [tabId] left through the edge zone, holds there so the auto-scroll runs, then moves
     * past the edge. Returns the floating copy's left edge after every 16 ms frame, from the
     * moment the drag has started and the copy has settled to its lifted size.
     */
    private fun dragToEdgeAndHold(tabId: String, thenBackRight: Boolean = false, holdFrames: Int = 60): List<Float> {
        val start = composeRule.onNodeWithTag("tab_$tabId", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput { down(start) }
        composeRule.mainClock.advanceTimeBy(700)

        val lefts = mutableListOf<Float>()
        fingerXs.clear()
        fingerX = start.x
        fun record() = overlayLeft()?.let { lefts += it; fingerXs += fingerX }
        val steps = 24
        repeat(steps) { step ->
            val x = start.x + (4f - start.x) * (step + 1f) / steps
            fingerX = x
            composeRule.onRoot().performTouchInput { moveTo(Offset(x, start.y)) }
            composeRule.mainClock.advanceTimeBy(16)
            record()
        }
        repeat(holdFrames) {
            composeRule.mainClock.advanceTimeBy(16)
            record()
        }
        if (thenBackRight) {
            repeat(steps) { step ->
                val x = 4f + (start.x - 4f) * (step + 1f) / steps
                fingerX = x
                composeRule.onRoot().performTouchInput { moveTo(Offset(x, start.y)) }
                composeRule.mainClock.advanceTimeBy(16)
                composeRule.mainClock.advanceTimeBy(16)
                record()
            }
        }
        composeRule.onRoot().performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(1_000)
        return lefts
    }

    private fun droppedIndex(dragged: String): Int =
        events.filterIsInstance<BrowserUiEvent.ReorderTabs>().last().orderedTabs.indexOfFirst { it.id == dragged }

    private fun assertFollowsFinger(lefts: List<Float>, dragged: String) {
        // The first frames also carry the pill shrinking to its lifted size, so judge the rest.
        val settled = lefts.drop(10)
        val ahead = settled.zipWithNext().filter { (previous, next) -> next > previous + 1f }
        assertThat(ahead).isEmpty()
        assertThat(settled.last()).isAtMost(settled.first())
        val order = events.filterIsInstance<BrowserUiEvent.ReorderTabs>().last().orderedTabs.map { it.id }
        assertThat(order.first()).isEqualTo(dragged)
    }

    private fun check(dockWidth: Dp, activeTabId: String, dragged: String) {
        render(dockWidth, activeTabId)
        assertFollowsFinger(dragToEdgeAndHold(dragged), dragged)
    }

    @Test
    fun activePill_240dp_followsFingerThroughEdgeScroll() = check(240.dp, "tab7", "tab7")

    @Test
    fun activePill_260dp_followsFingerThroughEdgeScroll() = check(260.dp, "tab7", "tab7")

    @Test
    fun activePill_300dp_followsFingerThroughEdgeScroll() = check(300.dp, "tab7", "tab7")

    @Test
    fun activePill_400dp_followsFingerThroughEdgeScroll() = check(400.dp, "tab7", "tab7")

    @Test
    fun inactiveCircle_260dp_followsFingerThroughEdgeScroll() = check(260.dp, "tab6", "tab5")


    /**
     * Going right after the edge scroll the copy leaves the clamped edge and then rides on the finger: its step
     * never exceeds the finger's, and its distance from the finger stays the grab offset (PRO-531 follow-up: the
     * tab used to jump to a slot far from the finger). Read two frames after each move: the copy is drawn a
     * frame or two late, and that latency changes when the list re-lays out.
     */
    private fun assertRidesOnFingerGoingRight(lefts: List<Float>, dragged: String) {
        val back = lefts.takeLast(24)
        val fingers = fingerXs.takeLast(24)
        assertThat(back.last()).isGreaterThan(back.first() + 100f)
        assertThat(back.zipWithNext().filter { (previous, next) -> next < previous - 1f }).isEmpty()
        val fingerStep = fingers[1] - fingers[0]
        val jumps = back.zipWithNext().map { (previous, next) -> next - previous }.filter { it > fingerStep + 3f }
        assertThat(jumps).isEmpty()
        val riding = back.indices.filter { back[it] > -20f }
        val grabs = riding.map { fingers[it] - back[it] }
        assertThat(grabs.max() - grabs.min()).isAtMost(6f)
        // Dropped here, the tab lands in the slot under it: it used to run on by a slot per frame (the list
        // followed the dragged first item by key while the offsets assumed a still strip), so it was dropped
        // several slots away from the finger.
        val slotPitchPx = with(composeRule.density) { (DockTabSize + TabSpacing).toPx() }
        assertThat(abs(droppedIndex(dragged) - back.last() / slotPitchPx)).isAtMost(1.5f)
    }

    /**
     * The drag scrolls the strip left until it stops, holds, then goes back right (PRO-531: the tab used to
     * stay pinned to the left edge, moving only up and down).
     */
    private fun checkThereAndBack(dockWidth: Dp, activeTabId: String, dragged: String) {
        render(dockWidth, activeTabId)
        val lefts = dragToEdgeAndHold(dragged, thenBackRight = true)
        assertRidesOnFingerGoingRight(lefts, dragged)
    }

    @Test
    fun activePill_260dp_followsFingerBackRightAfterTheEdgeScroll() = checkThereAndBack(260.dp, "tab7", "tab7")

    @Test
    fun inactiveCircle_260dp_followsFingerBackRightAfterTheEdgeScroll() = checkThereAndBack(260.dp, "tab6", "tab5")

    @Test
    fun manyTabs_stripScrolledToTheMiddle_circleFollowsFingerThereAndBack() {
        render(260.dp, "tab2", tabCount = 20)
        composeRule.onNodeWithTag("dock_tab_strip", useUnmergedTree = true).performScrollToIndex(12)
        composeRule.mainClock.advanceTimeBy(500)
        val ids = (1..20).filter { composeRule.onAllNodesWithTag("tab_tab$it", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val id = "tab${ids[ids.size / 2]}"
        val lefts = dragToEdgeAndHold(id, thenBackRight = true, holdFrames = 200)
        assertRidesOnFingerGoingRight(lefts, id)
    }
}
