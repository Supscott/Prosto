package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * PRO-217: `LazyGridItemInfo.offset` and the viewport offsets exclude the grid's content padding,
 * while the folder underlay and the drag ghost live in the grid container's coordinates.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h800dp-mdpi")
class TabOverviewGridPaddingTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** Pins the platform behaviour the two fixes rely on: with an 8 px top padding the viewport is [-8, height - 8]. */
    @Test
    fun lazyGridViewportOffsetsExcludeTheContentPadding() {
        lateinit var state: LazyGridState
        composeRule.setContent {
            state = rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = state,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items((1..30).toList()) { Box(Modifier.height(50.dp)) }
            }
        }
        composeRule.waitForIdle()

        val info = state.layoutInfo
        assertThat(info.viewportStartOffset).isEqualTo(-8)
        assertThat(info.viewportEndOffset).isEqualTo(info.viewportSize.height - 8)
        assertThat(info.visibleItemsInfo.first().offset).isEqualTo(IntOffset(0, 0))
    }

    @Test
    fun folderUnderlayStartsAtTheTopPaddingPlusMemberOffset() {
        val items = listOf(
            GridItemBounds(key = "tab_t1", offset = IntOffset(0, 160), size = IntSize(280, 500)),
            GridItemBounds(key = "tab_t2", offset = IntOffset(300, 160), size = IntSize(280, 500)),
        )

        val bounds = calculateFolderUnderlayBoundsFromBounds(
            visibleItems = items,
            folderTabKeys = setOf("tab_t1", "tab_t2"),
            gridWidth = 1000f,
            horizontalMarginPx = 10f,
            verticalPaddingPx = 6f,
            contentOriginY = 8f,
        )

        assertThat(bounds?.minY).isEqualTo(162f) // 160 + 8 - 6
        assertThat(bounds?.maxY).isEqualTo(674f) // 160 + 500 + 8 + 6
    }

    // 800 px grid, 8 px top padding: viewport [-8, 792] in content coordinates = [0, 800] in pointer coordinates.
    private fun velocity(ghostCenterY: Float) =
        overviewAutoScrollVelocity(
            ghostCenterY = ghostCenterY,
            viewportStartOffset = -8,
            viewportEndOffset = 792,
            contentOriginY = 8f,
            zonePx = 56f,
            maxPxPerSecond = 700f,
        )

    @Test
    fun autoScrollTopZoneIsMeasuredFromTheGridTopEdge() {
        assertThat(velocity(56f)).isEqualTo(0f) // the inner border of the zone: still
        assertThat(velocity(52f)).isLessThan(0f) // 4 px inside the zone: scrolls up (without the fix this was still)
        assertThat(velocity(0f)).isEqualTo(-700f) // at the edge: full speed
    }

    @Test
    fun autoScrollBottomZoneIsMeasuredFromTheGridBottomEdge() {
        assertThat(velocity(744f)).isEqualTo(0f)
        assertThat(velocity(748f)).isGreaterThan(0f)
        assertThat(velocity(800f)).isEqualTo(700f)
    }

    @Test
    fun autoScrollIsOffInTheMiddle() {
        assertThat(velocity(400f)).isEqualTo(0f)
    }
}
