package com.jestk.browser.ui.views

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HomeStageTest {
    private fun stage(
        tutorial: Boolean = false,
        download: Boolean = false,
        update: Boolean = false,
        feedback: Boolean = false,
        tip: Boolean = false,
        stats: Boolean = true,
        wallpaper: Boolean = false,
    ) = homeStage(tutorial, download, update, feedback, tip, hasBlockerStats = stats, hasWallpaper = wallpaper)

    @Test
    fun oneEventAtATimeInOrder() {
        assertThat(stage(tutorial = true, download = true, update = true, feedback = true)).isEqualTo(HomeStage.TUTORIAL)
        assertThat(stage(download = true, update = true, feedback = true)).isEqualTo(HomeStage.DOWNLOAD)
        assertThat(stage(update = true, feedback = true)).isEqualTo(HomeStage.UPDATE)
        assertThat(stage(feedback = true)).isEqualTo(HomeStage.FEEDBACK)
        assertThat(stage(feedback = true, tip = true)).isEqualTo(HomeStage.FEEDBACK)
        assertThat(stage(tip = true)).isEqualTo(HomeStage.TIP)
        assertThat(stage()).isEqualTo(HomeStage.BLOCKER)
    }

    @Test
    fun aWallpaperKeepsTheBlockerOffTheSceneButNotEvents() {
        assertThat(stage(wallpaper = true)).isEqualTo(HomeStage.NONE)
        assertThat(stage(feedback = true, wallpaper = true)).isEqualTo(HomeStage.FEEDBACK)
    }

    @Test
    fun nothingToShowLeavesTheSceneEmpty() {
        assertThat(stage(stats = false)).isEqualTo(HomeStage.NONE)
    }

    @Test
    fun aSingleRowHasNothingToPullUp() {
        val density = Density(2f, 1f)
        assertThat(density.homeSheetHeights(tiles = 4, bottomRoom = 84.dp).isDraggable).isFalse()
        assertThat(density.homeSheetHeights(tiles = 5, bottomRoom = 84.dp).isDraggable).isTrue()
    }

    @Test
    fun theRaisedSheetIsAsTallAsItsRows() {
        val heights = Density(2f, 1f).homeSheetHeights(tiles = 8, bottomRoom = 84.dp)
        // One more row: a tile with its label (64 + 6 + 16) and the gap (12).
        assertThat((heights.full - heights.peek).value).isWithin(0.01f).of(98f)
    }

    @Test
    fun aLargerFontMakesTheSheetTaller() {
        val normal = Density(2f, 1f).homeSheetHeights(tiles = 8, bottomRoom = 84.dp)
        val large = Density(2f, 1.3f).homeSheetHeights(tiles = 8, bottomRoom = 84.dp)
        assertThat(large.peek).isGreaterThan(normal.peek)
    }
}
