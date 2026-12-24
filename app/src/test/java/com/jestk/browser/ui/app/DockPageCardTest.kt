package com.jestk.browser.ui.app

import androidx.compose.ui.geometry.Size
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.overlays.PageCrop
import org.junit.Test

class DockPageCardTest {
    private val root = Size(1000f, 2000f)

    @Test
    fun theScreenIsScaledUniformlyIntoTheRoomOverTheDock() {
        val card = dockCardRect(root, farPx = 100f, dockPx = 700f, atTop = false)

        assertThat(card.top).isEqualTo(100f)
        assertThat(card.bottom).isEqualTo(1300f)
        assertThat(card.width).isEqualTo(600f)
        assertThat(card.center.x).isEqualTo(500f)
    }

    @Test
    fun aTopDockHasTheCardUnderIt() {
        val card = dockCardRect(root, farPx = 100f, dockPx = 700f, atTop = true)

        assertThat(card.top).isEqualTo(700f)
        assertThat(card.bottom).isEqualTo(1900f)
    }

    @Test
    fun aShortRoomKeepsTheCardReadableAndClearOfTheDock() {
        val card = dockCardRect(root, farPx = 100f, dockPx = 1600f, atTop = false)

        assertThat(card.height).isEqualTo(800f)
        assertThat(card.bottom).isEqualTo(400f)
        assertThat(card.top).isLessThan(0f)
    }

    @Test
    fun theCardHasThePageAloneWithoutTheStripsAroundIt() {
        val card = dockCardRect(root, farPx = 100f, dockPx = 700f, atTop = false, cut = PageCrop(100f, 300f))

        assertThat(card.height).isEqualTo(1200f)
        assertThat(card.width).isEqualTo(750f)
        assertThat(card.bottom).isEqualTo(1300f)
    }
}
