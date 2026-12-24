package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.app.AppNotificationPills
import com.jestk.browser.ui.app.pillLiftPx
import com.jestk.browser.ui.app.DockHost
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetDockOptions
import com.jestk.browser.ui.viewmodel.SetPreviewsOffNotice
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import com.jestk.browser.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The cards over the raised dock with a finger resting on one (PRO-574): tabs without a snapshot, Home, a folder. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h600dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabPreviewCardsPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<BrowserUiEvent>()
    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private fun state(layout: DockLayout = DockLayout.TAB_PILL, options: DockOptions = DockOptions(showPreviews = true)) =
        BrowserUiState(
            tabs = listOf(
                Tab(id = "home"),
                Tab(id = "git", url = "https://github.com", title = "GitHub: where the world builds software", themeColor = 0xFF1F2328.toInt()),
                Tab(id = "hn", url = "https://news.ycombinator.com", title = "Hacker News", themeColor = 0xFFFF6600.toInt()),
                Tab(id = "in", url = "https://habr.com", title = "Habr", folderId = "f"),
                Tab(id = "wiki", url = "https://wikipedia.org", title = "Wikipedia"),
            ),
            folders = listOf(TabFolder(id = "f", title = "", color = 0xFF10B981.toInt(), isCollapsed = true)),
            activeTabId = "wiki",
            currentUrl = "https://wikipedia.org",
            pageTitle = "Wikipedia",
            isMenuExpanded = true,
            settings = BrowserSettings(dockLayout = layout, dockOptions = options),
        )

    private fun show(state: BrowserUiState, isDark: Boolean = false, fontScale: Float = 1f) = showChanging(isDark, fontScale) { state }

    private fun showChanging(isDark: Boolean = false, fontScale: Float = 1f, currentState: () -> BrowserUiState) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
                LocalVibrationFeedback provides vibration,
            ) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                        val state = currentState()
                        val sheet = rememberDockSheetState()
                        val density = LocalDensity.current
                        DockHost(state, { events += it }, isShown = true, workspaceSwitcher = rememberWorkspaceSwitcherState(), pagePressCount = { 0 }, sheet = sheet)
                        AppNotificationPills(state, { events += it }, isBottomBarVisible = true, dockLiftPx = { density.pillLiftPx(sheet, state.settings.dockOptions.showPreviews) })
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun holdOn(tabId: String) {
        composeRule.onNodeWithTag("tab_preview_$tabId").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(PREVIEW_HOLD_MILLIS + 1_000)
        composeRule.waitForIdle()
    }

    private fun capture(fileName: String) {
        val screen = composeRule.activity.resources.displayMetrics
        composeRule.capturePreview(fileName, cropWidthPx = screen.widthPixels, cropHeightPx = screen.heightPixels)
    }

    @Test
    fun light() {
        show(state())
        holdOn("hn")
        capture("tab_previews_light.png")
    }

    @Test
    fun darkLargeFont() {
        show(state(), isDark = true, fontScale = 1.3f)
        holdOn("git")
        capture("tab_previews_dark_font13.png")
    }

    @Test
    fun topDock() {
        show(state(DockLayout.DOCK_TOP))
        holdOn("hn")
        capture("tab_previews_top.png")
    }

    @Test
    fun theRaisedCapsuleHoldsTheCardsAndTheActiveTabIsACircle() {
        show(state())

        val room = composeRule.onNodeWithTag("dock_preview_room").getUnclippedBoundsInRoot()
        val card = composeRule.onNodeWithTag("tab_preview_wiki").getUnclippedBoundsInRoot()
        val active = composeRule.onNodeWithTag("tab_wiki").getUnclippedBoundsInRoot()

        assertThat((card.top - room.top).value).isWithin(0.7f).of(8f)
        assertThat((card.right - card.left).value).isWithin(0.7f).of(40f)
        assertThat((active.right - active.left).value).isWithin(0.7f).of(40f)
    }

    @Test
    fun pulledTowardsTheWorkspaces_theCardsStayOut() {
        show(state())
        fun roomHeight() =
            composeRule.onNodeWithTag("dock_preview_room").getUnclippedBoundsInRoot().let { (it.bottom - it.top).value }
        val atMenu = roomHeight()

        composeRule.onNodeWithTag("dock_bar").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -12.dp.toPx())) }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.dock_pull_more)).assertIsDisplayed()
        assertThat(roomHeight()).isWithin(0.7f).of(atMenu)
    }

    @Test
    fun atRestWithTheOffButton() {
        show(state())
        capture("tab_previews_rest.png")
    }

    @Test
    fun theButtonStandsRightAfterTheLastCardWhileTheStripHasRoom() {
        show(state().let { s -> s.copy(tabs = s.tabs.filter { it.id == "hn" || it.id == "wiki" }, folders = emptyList()) })
        capture("tab_previews_few.png")

        val card = composeRule.onNodeWithTag("tab_preview_wiki").getUnclippedBoundsInRoot()
        val button = composeRule.onNodeWithTag("tab_previews_off").getUnclippedBoundsInRoot()

        assertThat((button.left - card.right).value).isWithin(0.7f).of(8f)
        assertThat((button.top - card.top).value).isWithin(0.7f).of(0f)
        composeRule.onNodeWithTag("tab_previews_off").assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun theButtonTurnsThePreviewsOffAndSaysWhereToTurnThemOn() {
        show(state())
        events.clear()

        composeRule.onNodeWithTag("tab_previews_off").assertIsDisplayed().performClick()

        assertThat(events).containsExactly(SetDockOptions(DockOptions(showPreviews = false)), SetPreviewsOffNotice(true)).inOrder()
    }

    @Test
    fun theNoticeStandsOverTheRaisedDock() {
        composeRule.mainClock.autoAdvance = false
        show(state(options = DockOptions(showPreviews = false)).copy(isPreviewsOffNoticeShown = true), fontScale = 1.15f)
        composeRule.mainClock.advanceTimeBy(1_500)

        val pill = composeRule.onNodeWithTag("previews_off_pill").assertIsDisplayed().getUnclippedBoundsInRoot()
        val dock = composeRule.onNodeWithTag("dock_bar").getUnclippedBoundsInRoot()
        // The panel reaches 18dp past the capsule.
        assertThat((dock.top - pill.bottom).value).isAtLeast(18f)
        capture("tab_previews_off_notice.png")
    }

    @Test
    fun everyNoticeStandsOverTheRaisedDockAndItsCards() {
        composeRule.mainClock.autoAdvance = false
        show(
            state().copy(showUndoTabCloseSnackbar = true, recentlyClosedTab = Tab(id = "gone", url = "https://example.org", title = "Closed page")),
            fontScale = 1.15f,
        )
        composeRule.mainClock.advanceTimeBy(1_500)

        val pill = composeRule.onNodeWithText("Closed page", substring = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val card = composeRule.onNodeWithTag("tab_preview_hn").getUnclippedBoundsInRoot()
        capture("tab_previews_undo_notice.png")
        assertThat((card.top - pill.bottom).value).isAtLeast(0f)
    }

    @Test
    fun underATopDockTheButtonIsLevelWithTheCardsFarEnd() {
        show(state(DockLayout.DOCK_TOP))

        val card = composeRule.onNodeWithTag("tab_preview_wiki").getUnclippedBoundsInRoot()
        val button = composeRule.onNodeWithTag("tab_previews_off").getUnclippedBoundsInRoot()
        assertThat((button.bottom - card.bottom).value).isWithin(0.7f).of(0f)
    }

    private fun fullState(options: DockOptions = DockOptions(showPreviews = true)) =
        state(options = options).let { s ->
            s.copy(tabs = s.tabs + List(8) { Tab(id = "t$it", url = "https://example.com/$it", title = "Page $it", themeColor = 0xFF336699.toInt()) })
        }

    private fun offButtonCenter() = centerOf("tab_previews_off")

    private fun centerOf(tag: String) = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot().let { (it.left + it.right).value / 2f }

    @Test
    fun overAFullDockTheButtonStaysOverSearchOnAScroll() {
        show(fullState())
        val search = composeRule.onNodeWithTag("dock_search_button").getUnclippedBoundsInRoot()
        val places = mutableListOf(offButtonCenter())
        repeat(12) { step ->
            // To the one end and then to the other.
            scrollStrip(if (step < 6) -60f else 90f)
            places += offButtonCenter()
        }
        capture("tab_previews_full.png")

        places.forEach { assertThat(it).isWithin(0.7f).of((search.left + search.right).value / 2f) }
    }

    @Test
    fun overAFullDockWithoutSearchTheButtonStaysOverThePlusInsideTheCapsule() {
        show(fullState(DockOptions(showSearchButton = false, showPreviews = true)))
        capture("tab_previews_full_no_search.png")

        assertThat(offButtonCenter()).isWithin(0.7f).of(centerOf("dock_add_tab_button"))
    }

    @Test
    fun overAFullDockWithTheTabsButtonAloneTheButtonStaysOverIt() {
        show(fullState(DockOptions(showSearchButton = false, showTabsButton = true, showPreviews = true)))
        capture("tab_previews_full_tabs_button.png")

        assertThat(offButtonCenter()).isWithin(0.7f).of(centerOf("dock_tabs_button"))
    }

    @Test
    fun withoutSearchTheButtonStaysInsideTheCapsuleForAnyNumberOfTabs() {
        val all = fullState(DockOptions(showSearchButton = false, showPreviews = true)).copy(folders = emptyList())
        val shown = mutableStateOf(all)
        showChanging { shown.value }

        for (count in 1..all.tabs.size) {
            shown.value = all.copy(tabs = all.tabs.take(count), activeTabId = "home")
            composeRule.waitForIdle()
            val dock = composeRule.onNodeWithTag("dock_preview_room").getUnclippedBoundsInRoot()
            val button = composeRule.onNodeWithTag("tab_previews_off").getUnclippedBoundsInRoot()
            assertThat((dock.right - button.right).value).isAtLeast(9f)
        }
    }

    @Test
    fun theEdgeCardsFadeLikeTheDockItself() {
        show(fullState())
        scrollStrip(-200f)
        composeRule.onNodeWithTag("dock_capsule").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(-9 * density, 0f)) }
        }
        composeRule.waitForIdle()
        capture("tab_previews_edge_fade.png")
    }

    private fun scrollStrip(dp: Float) {
        composeRule.onNodeWithTag("dock_capsule").performTouchInput {
            swipe(center, center.copy(x = center.x + dp * density), durationMillis = 300)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun aSlowSwipeOnACardMovesTheStripAsFarAsTheFinger() {
        show(fullState())
        val before = tabLeft("wiki")!!

        val card = composeRule.onNodeWithTag("tab_preview_wiki")
        card.performTouchInput { down(center) }
        // A frame between the steps: tabs scroll into the strip meanwhile, and the card has to outlive that.
        repeat(10) {
            card.performTouchInput { moveBy(Offset(-10 * density, 0f)) }
            composeRule.waitForIdle()
        }
        // A last step unlike the others: Compose drops a move that leaves a finger where it was on the card,
        // and here the card keeps exact step with it.
        card.performTouchInput { moveBy(Offset(-3 * density, 0f)) }
        // Rest before lifting: no momentum, only the finger's own way.
        card.performTouchInput {
            repeat(5) { move(delayMillis = 100) }
            up()
        }
        composeRule.waitForIdle()

        // The first 20 dp only tell the swipe from a tap (the slop here is 16 dp).
        assertThat(before - tabLeft("wiki")!!).isWithin(6f).of(83f)
        assertThat(events).isEmpty()
    }

    @Test
    fun aQuickSwipeOnACardRunsOnAfterTheFinger() {
        show(fullState())
        val before = tabLeft("wiki")!!

        composeRule.onNodeWithTag("tab_preview_wiki").performTouchInput {
            swipe(center, center.copy(x = center.x - 60 * density), durationMillis = 80)
        }
        composeRule.waitForIdle()

        // Gone from the strip, or further than the finger went.
        assertThat(before - (tabLeft("wiki") ?: -1_000f)).isGreaterThan(80f)
    }

    /** Left of the tab's circle, in dp; null once the strip no longer shows it. */
    private fun tabLeft(id: String): Float? =
        composeRule.onAllNodesWithTag("tab_$id", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
            ?.let { it.boundsInRoot.left / composeRule.density.density }

    @Test
    fun turnedOffThereAreNeitherCardsNorTheButton() {
        show(state(options = DockOptions(showPreviews = false)))

        composeRule.onNodeWithTag("tab_preview_hn").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_previews_off").assertDoesNotExist()
    }

    @Test
    fun restingOnACardNamesItAndLiftingTheFingerOpensNothing() {
        show(state())
        events.clear()

        holdOn("hn")
        composeRule.onNodeWithTag("tab_preview_label").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_preview_hn").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_preview_label").assertDoesNotExist()
        assertThat(events).isEmpty()
    }
}
