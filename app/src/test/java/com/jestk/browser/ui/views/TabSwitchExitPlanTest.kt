package com.jestk.browser.ui.views

import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.LastTabPrompt
import com.jestk.browser.domain.model.TabFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSwitchExitPlanTest {
    private fun tab(id: String, incognito: Boolean = false, folder: String? = null) =
        Tab(id = id, url = "https://$id.test", isIncognito = incognito, folderId = folder)

    private fun folder(id: String, collapsed: Boolean) = TabFolder(id = id, color = 0, isCollapsed = collapsed)

    private val tabs = listOf(tab("a"), tab("b"), tab("c"))
    private val none = emptyList<TabFolder>()

    private fun plan(
        old: String,
        new: String,
        oldTabs: List<Tab> = tabs,
        newTabs: List<Tab> = tabs,
        folders: List<TabFolder> = none,
        oldWorkspace: String = "w",
        newWorkspace: String = "w",
        exitRunning: Boolean = false,
        oldIsHome: Boolean = false,
        newIsHome: Boolean = false,
    ) = planTabSwitchExit(old, new, oldTabs, newTabs, folders, oldWorkspace, newWorkspace, exitRunning, oldIsHome, newIsHome)

    private fun homeTab(id: String) = Tab(id = id, url = "")

    @Test
    fun homeOpenedOnResumeIsNotAnAnimatedSwitch() {
        val prompt = LastTabPrompt(previousTabId = "a", newTabId = "h")
        assertTrue(isResumeSwitch(prompt, "a", "h"))
        assertFalse("no prompt: an ordinary switch", isResumeSwitch(null, "a", "h"))
        assertFalse("another tab left", isResumeSwitch(prompt, "b", "h"))
        assertFalse("Last tab pressed: the way back animates", isResumeSwitch(prompt, "h", "a"))
    }

    @Test
    fun homeToTabFollowsDockOrder() {
        val list = listOf(homeTab("h"), tab("a"), tab("b"))
        assertEquals(TabSwitchExitDirection.SlideLeft, plan("h", "a", oldTabs = list, newTabs = list, oldIsHome = true))
        assertEquals(TabSwitchExitDirection.SlideLeft, plan("h", "b", oldTabs = list, newTabs = list, oldIsHome = true))
    }

    @Test
    fun tabToHomeFollowsDockOrder() {
        val list = listOf(tab("a"), homeTab("h"), tab("b"))
        assertEquals(TabSwitchExitDirection.SlideLeft, plan("a", "h", oldTabs = list, newTabs = list, newIsHome = true))
        assertEquals(TabSwitchExitDirection.SlideRight, plan("b", "h", oldTabs = list, newTabs = list, newIsHome = true))
    }

    @Test
    fun pageKindTellsHomeSettingsAndWebViewApart() {
        assertEquals(TabSwitchPageKind.Home, tabSwitchPageKind(BrowserUiState(activeOverlay = OverlayType.HOME)))
        assertEquals(TabSwitchPageKind.Neutral, tabSwitchPageKind(BrowserUiState(activeOverlay = OverlayType.SETTINGS)))
        assertEquals(TabSwitchPageKind.Neutral, tabSwitchPageKind(BrowserUiState(activeOverlay = OverlayType.DOWNLOADS)))
        assertEquals(TabSwitchPageKind.Neutral, tabSwitchPageKind(BrowserUiState(activeOverlay = OverlayType.WORKSPACES)))
        val page = BrowserUiState(tabs = listOf(tab("a")), activeTabId = "a", currentUrl = "https://a.test")
        assertEquals(TabSwitchPageKind.WebView, tabSwitchPageKind(page))
    }

    @Test
    fun homeToHomeHasNoAnimation() {
        val list = listOf(homeTab("h1"), tab("a"), homeTab("h2"))
        assertNull(plan("h1", "h2", oldTabs = list, newTabs = list, oldIsHome = true, newIsHome = true))
    }

    @Test
    fun closedHomeTabHasNoAnimation() {
        val before = listOf(homeTab("h"), tab("a"))
        assertNull(plan("h", "a", oldTabs = before, newTabs = listOf(tab("a")), oldIsHome = true))
    }

    @Test
    fun homeToTabInAnotherWorkspaceShrinksInPlace() {
        val other = listOf(tab("x"))
        assertEquals(
            TabSwitchExitDirection.InPlace,
            plan("h", "x", oldTabs = listOf(homeTab("h")), newTabs = other, oldWorkspace = "w1", newWorkspace = "w2", oldIsHome = true),
        )
    }

    @Test
    fun cardStaysOpaqueUntilFadeStartThenFadesToZero() {
        assertEquals(1f, tabSwitchCardAlpha(0f), 0f)
        assertEquals(1f, tabSwitchCardAlpha(TabSwitchTransitionSpec.FADE_START), 0f)
        assertEquals(0.5f, tabSwitchCardAlpha(0.7f), 0.001f)
        assertEquals(0f, tabSwitchCardAlpha(1f), 0f)
    }

    @Test
    fun scrimFadesFromStartAlphaToZero() {
        assertEquals(0.35f, tabSwitchScrimAlpha(0f, 0.35f), 0f)
        assertEquals(0.175f, tabSwitchScrimAlpha(0.5f, 0.35f), 0.001f)
        assertEquals(0f, tabSwitchScrimAlpha(1f, 0.35f), 0f)
    }

    @Test
    fun pickedTabLeftOfOldPageLeavesToTheRight() {
        assertEquals(TabSwitchExitDirection.SlideRight, tabSwitchExitDirection(oldIndex = 2, newIndex = 0))
        assertEquals(1, TabSwitchExitDirection.SlideRight.sign)
    }

    @Test
    fun pickedTabRightOfOldPageLeavesToTheLeft() {
        assertEquals(TabSwitchExitDirection.SlideLeft, tabSwitchExitDirection(oldIndex = 0, newIndex = 1))
        assertEquals(-1, TabSwitchExitDirection.SlideLeft.sign)
    }

    @Test
    fun unknownOrEqualIndexStaysInPlace() {
        assertEquals(TabSwitchExitDirection.InPlace, tabSwitchExitDirection(-1, 1))
        assertEquals(TabSwitchExitDirection.InPlace, tabSwitchExitDirection(1, -1))
        assertEquals(TabSwitchExitDirection.InPlace, tabSwitchExitDirection(1, 1))
        assertEquals(0, TabSwitchExitDirection.InPlace.sign)
    }

    @Test
    fun planFollowsDockOrder() {
        assertEquals(TabSwitchExitDirection.SlideRight, plan("c", "a"))
        assertEquals(TabSwitchExitDirection.SlideLeft, plan("a", "c"))
    }

    @Test
    fun closedOldTabHasNoAnimation() {
        val afterClose = tabs.filter { it.id != "b" }
        assertNull(plan("b", "c", newTabs = afterClose))
    }

    @Test
    fun sameTabHasNoAnimation() {
        assertNull(plan("a", "a"))
    }

    @Test
    fun runningExitAnimationIsNotReplaced() {
        assertNull(plan("a", "c", exitRunning = true))
    }

    @Test
    fun workspaceChangeShrinksAndFadesInPlace() {
        val other = listOf(tab("x"), tab("y"))
        assertEquals(TabSwitchExitDirection.InPlace, plan("a", "x", newTabs = other, oldWorkspace = "w1", newWorkspace = "w2"))
    }

    @Test
    fun incognitoToNormalInTheSameWorkspaceShrinksAndFadesInPlace() {
        val mixed = listOf(tab("a"), tab("p", incognito = true))
        assertEquals(TabSwitchExitDirection.InPlace, plan("a", "p", oldTabs = mixed, newTabs = mixed))
    }

    @Test
    fun collapsedFolderMembersTakeTheFolderChipPosition() {
        // Dock: [a] [chip f (b, d collapsed)] [c]; list order is a, b, c, d.
        val list = listOf(tab("a"), tab("b", folder = "f"), tab("c"), tab("d", folder = "f"))
        val folders = listOf(folder("f", collapsed = true))
        assertEquals(0, dockPositionOf("a", list, folders))
        assertEquals(1, dockPositionOf("b", list, folders))
        assertEquals(1, dockPositionOf("d", list, folders))
        assertEquals(2, dockPositionOf("c", list, folders))
        // d (list index 3) to c (list index 2) is leftwards by list index but both sit past the chip:
        // c is right of the chip, so the old page leaves to the left.
        assertEquals(TabSwitchExitDirection.SlideLeft, plan("d", "c", oldTabs = list, newTabs = list, folders = folders))
        assertEquals(TabSwitchExitDirection.SlideRight, plan("c", "d", oldTabs = list, newTabs = list, folders = folders))
        // Two tabs of the same collapsed folder share a chip: no movement.
        assertEquals(TabSwitchExitDirection.InPlace, plan("b", "d", oldTabs = list, newTabs = list, folders = folders))
    }

    @Test
    fun expandedFolderMembersFollowDisplayedOrder() {
        // Dock: [a] [chip f] [b] [d] [c]: d sits left of c although d is last in the list.
        val list = listOf(tab("a"), tab("b", folder = "f"), tab("c"), tab("d", folder = "f"))
        val folders = listOf(folder("f", collapsed = false))
        assertEquals(TabSwitchExitDirection.SlideLeft, plan("d", "c", oldTabs = list, newTabs = list, folders = folders))
        assertEquals(TabSwitchExitDirection.SlideRight, plan("c", "d", oldTabs = list, newTabs = list, folders = folders))
    }
}
