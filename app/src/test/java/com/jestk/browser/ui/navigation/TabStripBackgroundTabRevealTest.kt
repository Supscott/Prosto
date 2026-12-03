package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.DarkDockSurface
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

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabStripBackgroundTabRevealTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration = object : VibrationFeedback {
        override fun tick() {}
        override fun confirm() {}
    }

    private val listState = LazyListState()

    private val tabs = (1..10).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") }

    private val uiState = mutableStateOf(
        BrowserUiState(
            tabs = tabs,
            activeTabId = "tab10",
            currentUrl = "https://example10.com",
            pageTitle = "Tab 10",
        ),
    )

    private fun render(themeMode: ThemeMode = ThemeMode.LIGHT, fontScale: Float = 1f) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = themeMode) {
                CompositionLocalProvider(
                    LocalVibrationFeedback provides vibration,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    val background = if (themeMode == ThemeMode.DARK) DarkDockSurface else Color.White
                    Box(Modifier.width(360.dp).height(50.dp).background(background)) {
                        TabStripRow(uiState = uiState.value, lazyListState = listState, onEvent = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun openInBackgroundFromTheLastTab() {
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(9)
        composeRule.waitForIdle()
        uiState.value = uiState.value.copy(
            tabs = tabs + Tab(id = "new", url = "https://new.example", title = ""),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()
    }

    private fun capture(name: String) {
        // 360 x 50 dp at xxhdpi.
        composeRule.capturePreview("background_tab_reveal_$name.png", cropWidthPx = 1080, cropHeightPx = 150)
    }

    @Test
    fun previewLight() {
        render()
        openInBackgroundFromTheLastTab()
        capture("light")
    }

    @Test
    fun previewDark() {
        render(ThemeMode.DARK)
        openInBackgroundFromTheLastTab()
        capture("dark")
    }

    @Test
    fun previewLargeFont() {
        render(fontScale = 1.3f)
        openInBackgroundFromTheLastTab()
        capture("font130")
    }

    private fun node(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode()

    @Test
    fun aBackgroundTabAfterTheLastActiveTab_isScrolledIntoViewBesideTheActivePill() {
        render()
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(9)
        composeRule.waitForIdle()
        val activeLeftBefore = node("tab_tab10").positionInRoot.x

        uiState.value = uiState.value.copy(
            tabs = tabs + Tab(id = "new", url = "https://new.example", title = ""),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()

        val strip = node("dock_tab_strip").boundsInRoot
        val addButton = node("dock_add_tab_button").boundsInRoot
        val pill = node("tab_new")
        // Unclipped positions: boundsInRoot would hide a pill that is cut off.
        assertThat(pill.positionInRoot.x).isAtLeast(strip.left)
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(addButton.left)
        val active = node("tab_tab10")
        assertThat(active.positionInRoot.x).isLessThan(activeLeftBefore)
        assertThat(active.positionInRoot.x).isAtLeast(strip.left)
        assertThat(active.positionInRoot.x + active.size.width).isAtMost(pill.positionInRoot.x)
    }

    @Test
    fun aBackgroundTabThatIsAlreadyVisible_doesNotScrollTheStrip() {
        uiState.value = uiState.value.copy(activeTabId = "tab2", currentUrl = "https://example2.com")
        render()
        val activeLeftBefore = node("tab_tab2").positionInRoot.x

        uiState.value = uiState.value.copy(
            tabs = tabs.take(2) + Tab(id = "new", url = "https://new.example", title = "") + tabs.drop(2),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()

        assertThat(node("tab_tab2").positionInRoot.x).isEqualTo(activeLeftBefore)
    }

    @Test
    fun aBackgroundTabSeveralPillsPastTheViewport_isScrolledIntoView() {
        val many = (1..20).map { Tab(id = "tab$it", title = "Tab $it", url = "https://example$it.com") }
        uiState.value = uiState.value.copy(tabs = many, activeTabId = "tab20")
        render()
        // The strip is dragged back to its start: neither the active pill nor its neighbours are laid out.
        composeRule.onNodeWithTag("dock_tab_strip").performScrollToIndex(0)
        composeRule.waitForIdle()

        uiState.value = uiState.value.copy(
            tabs = many + Tab(id = "new", url = "https://new.example", title = ""),
            backgroundOpenedTabId = "new",
        )
        composeRule.waitForIdle()

        val strip = node("dock_tab_strip").boundsInRoot
        val pill = node("tab_new")
        assertThat(pill.positionInRoot.x).isAtLeast(strip.left)
        assertThat(pill.positionInRoot.x + pill.size.width).isAtMost(node("dock_add_tab_button").boundsInRoot.left)
        val active = node("tab_tab20")
        assertThat(active.positionInRoot.x).isAtLeast(strip.left)
        assertThat(active.positionInRoot.x + active.size.width).isAtMost(pill.positionInRoot.x)
    }

    @Test
    fun aPillThatIsNotLaidOut_sitsAfterThePreviousItemAndTheMissingPills() {
        assertThat(pillSpanAfter(previousEndPx = 300f, missingCount = 0, pillWidthPx = 38f, spacingPx = 3f))
            .isEqualTo(303f to 341f)
        assertThat(pillSpanAfter(previousEndPx = 300f, missingCount = 2, pillWidthPx = 38f, spacingPx = 3f))
            .isEqualTo(385f to 423f)
    }
}
