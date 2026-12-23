package com.jestk.browser.ui.app

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.ResolvedBarColors
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.rememberPageViewportPadding
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A window without a dock takes the screen in one step: nothing of the browser shrinks or fades out on it (APP-655). */
@RunWith(RobolectricTestRunner::class)
class SimpleWindowChromeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val browser =
        BrowserUiState(
            tabs = listOf(Tab(id = "a", url = "https://a.test/", themeColor = Color.BLUE)),
            activeTabId = "a",
            currentUrl = "https://a.test/",
        )

    @Test
    fun theRoomOfTheDockAndItsColoursGoAtOnce() {
        var uiState by mutableStateOf(browser)
        var room = DockChrome.None
        lateinit var colors: () -> ResolvedBarColors
        // What each composition of the window drew: the first one too.
        val drawnByWindow = mutableListOf<Pair<DockChrome, androidx.compose.ui.graphics.Color>>()
        var surface = androidx.compose.ui.graphics.Color.Unspecified
        composeRule.setContent {
            JestkBrowserTheme(ThemeMode.LIGHT) {
                surface = MaterialTheme.colorScheme.surface
                room = rememberPageViewportPadding(uiState)
                colors = rememberSystemBarsEffects(uiState, isDark = false)
                val drawn = room
                SideEffect { if (uiState.isSimpleWindow) drawnByWindow += drawn to colors().bottomPageColor }
            }
        }
        composeRule.waitForIdle()
        assertThat(room.bottom.value).isGreaterThan(0f)
        assertThat(colors().bottomPageColor.toArgb()).isEqualTo(Color.BLUE)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            uiState = browser.copy(tabs = listOf(Tab(id = "w", url = "https://w.test/")), activeTabId = "w", isSimpleWindowOpening = true)
            Snapshot.sendApplyNotifications()
        }
        // A few frames, far less than the dock's slide or the colours' fade.
        composeRule.mainClock.advanceTimeBy(80)

        assertThat(drawnByWindow).isNotEmpty()
        assertThat(drawnByWindow.distinct()).containsExactly(DockChrome.None to surface)
        assertThat(colors().bottomScreenColor).isEqualTo(surface)
    }
}
