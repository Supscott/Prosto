package com.jestk.browser.ui.festive

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Frost speckles must not leave the dock's capsule (PRO-434). */
class DockFrostTest {
    @Test
    fun capsule_roundsBothEnds() {
        fun inside(x: Float, y: Float) = insideCapsule(Offset(x, y), width = 400f, radius = 30f)

        assertThat(inside(200f, 0f)).isTrue()
        assertThat(inside(0f, 30f)).isTrue()
        assertThat(inside(3f, 3f)).isFalse()
        assertThat(inside(397f, 57f)).isFalse()
        assertThat(inside(200f, 61f)).isFalse()
    }
}
