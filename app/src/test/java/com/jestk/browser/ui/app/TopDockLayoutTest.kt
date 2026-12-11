package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.AddressBarAreaHeight
import com.jestk.browser.ui.components.DockNoticeBottom
import com.jestk.browser.ui.components.DockTopAboveNavBar
import com.jestk.browser.ui.navigation.TabContextMenuPositionProvider
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The layouts with the dock under the status bar: places, gestures and menus point downward (PRO-449). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TopDockLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private fun state(layout: DockLayout) =
        BrowserUiState(
            tabs = listOf(
                Tab(id = "a", url = "https://example.com", title = "Example", isActive = true),
                Tab(id = "b", url = "https://duckduckgo.com", title = "DDG"),
            ),
            activeTabId = "a",
            currentUrl = "https://example.com",
            pageTitle = "Example",
            settings = BrowserSettings(dockLayout = layout),
        )

    private fun show(state: BrowserUiState) {
        composeRule.setContent {
            CompositionLocalProvider(LocalVibrationFeedback provides vibration) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    val switcher = rememberWorkspaceSwitcherState()
                    switcher.rootSize = IntSize(1233, 2673)
                    Box(Modifier.fillMaxSize()) {
                        DockHost(state, { events += it }, isShown = true, workspaceSwitcher = switcher, pagePressCount = { 0 })
                    }
                }
            }
        }
    }

    private fun top(tag: String) = composeRule.onNodeWithTag(tag).getBoundsInRoot().top

    @Test
    fun `the whole dock sits at the top`() {
        show(state(DockLayout.DOCK_TOP))

        assertThat(top("dock_capsule").value).isLessThan(100f)
        composeRule.onNodeWithTag("address_bar").assertDoesNotExist()
    }

    @Test
    fun `the address bar sits at the bottom under a dock on top`() {
        show(state(DockLayout.ADDRESS_BOTTOM))

        assertThat(top("dock_capsule").value).isLessThan(100f)
        assertThat(top("address_bar").value).isGreaterThan(800f)
    }

    @Test
    fun `a swipe down on the dock opens the workspaces`() {
        show(state(DockLayout.DOCK_TOP))

        composeRule.onNodeWithTag("dock_capsule").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 900f, durationMillis = 300)
        }

        assertThat(events).contains(BrowserUiEvent.OpenWorkspacesOverview)
    }

    @Test
    fun `a swipe up on a top dock does nothing`() {
        show(state(DockLayout.DOCK_TOP))

        composeRule.onNodeWithTag("dock_capsule").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 100f, durationMillis = 300)
        }

        assertThat(events).doesNotContain(BrowserUiEvent.OpenWorkspacesOverview)
    }

    private fun holdAndPull(distanceDp: Float) {
        composeRule.onNodeWithTag("tab_b").performTouchInput {
            down(center)
            advanceEventTime(700)
            val step = distanceDp.dp.toPx() / 10
            repeat(10) { moveBy(Offset(0f, step)) }
            up()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `pulling a held tab down closes it`() {
        show(state(DockLayout.DOCK_TOP))

        holdAndPull(100f)

        assertThat(events).contains(BrowserUiEvent.CloseTab("b"))
    }

    @Test
    fun `pulling a held tab up keeps it`() {
        show(state(DockLayout.DOCK_TOP))

        holdAndPull(-100f)

        assertThat(events).doesNotContain(BrowserUiEvent.CloseTab("b"))
    }

    @Test
    fun `each edge takes what the layout puts there`() {
        assertThat(state(DockLayout.DOCK_TOP).pageChrome()).isEqualTo(DockChrome(DockTopAboveNavBar, 0.dp))
        assertThat(state(DockLayout.ADDRESS_BOTTOM).pageChrome()).isEqualTo(DockChrome(DockTopAboveNavBar, AddressBarAreaHeight))
        val home = state(DockLayout.ADDRESS_BOTTOM).copy(activeOverlay = OverlayType.HOME)
        assertThat(home.drawnChrome()).isEqualTo(DockChrome(DockTopAboveNavBar, 0.dp))
    }

    @Test
    fun `notices keep their place over a bottom dock and drop to the edge without chrome`() {
        assertThat(noticeBottom(DockTopAboveNavBar, isDockShown = true)).isEqualTo(DockNoticeBottom)
        assertThat(noticeBottom(0.dp, isDockShown = true)).isEqualTo(16.dp)
        assertThat(noticeBottom(DockTopAboveNavBar, isDockShown = false)).isEqualTo(16.dp)
    }

    @Test
    fun `a tab menu opens below an anchor at the top and above one at the bottom`() {
        val provider = TabContextMenuPositionProvider(Density(1f))
        val window = IntSize(400, 800)
        val menu = IntSize(200, 300)
        fun place(anchorTop: Int): IntOffset =
            provider.calculatePosition(IntRect(20, anchorTop, 60, anchorTop + 40), window, LayoutDirection.Ltr, menu)

        assertThat(place(anchorTop = 40).y).isGreaterThan(80)
        assertThat(place(anchorTop = 720).y + menu.height).isLessThan(720)
    }
}
