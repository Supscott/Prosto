package com.jestk.browser.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import coil.request.CachePolicy
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DockAudio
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

/**
 * A tab with audio: the dock's player button with its mini-player ([DockAudioButton], APP-621) and the Mute button of
 * the tab menu.
 */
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

    private fun showMenu(tab: Tab, info: TabMediaInfo?) {
        val state = BrowserUiState(tabs = listOf(active, other), activeTabId = "a", tabMedia = TabMediaProbe(info?.tabId ?: tab.id, info))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val actions = tabMenuSiteActions(tab, state) { events += it }
                TabContextMenu(expanded = true, onDismissRequest = {}, onCloseTab = {}, onCopyUrl = {}, media = actions.media)
            }
        }
    }

    private var state by mutableStateOf(BrowserUiState())

    private fun showButton(audio: DockAudio?, info: TabMediaInfo? = null) {
        state =
            BrowserUiState(
                tabs = listOf(active, other),
                activeTabId = "a",
                dockAudio = audio,
                tabMedia = info?.let { TabMediaProbe(it.tabId, it) },
            )
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                DockAudioButton(state, { events += it })
            }
        }
    }

    private fun openPlayer(info: TabMediaInfo) {
        showButton(DockAudio(info.tabId, info.isPlaying), info)
        composeRule.onNodeWithTag("dock_audio_button").performClick()
    }

    @Test
    fun noButtonWithoutAudio() {
        showButton(audio = null)
        composeRule.onNodeWithTag("dock_audio_button").assertDoesNotExist()
    }

    @Test
    fun theButtonOpensThePlayer_whichWatchesWhileOpen() {
        showButton(DockAudio("b", isPlaying = true))
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()

        composeRule.onNodeWithTag("dock_audio_button").performClick()
        composeRule.waitForIdle()
        assertThat(events).containsExactly(WatchTabMedia("b", holdPaused = true))

        state = state.copy(tabMedia = TabMediaProbe("b", media()))
        composeRule.onNodeWithTag("tab_media_player").assertExists()

        // The media is gone: the popup closes and the page is left alone.
        state = state.copy(tabMedia = TabMediaProbe("b", null))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()
        assertThat(events).containsExactly(WatchTabMedia("b", holdPaused = true), UnwatchTabMedia).inOrder()
    }

    @Test
    fun buttonGone_playerGone_andTheNextButtonOpensNothing() {
        openPlayer(media())

        state = state.copy(dockAudio = null)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()

        state = state.copy(dockAudio = DockAudio("b", isPlaying = true))
        composeRule.onNodeWithTag("dock_audio_button").assertExists()
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()
    }

    @Test
    fun thePlayerKeepsItsTab_whenAnotherStartsToPlay() {
        openPlayer(media())

        state = state.copy(dockAudio = DockAudio("a", isPlaying = true))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_media_player").assertExists()
        assertThat(events).containsExactly(WatchTabMedia("b", holdPaused = true))
    }

    @Test
    fun thePopupUnfoldsFromHalfItsHeight_atItsFullWidth() {
        showButton(DockAudio("b", isPlaying = false), media())
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithTag("dock_audio_button").performClick()
        // The popup is its own window and takes a few frames to show up: measure the first one it is in.
        var frames = 0
        while (composeRule.onAllNodesWithTag("tab_media_player").fetchSemanticsNodes().isEmpty() && frames++ < 10) {
            composeRule.mainClock.advanceTimeByFrame()
        }
        val first = composeRule.onNodeWithTag("tab_media_player").getBoundsInRoot()
        composeRule.mainClock.advanceTimeBy(300)
        val grown = composeRule.onNodeWithTag("tab_media_player").getBoundsInRoot()

        assertThat(first.width.value).isWithin(0.5f).of(grown.width.value)
        assertThat(first.height.value).isLessThan(grown.height.value * 0.75f)
    }

    @Test
    fun noPlayerInTheTabMenu() {
        showMenu(other, media())
        composeRule.onNodeWithTag("tab_media_player").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_context_mute").performClick()
        assertThat(events).contains(TabMediaControl("b", TabMediaCommand.SetMuted(true)))
    }

    @Test
    fun noMuteForASilentTab_orForAnotherTabsAudio() {
        showMenu(other, media(tabId = "a"))
        composeRule.onNodeWithTag("tab_context_mute").assertDoesNotExist()
    }

    @Test
    fun menuWatchesWhileOpenAndReleasesWhenClosed() {
        val open = mutableStateOf(true)
        val menuState = BrowserUiState(tabs = listOf(active, other), activeTabId = "a")
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                val actions = tabMenuSiteActions(other, menuState) { events += it }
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
        openPlayer(media())
        composeRule.onNodeWithTag("tab_media_play_pause").performClick()
        composeRule.onNodeWithTag("tab_media_next").performClick()

        assertThat(events).containsAtLeast(
            TabMediaControl("b", TabMediaCommand.SetPlaying(false)),
            TabMediaControl("b", TabMediaCommand.Next),
        )
    }

    @Test
    fun trackButtonsAreInertWhereTheSiteHasNone() {
        openPlayer(media(canPrevious = false, canNext = true))
        composeRule.onNodeWithTag("tab_media_previous").assertIsNotEnabled()
        composeRule.onNodeWithTag("tab_media_next").assertIsEnabled()

        composeRule.onNodeWithTag("tab_media_previous").performClick()
        assertThat(events.filterIsInstance<TabMediaControl>()).isEmpty()
    }

    @Test
    fun liveStreamHasNoSeekBar() {
        openPlayer(media(duration = null))
        composeRule.onNodeWithTag("tab_media_seek").assertDoesNotExist()
    }

    @Test
    fun tappingTheTrackOfABackgroundTabSwitchesToIt_theActiveTabStays() {
        openPlayer(media())
        composeRule.onNodeWithTag("tab_media_title", useUnmergedTree = true).performClick()
        assertThat(events).contains(BrowserUiEvent.SelectTab("b"))
    }

    @Test
    fun activeTabTrackTapDoesNothing() {
        openPlayer(media(tabId = "a"))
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
    fun menuOpensAtOnceWithMuteWhenTheAnswerIsThere() {
        composeRule.mainClock.autoAdvance = false
        showMenu(other, media())
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.onNodeWithTag("tab_context_mute").assertExists()
    }

    @Test
    fun artworkIsNotKeptOnDisk_theTabMayBeIncognito() {
        val request = artworkRequest(ApplicationProvider.getApplicationContext(), "https://x.test/a.png")
        assertThat(request.data).isEqualTo("https://x.test/a.png")
        assertThat(request.diskCachePolicy).isEqualTo(CachePolicy.DISABLED)
    }

    @Test
    fun noMuteButtonWhereTheWebViewCannotMuteATab() {
        showMenu(other, media().copy(canMute = false))
        composeRule.onNodeWithTag("tab_context_close").assertExists()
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
