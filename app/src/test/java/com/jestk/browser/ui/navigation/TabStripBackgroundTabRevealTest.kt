package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.DarkDockSurface
import com.jestk.browser.ui.theme.JestkBrowserTheme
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
class TabStripBackgroundTabRevealTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val listState = LazyListState()

    private val tabs = (1..10).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") }

    private val uiState = mutableStateOf(
        BrowserUiState(
            tabs = tabs,
            activeTabId = "tab10",
            currentUrl = "https://example10.com",
            pageTitle = "Tab 10",
        ),
    )

    @Composable
    private fun Strip(themeMode: ThemeMode = ThemeMode.LIGHT, fontScale: Float = 1f, stripWidth: Dp = 360.dp) {
        JestkBrowserTheme(themeMode = themeMode) {
            CompositionLocalProvider(
                LocalVibrationFeedback provides vibration,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                val background = if (themeMode == ThemeMode.DARK) DarkDockSurface else Color.White
                Box(Modifier.width(stripWidth).height(50.dp).background(background)) {
                    TabStripRow(uiState = uiState.value, lazyListState = listState, onEvent = {})
                }
            }
        }
    }

    private fun render(themeMode: ThemeMode = ThemeMode.LIGHT, fontScale: Float = 1f, stripWidth: Dp = 360.dp) {
        composeRule.setContent { Strip(themeMode, fontScale, stripWidth) }
        composeRule.waitForIdle()
    }

    private fun openInBackgroundFromTheLastTab() {
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(9)
        composeRule.waitForIdle()
        uiState.value = uiState.value.copy(
            tabs = tabs + Tab(id = "new", url = "https://new.example", title = ""),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()
    }

    private fun capture(name: String) {
        // 360 x 50 dp at xxhdpi.
        composeRule.capturePreview("background_tab_reveal_$name.png", cropWidthPx = 1080, cropHeightPx = 150)
    }

    @Test
    fun previewLight() {
        render()
        openInBackgroundFromTheLastTab()
        capture("light")
    }

    @Test
    fun previewDark() {
        render(ThemeMode.DARK)
        openInBackgroundFromTheLastTab()
        capture("dark")
    }

    @Test
    fun previewLargeFont() {
        render(fontScale = 1.3f)
        openInBackgroundFromTheLastTab()
        capture("font130")
    }

    private fun node(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode()

    @Test
    fun aBackgroundTabAfterTheLastActiveTab_isScrolledIntoViewBesideTheActivePill() {
        render()
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(9)
        composeRule.waitForIdle()
        val activeLeftBefore = node("tab_tab10").positionInRoot.x

        uiState.value = uiState.value.copy(
            tabs = tabs + Tab(id = "new", url = "https://new.example", title = ""),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()

        val strip = node("dock_tab_strip").boundsInRoot
        val addButton = node("dock_add_tab_button").boundsInRoot
        val pill = node("tab_new")
        // Unclipped positions: boundsInRoot would hide a pill that is cut off.
        assertThat(pill.positionInRoot.x).isAtLeast(strip.left)
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(addButton.left)
        val active = node("tab_tab10")
        assertThat(active.positionInRoot.x).isLessThan(activeLeftBefore)
        assertThat(active.positionInRoot.x).isAtLeast(strip.left)
        assertThat(active.positionInRoot.x + active.size.width).isAtMost(pill.positionInRoot.x)
    }

    @Test
    fun aBackgroundTabThatIsAlreadyVisible_doesNotScrollTheStrip() {
        uiState.value = uiState.value.copy(activeTabId = "tab2", currentUrl = "https://example2.com")
        render()
        val activeLeftBefore = node("tab_tab2").positionInRoot.x

        uiState.value = uiState.value.copy(
            tabs = tabs.take(2) + Tab(id = "new", url = "https://new.example", title = "") + tabs.drop(2),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()

        assertThat(node("tab_tab2").positionInRoot.x).isEqualTo(activeLeftBefore)
    }

    @Test
    fun aBackgroundTabSeveralPillsPastTheViewport_isScrolledIntoView() {
        val many = (1..20).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") }
        uiState.value = uiState.value.copy(tabs = many, activeTabId = "tab20")
        render()
        // The strip is dragged back to its start: neither the active pill nor its neighbours are laid out.
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(0)
        composeRule.waitForIdle()

        uiState.value = uiState.value.copy(
            tabs = many + Tab(id = "new", url = "https://new.example", title = ""),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()

        val strip = node("dock_tab_strip").boundsInRoot
        val pill = node("tab_new")
        assertThat(pill.positionInRoot.x).isAtLeast(strip.left)
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(node("dock_add_tab_button").boundsInRoot.left)
        val active = node("tab_tab20")
        assertThat(active.positionInRoot.x).isAtLeast(strip.left)
        assertThat(active.positionInRoot.x + active.size.width).isAtMost(pill.positionInRoot.x)
    }

    private val manyTabs = (1..20).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") }

    private val newTab = Tab(id = "new", url = "https://new.example", title = "")

    /** Drags the strip from the active tab2 to its end, then opens a tab in the background at [newTabAt]. */
    private fun openInBackgroundWithTheStripDraggedToItsEnd(
        stripWidth: Dp = 360.dp,
        tabs: List<Tab> = manyTabs,
        folders: List<TabFolder> = emptyList(),
        newTabAt: Int = 2,
    ) {
        uiState.value = uiState.value.copy(tabs = tabs, folders = folders, activeTabId = "tab2")
        render(stripWidth = stripWidth)
        repeat(12) {
            if (!listState.canScrollForward) return@repeat
            composeRule.onNodeWithTag("dock_tab_strip").performTouchInput { swipeLeft(startX = right - 48.dp.toPx()) }
            composeRule.waitForIdle()
        }
        assertThat(listState.canScrollForward).isFalse()
        // Nothing before the new pill's place is laid out.
        // A folder adds its header before the new pill.
        assertThat(listState.layoutInfo.visibleItemsInfo.first().index).isGreaterThan(newTabAt + folders.size)

        uiState.value = uiState.value.copy(
            tabs = tabs.take(newTabAt) + newTab + tabs.drop(newTabAt),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()
    }

    @Test
    fun aBackgroundTabPastTheActiveTabsFolder_bringsTheActivePillBackToo() {
        val members = setOf("tab2", "tab3", "tab4")
        openInBackgroundWithTheStripDraggedToItsEnd(
            tabs = manyTabs.map { if (it.id in members) it.copy(folderId = "f1") else it },
            folders = listOf(TabFolder(id = "f1", title = "Work", color = 0xFF2196F3.toInt(), isCollapsed = false)),
            // After the whole folder, as an open in the background puts it.
            newTabAt = 4,
        )

        val strip = node("dock_tab_strip").boundsInRoot
        val pill = node("tab_new")
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(node("dock_add_tab_button").boundsInRoot.left)
        val active = node("tab_tab2")
        assertThat(active.positionInRoot.x).isAtLeast(strip.left)
        assertThat(active.positionInRoot.x + active.size.width).isAtMost(pill.positionInRoot.x)
        // The folder header is item 1: the active pill after it is the first thing in the strip.
        assertThat(listState.firstVisibleItemIndex).isEqualTo(2)
        assertThat(listState.firstVisibleItemScrollOffset).isEqualTo(0)
    }

    @Test
    fun aBackgroundTabBeforeTheViewport_isScrolledBackIntoViewWithTheActivePill() {
        openInBackgroundWithTheStripDraggedToItsEnd()

        val strip = node("dock_tab_strip").boundsInRoot
        val pill = node("tab_new")
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(node("dock_add_tab_button").boundsInRoot.left)
        val active = node("tab_tab2")
        assertThat(active.positionInRoot.x).isAtLeast(strip.left)
        assertThat(active.positionInRoot.x + active.size.width).isAtMost(pill.positionInRoot.x)
        // Only as far back as needed: the active pill is the first thing in the strip.
        assertThat(listState.firstVisibleItemIndex).isEqualTo(1)
        assertThat(listState.firstVisibleItemScrollOffset).isEqualTo(0)
    }

    @Test
    fun aBackgroundTabBeforeTheViewport_isShownAlone_whenTheActivePillDoesNotFitBesideIt() {
        openInBackgroundWithTheStripDraggedToItsEnd(stripWidth = 140.dp)

        val strip = node("dock_tab_strip").boundsInRoot
        val pill = node("tab_new")
        assertThat(pill.positionInRoot.x).isAtLeast(strip.left)
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(node("dock_add_tab_button").boundsInRoot.left)
        // The new pill is the first thing in the strip, the active one stays before it.
        assertThat(listState.firstVisibleItemIndex).isEqualTo(2)
        assertThat(listState.firstVisibleItemScrollOffset).isEqualTo(0)
    }

    private fun scrollStripToTheStart() {
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(0)
        composeRule.waitForIdle()
    }

    private fun assertStripIsAtTheStart() {
        assertThat(listState.firstVisibleItemIndex).isEqualTo(0)
        assertThat(listState.firstVisibleItemScrollOffset).isEqualTo(0)
    }

    @Test
    fun aRevealedTab_isNotRevealedAgainByARecomposition() {
        render()
        openInBackgroundFromTheLastTab()
        scrollStripToTheStart()

        val renamed = uiState.value.tabs.map { if (it.id == "tab1") it.copy(title = "Renamed") else it }
        uiState.value = uiState.value.copy(tabs = renamed)
        composeRule.waitForIdle()

        assertStripIsAtTheStart()
    }

    @Test
    fun aRevealedTab_isNotRevealedAgainByARecreatedStrip() {
        uiState.value = uiState.value.copy(tabs = manyTabs, activeTabId = "tab10")
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Strip() }
        composeRule.waitForIdle()
        val centredActiveLeft = node("tab_tab10").positionInRoot.x
        // Too far to fit beside the active pill: the reveal moves the active pill to the strip's start.
        uiState.value = uiState.value.copy(tabs = manyTabs + newTab, backgroundOpenedTabId = "new")
        composeRule.waitForIdle()
        assertThat(node("tab_tab10").positionInRoot.x).isLessThan(centredActiveLeft)
        scrollStripToTheStart()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        // The recreated strip centres the active tab and nothing moves it from there.
        assertThat(node("tab_tab10").positionInRoot.x).isWithin(1f).of(centredActiveLeft)
    }

    /** With the clock stopped, a state write reaches the recomposer only once its apply notification is sent. */
    private fun changeStateWithoutFrames(change: (BrowserUiState) -> BrowserUiState) {
        composeRule.runOnUiThread {
            uiState.value = change(uiState.value)
            Snapshot.sendApplyNotifications()
        }
    }

    @Test
    fun aRevealIsGivenUp_whenTheActiveTabChangesBeforeTheStripIsLaidOut() {
        uiState.value = uiState.value.copy(tabs = manyTabs, activeTabId = "tab20")
        render()
        scrollStripToTheStart()
        composeRule.mainClock.autoAdvance = false

        changeStateWithoutFrames { it.copy(tabs = manyTabs + newTab, backgroundOpenedTabId = "new") }
        // One frame starts the reveal; the strip's own list is not laid out with the new tab yet.
        composeRule.mainClock.advanceTimeByFrame()
        assertThat(listState.layoutInfo.totalItemsCount).isEqualTo(manyTabs.size)
        // Switched from the tab grid: the strip does not centre the tab then, which would hide a reveal's scroll.
        changeStateWithoutFrames { it.copy(activeTabId = "tab1", activeOverlay = OverlayType.TAB_GRID) }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertStripIsAtTheStart()
    }

    @Test
    fun aPillThatIsNotLaidOut_sitsBeforeTheNextItemAndTheMissingPills() {
        assertThat(pillSpanBefore(nextStartPx = 300f, missingCount = 0, pillWidthPx = 38f, spacingPx = 3f))
            .isEqualTo(259f to 297f)
        assertThat(pillSpanBefore(nextStartPx = 300f, missingCount = 2, pillWidthPx = 38f, spacingPx = 3f))
            .isEqualTo(177f to 215f)
    }

    @Test
    fun aPillThatIsNotLaidOut_sitsAfterThePreviousItemAndTheMissingPills() {
        assertThat(pillSpanAfter(previousEndPx = 300f, missingCount = 0, pillWidthPx = 38f, spacingPx = 3f))
            .isEqualTo(303f to 341f)
        assertThat(pillSpanAfter(previousEndPx = 300f, missingCount = 2, pillWidthPx = 38f, spacingPx = 3f))
            .isEqualTo(385f to 423f)
    }
}
