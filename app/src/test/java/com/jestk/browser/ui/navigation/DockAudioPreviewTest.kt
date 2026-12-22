package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.DockAudio
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabMediaInfo
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** APP-621: the dock with the player button and the mini-player it opens; light, dark and a larger font. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DockAudioPreviewTest {
    private val song =
        TabMediaInfo(
            tabId = "1",
            isPlaying = true,
            isMuted = false,
            positionSeconds = 83.0,
            durationSeconds = 251.0,
            title = "A rather long track title that does not fit the menu width",
            artist = "Some Band",
            artworkUrl = null,
            canPrevious = false,
            canNext = true,
        )

    @Composable
    private fun Frame(mode: ThemeMode, info: TabMediaInfo, fontScale: Float = 1f) {
        val base = LocalDensity.current
        JestkBrowserTheme(themeMode = mode) {
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                Column(
                    modifier = Modifier.width(393.dp).background(MaterialTheme.colorScheme.surface).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    GroupedMenu(elevation = 0.dp, modifier = Modifier.width(ACTION_MENU_MAX_WIDTH)) {
                        group { TabMenuMiniPlayer(TabMenuMedia(info = info, fallbackTitle = "Page title"), info) }
                    }
                    UnifiedBottomBar(
                        uiState =
                            BrowserUiState(
                                currentUrl = "https://music.example.com",
                                pageTitle = "Music",
                                tabs =
                                    listOf(
                                        Tab(id = "1", url = "https://music.example.com", title = "Music", isActive = true),
                                        Tab(id = "2", url = "https://duckduckgo.com", title = "DuckDuckGo"),
                                        Tab(id = "3", url = "https://wikipedia.org", title = "Wikipedia"),
                                    ),
                                activeTabId = "1",
                                dockAudio = DockAudio("1", info.isPlaying),
                            ),
                        onEvent = {},
                    )
                }
            }
        }
    }

    @Test
    fun renderDockAudioPreview() {
        renderComposePreview("dock_audio_preview.png", width = 2358, height = 800) {
            Row(modifier = Modifier.fillMaxSize()) {
                Frame(ThemeMode.LIGHT, song)
                Frame(ThemeMode.DARK, song.copy(isPlaying = false, title = "Short", canPrevious = true))
                Frame(ThemeMode.LIGHT, song.copy(durationSeconds = null, artist = null), fontScale = 1.3f)
            }
        }
    }
}
