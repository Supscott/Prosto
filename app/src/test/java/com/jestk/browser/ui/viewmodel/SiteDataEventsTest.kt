package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SiteDataSize
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.SiteDataControls
import com.jestk.browser.ui.viewmodel.events.SiteDataEventHandler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

private val HOME = Workspace.DEFAULT_PERSONAL_ID
private val WORK = Workspace.DEFAULT_WORK_ID

@OptIn(ExperimentalCoroutinesApi::class)
class SiteDataEventsTest {
    private class FakeControls(
        override val isPerWorkspace: Boolean = true,
    ) : SiteDataControls {
        val cleared = mutableListOf<List<Any>>()
        var bytes = 100L
        val gate = CompletableDeferred<Unit>()

        override suspend fun sizes(profileNames: List<String>) = profileNames.associateWith { SiteDataSize(bytes, bytes) }

        override suspend fun clear(
            profileName: String,
            siteData: Boolean,
            cache: Boolean,
            tabIds: List<String>,
        ) {
            cleared += listOf(profileName, siteData, cache, tabIds)
            gate.await()
            bytes = 0
        }
    }

    private var state =
        BrowserUiState(
            allTabs =
                listOf(
                    Tab(id = "home", url = "https://a.com/", title = "", workspaceId = HOME),
                    Tab(id = "work", url = "https://a.com/", title = "", workspaceId = WORK),
                    Tab(id = "secret", url = "https://a.com/", title = "", workspaceId = WORK, isIncognito = true),
                ),
        )

    private fun TestScope.handler(controls: SiteDataControls) = SiteDataEventHandler(controls, { state }, { state = it(state) }, this)

    @Test
    fun theSizesOfEveryWorkspaceAreRead() =
        runTest {
            handler(FakeControls()).handle(LoadSiteData)
            advanceUntilIdle()

            assertThat(state.siteData.sizes).containsExactly(HOME, SiteDataSize(100, 100), WORK, SiteDataSize(100, 100))
        }

    @Test
    fun clearingAWorkspaceTouchesItsOwnTabsAndReadsTheSizesAgain() =
        runTest {
            val controls = FakeControls()
            val handler = handler(controls)

            handler.handle(ClearSiteData(WORK, siteData = true, cache = false))
            advanceUntilIdle()
            handler.handle(ClearSiteData(WORK, siteData = true, cache = false))

            assertThat(state.siteData.clearing).containsExactly(WORK)
            assertThat(controls.cleared).containsExactly(listOf(WORK, true, false, listOf("work")))

            controls.gate.complete(Unit)
            advanceUntilIdle()

            assertThat(state.siteData.clearing).isEmpty()
            assertThat(state.siteData.sizes?.get(WORK)).isEqualTo(SiteDataSize(0, 0))
        }

    @Test
    fun theSharedStoreReloadsTheTabsOfEveryWorkspaceButNoUnloadedIncognitoOne() =
        runTest {
            val controls = FakeControls(isPerWorkspace = false).apply { gate.complete(Unit) }

            handler(controls).handle(ClearSiteData("", siteData = true, cache = true))
            advanceUntilIdle()

            assertThat(controls.cleared.single().last()).isEqualTo(listOf("home", "work"))
            assertThat(state.siteData.sizes?.keys).containsExactly("")
        }
}
