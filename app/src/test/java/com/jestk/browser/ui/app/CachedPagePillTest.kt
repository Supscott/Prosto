package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.viewmodel.cachedPageTabId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The notices that what is on screen is not the live page. */
@RunWith(RobolectricTestRunner::class)
class CachedPagePillTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val url = "https://example.com/news"
    private val tab = Tab(id = "a", url = url, title = "News", snapshotPath = "/missing.jpg", workspaceId = "w")
    private val cached = BrowserUiState(tabs = listOf(tab), activeTabId = "a", currentUrl = url, cachedPageUrls = mapOf("a" to url))
    private val events = mutableListOf<BrowserUiEvent>()
    private var uiState by mutableStateOf(BrowserUiState())

    private fun setContent(state: BrowserUiState) {
        uiState = state
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) { CachedPagePillHost(uiState) { events += it } }
        }
    }

    private fun text(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    @Test
    fun cachedCopyOffersAReload() {
        setContent(cached)
        composeRule.onNodeWithText(text(R.string.cached_page_reload)).performClick()
        assertThat(events).containsExactly(ReloadTab("a"))
    }

    @Test
    fun anotherAddressInTheTabEndsTheNotice() {
        assertThat(cached.cachedPageTabId).isEqualTo("a")
        assertThat(cached.copy(currentUrl = "$url/2").cachedPageTabId).isNull()
    }

    @Test
    fun aSnapshotIsNamedOnlyWhenTheLoadIsSlow() {
        composeRule.mainClock.autoAdvance = false
        setContent(BrowserUiState(tabs = listOf(tab), activeTabId = "a", awaitingFirstPaintTabIds = setOf("a")))
        composeRule.mainClock.advanceTimeBy(SNAPSHOT_NOTICE_DELAY_MS - 200)
        composeRule.onNodeWithTag("snapshot_pill").assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.onNodeWithTag("snapshot_pill").assertExists()
    }
}
