package com.jestk.browser.ui.navigation

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import coil.request.CachePolicy
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.domain.model.TabMediaInfo
import com.jestk.browser.domain.model.TabMediaProbe
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.TabMediaControl
import com.jestk.browser.ui.viewmodel.UnwatchTabMedia
import com.jestk.browser.ui.viewmodel.WatchTabMedia
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The mini-player at the bottom of the tab menu and the mute button, for a tab that plays audio. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabMenuMiniPlayerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private val active = Tab(id = "a", url = "https://example.com/a", title = "Active", isActive = true)
    private val other = Tab(id = "b", url = "https://other.test/x", title = "Other")

    private fun media(tabId: String = "b", canPrevious: Boolean = false, canNext: Boolean = true, duration: Double? = 240.0) =
        TabMediaInfo(
            tabId = tabId, isPlaying = true, isMuted = false, positionSeconds = 30.0, durationSeconds = duration,
            title = "Song", artist = "Band", artworkUrl = null, canPrevious = canPrevious, canNext = canNext,
        )

    private fun show(tab: Tab, info: TabMediaInfo?, expanded: Boolean = true) {
        val state = BrowserUiState(tabs = listOf(active, other), activeTabId = "a", tabMedia = TabMediaProbe(info?.tabId ?: tab.id, info))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val actions = tabMenuSiteActions(tab, state) { events += it }
                TabContextMenu(expanded = expanded, onDismissRequest = {}, onCloseTab = {}, onCopyUrl = {}, media = actions.media)
            }
        }
    }

    @Test
    fun noPlayerAndNoMuteForASilentTab() {
        show(other, null)
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_context_mute").assertDoesNotExist()
    }

    @Test
    fun playerOfAnotherTabIsNotShown() {
        show(other, media(tabId = "a"))
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()
    }

    @Test
    fun menuWatchesWhileOpenAndReleasesWhenClosed() {
        val open = androidx.compose.runtime.mutableStateOf(true)
        val state = BrowserUiState(tabs = listOf(active, other), activeTabId = "a")
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val actions = tabMenuSiteActions(other, state) { events += it }
                TabContextMenu(expanded = open.value, onDismissRequest = {}, onCloseTab = {}, onCopyUrl = {}, media = actions.media)
            }
        }
        assertThat(events).containsExactly(WatchTabMedia("b"))

        open.value = false
        composeRule.waitForIdle()

        assertThat(events).containsExactly(WatchTabMedia("b"), UnwatchTabMedia).inOrder()
    }

    @Test
    fun controlsActOnThatTab() {
        show(other, media())
        composeRule.onNodeWithTag("tab_media_play_pause").performClick()
        composeRule.onNodeWithTag("tab_media_next").performClick()
        composeRule.onNodeWithTag("tab_context_mute").performClick()

        assertThat(events).containsAtLeast(
            TabMediaControl("b", TabMediaCommand.SetPlaying(false)),
            TabMediaControl("b", TabMediaCommand.Next),
            TabMediaControl("b", TabMediaCommand.SetMuted(true)),
        )
    }

    @Test
    fun trackButtonsAreInertWhereTheSiteHasNone() {
        show(other, media(canPrevious = false, canNext = true))
        composeRule.onNodeWithTag("tab_media_previous").assertIsNotEnabled()
        composeRule.onNodeWithTag("tab_media_next").assertIsEnabled()

        composeRule.onNodeWithTag("tab_media_previous").performClick()
        assertThat(events.filterIsInstance<TabMediaControl>()).isEmpty()
    }

    @Test
    fun liveStreamHasNoSeekBar() {
        show(other, media(duration = null))
        composeRule.onNodeWithTag("tab_media_seek").assertDoesNotExist()
    }

    @Test
    fun tappingTheTrackOfABackgroundTabSwitchesToIt_theActiveTabStays() {
        show(other, media())
        composeRule.onNodeWithTag("tab_media_title", useUnmergedTree = true).performClick()
        assertThat(events).contains(BrowserUiEvent.SelectTab("b"))
    }

    @Test
    fun activeTabTrackTapDoesNothing() {
        show(active, media(tabId = "a"))
        composeRule.onNodeWithTag("tab_media_title", useUnmergedTree = true).performClick()
        assertThat(events.filterIsInstance<BrowserUiEvent.SelectTab>()).isEmpty()
    }

    @Test
    fun menuOpensOnlyOnceThePageHasAnswered_orAfterAShortWait() {
        val state = BrowserUiState(tabs = listOf(active, other), activeTabId = "a")
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val actions = tabMenuSiteActions(other, state) { events += it }
                TabContextMenu(expanded = true, onDismissRequest = {}, onCloseTab = {}, onCopyUrl = {}, media = actions.media)
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("tab_context_close").assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(300)
        composeRule.onNodeWithTag("tab_context_close").assertExists()
    }

    @Test
    fun menuOpensAtOnceWithThePlayerWhenTheAnswerIsThere() {
        composeRule.mainClock.autoAdvance = false
        show(other, media())
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.onNodeWithTag("tab_media_player").assertExists()
    }

    @Test
    fun artworkIsNotKeptOnDisk_theTabMayBeIncognito() {
        val request = artworkRequest(ApplicationProvider.getApplicationContext(), "https://x.test/a.png")
        assertThat(request.data).isEqualTo("https://x.test/a.png")
        assertThat(request.diskCachePolicy).isEqualTo(CachePolicy.DISABLED)
    }

    @Test
    fun noMuteButtonWhereTheWebViewCannotMuteATab() {
        show(other, media().copy(canMute = false))
        composeRule.onNodeWithTag("tab_media_player").assertExists()
        composeRule.onNodeWithTag("tab_context_mute").assertDoesNotExist()
    }

    @Test
    fun timeFormat() {
        assertThat(formatMediaTime(5.9)).isEqualTo("0:05")
        assertThat(formatMediaTime(251.0)).isEqualTo("4:11")
        assertThat(formatMediaTime(3723.0)).isEqualTo("1:02:03")
        assertThat(formatMediaTime(-3.0)).isEqualTo("0:00")
    }
}
