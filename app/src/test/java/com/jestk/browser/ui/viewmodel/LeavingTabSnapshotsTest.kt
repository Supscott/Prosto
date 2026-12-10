package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LeavingTabSnapshotsTest {
    private val tabs = listOf(Tab(id = "a", url = "https://a.example/"), Tab(id = "b", url = "https://b.example/"))
    private val onA = BrowserUiState(tabs = tabs, activeTabId = "a", activeOverlay = OverlayType.NONE)
    private val onB = onA.copy(activeTabId = "b")
    private val overview = onA.copy(activeOverlay = OverlayType.TAB_GRID)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun leavingATabCapturesItOnce() = runTest {
        val states = MutableStateFlow(onA)
        val captured = mutableListOf<String>()
        backgroundScope.launchLeavingTabSnapshots(states) { captured += it }

        states.value = onA.copy(isLoading = true)
        states.value = onB
        states.value = onB.copy(pageTitle = "B")

        assertThat(captured).containsExactly("a")
    }

    @Test
    fun openingTheOverviewCapturesAndSelectingFromItDoesNot() {
        assertThat(leftTabId(onA, overview)).isEqualTo("a")
        assertThat(leftTabId(overview, onB)).isNull()
    }

    @Test
    fun aClosedTabAndACoveredPageAreNotCaptured() {
        assertThat(leftTabId(onA, onB.copy(tabs = tabs.drop(1)))).isNull()
        assertThat(leftTabId(onA.copy(activeOverlay = OverlayType.HOME), onB)).isNull()
    }
}
