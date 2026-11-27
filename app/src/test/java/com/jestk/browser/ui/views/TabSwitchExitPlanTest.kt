package com.jestk.browser.ui.views

import com.jestk.browser.domain.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabSwitchExitPlanTest {
    private fun tab(id: String, incognito: Boolean = false) = Tab(id = id, url = "https://$id.test", isIncognito = incognito)

    private val tabs = listOf(tab("a"), tab("b"), tab("c"))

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
        assertEquals(
            TabSwitchExitDirection.SlideRight,
            planTabSwitchExit("c", "a", tabs, tabs, "w", "w"),
        )
        assertEquals(
            TabSwitchExitDirection.SlideLeft,
            planTabSwitchExit("a", "c", tabs, tabs, "w", "w"),
        )
    }

    @Test
    fun closedOldTabHasNoAnimation() {
        val afterClose = tabs.filter { it.id != "b" }
        assertNull(planTabSwitchExit("b", "c", tabs, afterClose, "w", "w"))
    }

    @Test
    fun sameTabHasNoAnimation() {
        assertNull(planTabSwitchExit("a", "a", tabs, tabs, "w", "w"))
    }

    @Test
    fun workspaceChangeShrinksAndFadesInPlace() {
        val other = listOf(tab("x"), tab("y"))
        assertEquals(
            TabSwitchExitDirection.InPlace,
            planTabSwitchExit("a", "x", tabs, other, "w1", "w2"),
        )
    }

    @Test
    fun incognitoToNormalShrinksAndFadesInPlace() {
        val mixed = listOf(tab("a"), tab("p", incognito = true))
        assertEquals(
            TabSwitchExitDirection.InPlace,
            planTabSwitchExit("a", "p", mixed, mixed, "w", "w"),
        )
    }
}
