package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FreezeTab
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Freeze tab" is offered only where unloading does something and loses nothing (PRO-415). */
@RunWith(RobolectricTestRunner::class)
class TabMenuFreezeTest {
    private val events = mutableListOf<BrowserUiEvent>()
    private val active = Tab(id = "active", url = "https://a.example", isActive = true)
    private val loaded = Tab(id = "loaded", url = "https://b.example")
    private val unloaded = Tab(id = "unloaded", url = "https://c.example")
    private val incognito = Tab(id = "incognito", url = "https://d.example", isIncognito = true)
    private val state = BrowserUiState(
        tabs = listOf(active, loaded, unloaded, incognito),
        activeTabId = active.id,
        loadedTabIds = setOf(active.id, loaded.id, incognito.id),
    )

    private fun freeze(tab: Tab) = tabMenuSiteActions(tab, state) { events += it }.onFreeze

    @Test
    fun loadedBackgroundTab_canBeFrozen() {
        freeze(loaded)!!.invoke()

        assertThat(events).containsExactly(FreezeTab(loaded.id))
    }

    @Test
    fun activeUnloadedAndIncognitoTabs_cannot() {
        assertThat(freeze(active)).isNull()
        assertThat(freeze(unloaded)).isNull()
        assertThat(freeze(incognito)).isNull()
    }

    @Test
    fun incognitoTab_cannotBePinnedToTheHomeScreen() {
        assertThat(tabMenuSiteActions(incognito, state) {}.onAddToHomeScreen).isNull()
    }

    @Test
    fun findInPage_isOfferedOnlyOnTheActiveTab() {
        assertThat(tabMenuSiteActions(active, state) {}.onFindInPage).isNotNull()
        assertThat(tabMenuSiteActions(loaded, state) {}.onFindInPage).isNull()
        assertThat(tabMenuSiteActions(incognito, state.copy(activeTabId = incognito.id)) {}.onFindInPage).isNotNull()
    }
}
