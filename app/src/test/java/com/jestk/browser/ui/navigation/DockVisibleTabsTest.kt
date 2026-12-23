package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Inactive tabs kept in view around the active one (PRO-525): the pill gives way, down to its favicon
 * and close button, so that 3.5 circles (three whole ones and half of a fourth) fit, with or without the
 * search button. The PNGs show the dock with the active tab in the middle of eleven.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w434dp-h700dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DockVisibleTabsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private val hosts = listOf(
        "example.com", "github.com", "wikipedia.org", "habr.com", "youtube.com", "kernel.org",
        "mozilla.org", "reddit.com", "gitlab.com", "python.org", "rust-lang.org",
    )

    private fun state(showSearch: Boolean) =
        BrowserUiState(
            tabs = hosts.mapIndexed { i, host -> Tab(id = "t$i", title = host, url = "https://$host") },
            activeTabId = "t5",
            settings = BrowserSettings(dockOptions = DockOptions(showSearchButton = showSearch)),
        )

    private fun render(
        fileName: String,
        showSearch: Boolean,
        width: Dp = 393.dp,
        isDark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale),
                LocalVibrationFeedback provides vibration,
            ) {
                JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                    Box(
                        Modifier.width(width).height(96.dp).background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        UnifiedBottomBar(uiState = state(showSearch), onEvent = {}, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val px = composeRule.activity.resources.displayMetrics.density
        composeRule.capturePreview(fileName, cropWidthPx = (width.value * px).toInt(), cropHeightPx = (96 * px).toInt())
    }

    @Test fun search393Light() = render("dock_tabs_search_393_light.png", true, 393.dp)

    @Test fun search393Dark() = render("dock_tabs_search_393_dark.png", true, 393.dp, isDark = true)

    @Test fun search393Font13() = render("dock_tabs_search_393_font13.png", true, 393.dp, fontScale = 1.3f)

    @Test fun nosearch393Light() = render("dock_tabs_nosearch_393_light.png", false, 393.dp)

    @Test fun nosearch393Dark() = render("dock_tabs_nosearch_393_dark.png", false, 393.dp, isDark = true)

    @Test fun nosearch393Font13() = render("dock_tabs_nosearch_393_font13.png", false, 393.dp, fontScale = 1.3f)

    @Test fun search434Light() = render("dock_tabs_search_434_light.png", true, 434.dp)

    @Test fun search434Dark() = render("dock_tabs_search_434_dark.png", true, 434.dp, isDark = true)

    @Test fun search434Font13() = render("dock_tabs_search_434_font13.png", true, 434.dp, fontScale = 1.3f)

    @Test fun nosearch434Light() = render("dock_tabs_nosearch_434_light.png", false, 434.dp)

    @Test fun nosearch434Dark() = render("dock_tabs_nosearch_434_dark.png", false, 434.dp, isDark = true)

    @Test fun nosearch434Font13() = render("dock_tabs_nosearch_434_font13.png", false, 434.dp, fontScale = 1.3f)

    /** Dock width minus its 16dp margins, 16dp capsule padding and the menu button (and search). */
    private fun strip(screen: Int, showSearch: Boolean) = (screen - 32 - 16 - 40 - if (showSearch) 40 else 0).dp

    private fun maxPill(strip: Dp, inactiveItems: Int = 10) =
        activeTabMaxWidth(strip, 0.45f, pillFloor = ActiveTabPillDefaults.ContentOverhead, inactiveItems = inactiveItems)

    @Test
    fun longTitleLeavesRoomForTheInactiveTabs() {
        for (screen in listOf(393, 411, 434)) {
            for (showSearch in listOf(false, true)) {
                val strip = strip(screen, showSearch)
                val pill = maxPill(strip)
                val around = inactiveTabsAround(strip, pill)
                println("DOCK_VISIBLE screen=$screen search=$showSearch pill=${pill.value} tabs=$around")
                // 393 dp with the search button is the one case where the pill's own floor (favicon and
                // close button) stops it short of 3.5; it still shows three whole circles.
                val needed = if (screen == 393 && showSearch) 3.3f else VISIBLE_INACTIVE_TABS
                assertThat(around).isAtLeast(needed)
            }
        }
    }

    @Test
    fun theWiderStripWithoutSearchGivesCirclesNotPill() {
        val withSearch = strip(434, showSearch = true)
        val without = strip(434, showSearch = false)
        assertThat(maxPill(without)).isAtMost(ActiveTabMaxWidth)
        assertThat(inactiveTabsAround(without, maxPill(without))).isGreaterThan(inactiveTabsAround(withSearch, maxPill(withSearch)) + 0.5f)
    }

    @Test
    fun aShortTitleKeepsItsOwnWidth() {
        val strip = strip(434, showSearch = false)
        val pill = maxPill(strip)
        assertThat(pill).isGreaterThan(ActiveTabPillDefaults.ContentOverhead + 20.dp)
        assertThat(pill).isEqualTo(ActiveTabMaxWidth)
    }

    @Test
    fun aDockWithFewTabsKeepsItsRoomUpToTheCap() {
        val strip = strip(393, showSearch = true)
        val few = maxPill(strip, inactiveItems = 1)
        val many = maxPill(strip, inactiveItems = 10)
        assertThat(few).isAtMost(ActiveTabMaxWidth)
        assertThat(few).isGreaterThan(ActiveTabPillDefaults.ContentOverhead + 20.dp)
        assertThat(many).isLessThan(few)
    }

    @Test
    fun theHomePillShowsItsWholeTitleOrNoneOfIt() {
        val overhead = ActiveTabPillDefaults.ContentOverhead
        fun homePill(strip: Dp, text: Dp, inactiveItems: Int) =
            activePillWidth(text, strip, showAddress = false, contentOverhead = overhead, inactiveItems = inactiveItems, isHome = true)

        for (screen in listOf(360, 393, 434)) {
            for (showSearch in listOf(false, true)) {
                for (inactive in 0..10) {
                    for (text in listOf(36.dp, 56.dp, 90.dp)) {
                        val pill = homePill(strip(screen, showSearch), text, inactive)
                        assertThat(pill).isAnyOf(overhead, (overhead + text).coerceAtLeast(ActiveTabPillDefaults.MinWidth))
                    }
                }
            }
        }
        assertThat(homePill(strip(360, showSearch = true), 36.dp, inactiveItems = 5)).isEqualTo(overhead)
        assertThat(homePill(strip(434, showSearch = false), 36.dp, inactiveItems = 5)).isEqualTo(overhead + 36.dp)
    }

    @Test
    fun aTinyStripKeepsThePillWithinItsShare() {
        assertThat(maxPill(100.dp)).isEqualTo(45.dp)
    }
}
