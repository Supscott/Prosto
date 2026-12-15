package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissDomainGroup
import com.jestk.browser.ui.viewmodel.DismissLastTabPrompt
import com.jestk.browser.ui.viewmodel.LastTabPrompt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The last tab pill and the folder chip used to stay until answered; now they go after the pill timeout (PRO-523). */
@RunWith(RobolectricTestRunner::class)
class PillHostsTimeoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var uiState by mutableStateOf(BrowserUiState())
    private val events = mutableListOf<BrowserUiEvent>()

    private fun setContent() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                LastTabPillHost(uiState, { events += it }, isBottomBarVisible = true, bottomOffset = 0.dp)
                DomainGroupSuggestionHost(uiState, { events += it }, isBottomBarVisible = true, bottomOffset = 0.dp)
            }
        }
    }

    private fun show(state: BrowserUiState) {
        composeRule.runOnUiThread {
            uiState = state
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun lastTabPillDismissesItselfAfterThePillTimeout() {
        setContent()
        show(
            BrowserUiState(
                tabs = listOf(Tab("old", url = "https://a.com"), Tab("new")),
                activeTabId = "new",
                lastTabPrompt = LastTabPrompt(previousTabId = "old", newTabId = "new"),
            ),
        )
        composeRule.mainClock.advanceTimeBy(PILL_TIMEOUT_MS - 300)
        assertThat(events).isEmpty()
        composeRule.mainClock.advanceTimeBy(600)
        assertThat(events).containsExactly(DismissLastTabPrompt)
    }

    @Test
    fun folderChipDismissesItselfAfterThePillTimeout() {
        setContent()
        val suggestion = DomainGroupSuggestion(Workspace.DEFAULT_PERSONAL_ID, "youtube.com", "Youtube", listOf("1", "2", "3"))
        show(BrowserUiState(domainGroupSuggestion = suggestion, activeTabId = "2"))
        composeRule.mainClock.advanceTimeBy(PILL_TIMEOUT_MS - 300)
        assertThat(events).isEmpty()
        composeRule.mainClock.advanceTimeBy(600)
        assertThat(events).containsExactly(DismissDomainGroup("youtube.com", 3))
    }

    @Test
    fun everyPillTimeoutIsFiveSeconds() {
        assertThat(PILL_TIMEOUT_MS).isEqualTo(5_000L)
        assertThat(FAVORITE_NOTICE_PILL_TIMEOUT_MS).isEqualTo(PILL_TIMEOUT_MS)
        assertThat(DOWNLOAD_FAILED_PILL_TIMEOUT_MS).isEqualTo(PILL_TIMEOUT_MS)
        assertThat(com.jestk.browser.ui.overlays.POPUP_BLOCKED_PILL_TIMEOUT_MS).isEqualTo(PILL_TIMEOUT_MS)
        assertThat(com.jestk.browser.ui.overlays.OPEN_IN_APP_EXCLUSION_PILL_TIMEOUT_MS).isEqualTo(PILL_TIMEOUT_MS)
    }
}
