package com.jestk.browser.ui.overlays

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SharedHomePreviewTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun homeTabCards_drawOneSharedCaptureOfTheWorkspaceHome() {
        val tabs = (1..6).map { Tab(id = "t$it") } + Tab(id = "web", url = "https://example.com", title = "Example")
        val state = BrowserUiState(
            tabs = tabs,
            activeTabId = "t1",
            favorites = (1..4).map { FavoriteItem(id = it.toLong(), title = "Fav $it", url = "https://fav$it.com") },
        )
        lateinit var previews: SharedHomePreviews
        rule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                previews = remember { SharedHomePreviews() }
                TabOverviewGrid(uiState = state, onEvent = {}, homePreviews = previews)
            }
        }
        val root = rule.activity.window.decorView

        rule.waitForIdle()
        // A first draw records the hidden Home render; its pixels are not used.
        rule.runOnUiThread {
            root.draw(android.graphics.Canvas(Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)))
        }
        rule.mainClock.advanceTimeBy(500) // captures it
        rule.capturePreview("tab_overview_grid_home_tabs_preview.png") // cards draw the capture

        assertThat(previews.image(state.homeCardOf(tabs.first()))).isNotNull()
    }

    @Test
    fun homeTabs_shareACardOnlyWhenTheirHomesLookTheSame() {
        val workspace = Workspace(id = Workspace.DEFAULT_PERSONAL_ID, name = "Personal", color = 0, wallpapers = listOf("a.webp", "b.webp"), wallpaperCursor = 1)
        val tabs = listOf(Tab(id = "a"), Tab(id = "b"), Tab(id = "a2"), Tab(id = "new"), Tab(id = "private", isIncognito = true))
        val state = BrowserUiState(
            tabs = tabs,
            activeTabId = "a",
            workspaces = listOf(workspace),
            homeWallpapers = mapOf("a" to "a.webp", "b" to "b.webp", "a2" to "a.webp", "private" to "a.webp"),
        )

        val cards = tabs.map { state.homeCardOf(it) }

        // A tab without a photo yet gets the next one of the workspace when it is opened.
        assertThat(cards.map { it.photo }).containsExactly("a.webp", "b.webp", "a.webp", "b.webp", "a.webp").inOrder()
        assertThat(cards.distinct()).hasSize(3)
        for (tab in tabs) {
            val rendered = state.homeCardState(tab)
            assertThat(rendered.activeHomeWallpaper).isEqualTo(state.homeCardOf(tab).photo)
            assertThat(rendered.activeTab).isEqualTo(tab)
        }
    }

    @Test
    fun previewSize_matchesTheGridCardPreviewArea() {
        // 412 px grid: cards (412 - 32 - 16) / 3 = 121.3 wide; thumbnail 121.3 - 8 by 121.3 * 16 / 9 - 40.
        val size = homePreviewSize(412, Density(1f))
        assertThat(size.width.value).isWithin(0.01f).of(113.33f)
        assertThat(size.height.value).isWithin(0.1f).of(175.7f)
    }
}
