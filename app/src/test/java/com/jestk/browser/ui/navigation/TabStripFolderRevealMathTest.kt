package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TabStripFolderRevealMathTest {

    private fun delta(
        folder: ClosedFloatingPointRange<Float>,
        active: ClosedFloatingPointRange<Float>?,
    ) = folderRevealScrollDelta(
        folderStartPx = folder.start,
        folderEndPx = folder.endInclusive,
        activeStartPx = active?.start,
        activeEndPx = active?.endInclusive,
        viewportStartPx = 0f,
        viewportEndPx = 300f,
    )

    @Test
    fun folderAlreadyVisible_doesNotScroll() {
        assertThat(delta(folder = 150f..280f, active = 0f..100f)).isEqualTo(0f)
    }

    @Test
    fun folderToTheRightThatFitsWithTheActiveTab_scrollsJustEnough() {
        assertThat(delta(folder = 250f..380f, active = 100f..200f)).isEqualTo(80f)
    }

    @Test
    fun folderTooLong_isClampedSoTheActiveTabStaysVisible() {
        assertThat(delta(folder = 250f..700f, active = 60f..160f)).isEqualTo(60f)
    }

    @Test
    fun folderTooLongWithoutAnActiveTab_isShownFromItsStart() {
        assertThat(delta(folder = 250f..700f, active = null)).isEqualTo(250f)
    }

    @Test
    fun activeTabRightOfTheFolder_scrollsLeft() {
        assertThat(delta(folder = -50f..80f, active = 150f..250f)).isEqualTo(-50f)
        // Only 20 px of room on the right: the scroll stops there.
        assertThat(delta(folder = -50f..80f, active = 180f..280f)).isEqualTo(-20f)
    }

    @Test
    fun activeTabAlreadyCutOff_isNotPushedFurtherOut() {
        assertThat(delta(folder = 250f..380f, active = -40f..60f)).isEqualTo(0f)
    }
}
