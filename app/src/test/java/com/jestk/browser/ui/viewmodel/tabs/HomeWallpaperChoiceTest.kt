package com.jestk.browser.ui.viewmodel.tabs

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.domain.model.WorkspaceHomeData
import com.jestk.browser.ui.overlays.homePreviewState
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test

/** APP-604: the update that shows a Home tab also gives it its photo. */
class HomeWallpaperChoiceTest {
    private val workspace = Workspace.DEFAULT_PERSONAL.copy(wallpapers = listOf("a.dark.webp", "b.light.webp"))
    private val page = Tab(id = "page", url = "https://example.com/")
    private val state =
        BrowserUiState(
            workspaces = listOf(workspace, Workspace.DEFAULT_WORK),
            tabs = listOf(page),
            activeTabId = "page",
            currentUrl = page.url,
        )

    private fun BrowserUiState.showingHome(id: String) =
        copy(
            tabs = tabs.filter { it.id != id } + Tab(id = id, url = ""),
            activeTabId = id,
            currentUrl = "",
            activeOverlay = OverlayType.HOME,
        )

    @Test
    fun aNewHomeTabTakesThePhotoTheCursorPointsTo() {
        val shown = state.showingHome("h1").withHomeWallpaper()

        assertThat(shown.activeHomeWallpaper).isEqualTo("a.dark.webp")
        assertThat(shown.activeWorkspace?.wallpaperCursor).isEqualTo(1)
    }

    @Test
    fun homeTabsTakeThePhotosInTurnAndTheListGoesRound() {
        val photos =
            listOf("h1", "h2", "h3").runningFold(state) { it, id -> it.showingHome(id).withHomeWallpaper() }
                .drop(1).map { it.activeHomeWallpaper }

        assertThat(photos).containsExactly("a.dark.webp", "b.light.webp", "a.dark.webp").inOrder()
    }

    @Test
    fun aTabKeepsItsPhoto() {
        val shown = state.showingHome("h1").withHomeWallpaper()

        assertThat(shown.withHomeWallpaper()).isSameInstanceAs(shown)
        assertThat(shown.showingHome("h2").withHomeWallpaper().showingHome("h1").withHomeWallpaper().activeHomeWallpaper)
            .isEqualTo("a.dark.webp")
    }

    @Test
    fun aPhotoRemovedFromTheWorkspaceIsReplaced() {
        val shown = state.showingHome("h1").withHomeWallpaper()
        val without = shown.copy(workspaces = listOf(shown.activeWorkspace!!.copy(wallpapers = listOf("b.light.webp"))))

        assertThat(without.activeHomeWallpaper).isNull()
        assertThat(without.withHomeWallpaper().activeHomeWallpaper).isEqualTo("b.light.webp")
    }

    @Test
    fun aNewTabUnderTheSearchPageTakesOneToo() {
        val search = state.showingHome("h1").copy(activeOverlay = OverlayType.SEARCH)

        assertThat(search.withHomeWallpaper().activeHomeWallpaper).isEqualTo("a.dark.webp")
    }

    @Test
    fun aPageAWorkspaceWithoutPhotosAndATabOfAnotherWorkspaceTakeNone() {
        val noPhotos = state.showingHome("h1").copy(workspaces = Workspace.DEFAULT_WORKSPACES)
        val foreign = state.showingHome("h1").let { home ->
            home.copy(tabs = home.tabs.map { it.copy(workspaceId = Workspace.DEFAULT_WORK_ID) })
        }

        listOf(state, noPhotos, foreign).forEach { assertThat(it.withHomeWallpaper()).isSameInstanceAs(it) }
    }

    @Test
    fun aRetriedUpdateMovesTheSavedCursorOnce() {
        val saved = mutableListOf<Int>()
        var current = state
        val update =
            withHomeWallpaperChoice(
                // MutableStateFlow.update runs the change again when another thread wrote in between.
                updateUiState = { change ->
                    change(current)
                    current = change(current)
                },
                onTaken = { saved += it.wallpaperCursor },
            )

        update { it.showingHome("h1") }
        update { it.copy(pageTitle = "") }

        assertThat(current.activeHomeWallpaper).isEqualTo("a.dark.webp")
        assertThat(saved).containsExactly(1)
    }

    @Test
    fun thePhotosKeptReadyAreTheShownOneTheNextOneAndThoseOfOtherHomeTabs() {
        val names = List(4) { "$it.webp" }
        val shown =
            state.copy(
                workspaces = listOf(workspace.copy(wallpapers = names, wallpaperCursor = 2)),
                homeWallpapers = mapOf("h1" to "0.webp", "h2" to "1.webp", "page" to "3.webp"),
            ).showingHome("h2").showingHome("h1")

        assertThat(shown.wallpapersToKeepReady(limit = 4)).containsExactly("0.webp", "2.webp", "1.webp").inOrder()
        assertThat(shown.wallpapersToKeepReady(limit = 2)).containsExactly("0.webp", "2.webp").inOrder()
        assertThat(state.wallpapersToKeepReady(limit = 4)).containsExactly("a.dark.webp")
    }

    @Test
    fun thePhotosOnTheCardsOfOtherWorkspacesAreKeptReadyLast() {
        val work = Workspace.DEFAULT_WORK.copy(wallpapers = listOf("w0.webp", "w1.webp"), wallpaperCursor = 1)
        val shown = state.copy(workspaces = listOf(workspace, work)).showingHome("h1").withHomeWallpaper()

        assertThat(shown.wallpapersToKeepReady(limit = 4)).containsExactly("a.dark.webp", "b.light.webp", "w1.webp").inOrder()

        val withPage = shown.copy(allTabs = shown.tabs + page.copy(id = "w", workspaceId = work.id))
        assertThat(withPage.wallpapersToKeepReady(limit = 4)).doesNotContain("w1.webp")
    }

    /** APP-616: what the card of a workspace shows before it is opened is what opening it shows. */
    @Test
    fun theCardOfAWorkspaceShowsThePhotoItsHomeOpensWith() {
        val work = Workspace.DEFAULT_WORK.copy(wallpapers = listOf("w0.dark.webp", "w1.light.webp"), wallpaperCursor = 1)
        val home = Tab(id = "w", url = "", workspaceId = work.id)
        val before =
            state.copy(
                workspaces = listOf(workspace, work),
                allTabs = listOf(page, home),
                frequentSites = listOf("personal.example"),
                workspaceHomeData = mapOf(work.id to WorkspaceHomeData(frequentSites = listOf("work.example"))),
            )

        val card = before.homePreviewState(work.id)
        val opened = before.copy(activeWorkspaceId = work.id, tabs = listOf(home), allTabs = listOf(page, home)).showingWork().withHomeWallpaper()

        assertThat(card.activeHomeWallpaper).isEqualTo("w1.light.webp")
        assertThat(opened.activeHomeWallpaper).isEqualTo(card.activeHomeWallpaper)
        assertThat(card.frequentSites).containsExactly("work.example")

        // Once it had a photo, the card keeps it; the cursor has moved on.
        assertThat(opened.copy(activeWorkspaceId = workspace.id).homePreviewState(work.id).activeHomeWallpaper).isEqualTo("w1.light.webp")
    }

    private fun BrowserUiState.showingWork() = copy(activeTabId = "w", currentUrl = "", activeOverlay = OverlayType.HOME)
}
