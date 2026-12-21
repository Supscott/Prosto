package com.jestk.browser.ui.views

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class KeyboardEndScrollTest {
    private val drag = NestedScrollSource.UserInput

    private fun KeyboardEndScroll.dragUp(px: Float): Offset =
        onPostScroll(consumed = Offset.Zero, available = Offset(0f, -px), source = drag)

    private fun KeyboardEndScroll.dragDown(px: Float): Offset =
        onPreScroll(available = Offset(0f, px), source = drag)

    @Test
    fun `a drag past the end raises the page by as much`() {
        val scroll = KeyboardEndScroll().apply { limitPx = 400f }
        assertThat(scroll.dragUp(150f)).isEqualTo(Offset(0f, -150f))
        assertThat(scroll.raisedPx).isEqualTo(150f)
    }

    @Test
    fun `the page is never raised beyond what the keyboard covers`() {
        val scroll = KeyboardEndScroll().apply { limitPx = 100f }
        scroll.dragUp(70f)
        assertThat(scroll.dragUp(70f)).isEqualTo(Offset(0f, -30f))
        assertThat(scroll.raisedPx).isEqualTo(100f)
        assertThat(scroll.dragUp(10f)).isEqualTo(Offset.Zero)
    }

    @Test
    fun `a drag back lowers the raised page before the page scrolls`() {
        val scroll = KeyboardEndScroll().apply { limitPx = 400f }
        scroll.dragUp(120f)
        assertThat(scroll.dragDown(50f)).isEqualTo(Offset(0f, 50f))
        assertThat(scroll.dragDown(100f)).isEqualTo(Offset(0f, 70f))
        assertThat(scroll.raisedPx).isEqualTo(0f)
        assertThat(scroll.dragDown(30f)).isEqualTo(Offset.Zero)
    }

    @Test
    fun `without a keyboard nothing is raised`() {
        val scroll = KeyboardEndScroll()
        assertThat(scroll.dragUp(80f)).isEqualTo(Offset.Zero)
        assertThat(scroll.raisedPx).isEqualTo(0f)
    }

    @Test
    fun `a smaller limit pulls the page down and reset lowers it fully`() {
        val scroll = KeyboardEndScroll().apply { limitPx = 300f }
        scroll.dragUp(250f)
        scroll.limitPx = 200f
        assertThat(scroll.raisedPx).isEqualTo(200f)
        scroll.reset()
        assertThat(scroll.raisedPx).isEqualTo(0f)
    }
}
