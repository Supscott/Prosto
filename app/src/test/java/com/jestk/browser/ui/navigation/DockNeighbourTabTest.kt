package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import org.junit.Test

class DockNeighbourTabTest {
    private fun tab(id: String, folderId: String? = null) =
        Tab(id = id, url = "https://$id.example", title = id, folderId = folderId)

    private fun folder(isCollapsed: Boolean) = TabFolder(id = "f", title = "F", color = 0, isCollapsed = isCollapsed)

    // The folder's second tab stands after "b" in the list but next to "a" in the dock.
    private val tabs = listOf(tab("a", "f"), tab("b"), tab("c", "f"), tab("d"))

    private fun next(id: String, step: Int, isCollapsed: Boolean = false) =
        dockNeighbourTab(tabs, listOf(folder(isCollapsed)), id, step)?.id

    @Test
    fun followsTheOrderOfTheDock() {
        assertThat(next("a", 1)).isEqualTo("c")
        assertThat(next("c", 1)).isEqualTo("b")
        assertThat(next("b", -1)).isEqualTo("c")
    }

    @Test
    fun stopsAtTheEnds() {
        assertThat(next("a", -1)).isNull()
        assertThat(next("d", 1)).isNull()
    }

    @Test
    fun passesOverACollapsedFolder() {
        assertThat(next("b", -1, isCollapsed = true)).isNull()
        assertThat(next("a", 1, isCollapsed = true)).isEqualTo("b")
    }
}
