package com.jestk.browser.ui.festive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Frost speckles must not leave the dock's capsule (PRO-434). */
class DockFrostTest {
    @Test
    fun capsule_roundsBothEnds() {
        fun inside(x: Float, y: Float) = insideCapsule(Offset(x, y), Size(400f, 60f), radius = 30f)

        assertThat(inside(200f, 0f)).isTrue()
        assertThat(inside(0f, 30f)).isTrue()
        assertThat(inside(3f, 3f)).isFalse()
        assertThat(inside(397f, 57f)).isFalse()
        assertThat(inside(200f, 61f)).isFalse()
    }

    @Test
    fun grownCapsule_keepsItsFrostAlongTheWholeHeight() {
        fun inside(x: Float, y: Float) = insideCapsule(Offset(x, y), Size(400f, 140f), radius = 28f)

        assertThat(inside(1f, 70f)).isTrue()
        assertThat(inside(399f, 100f)).isTrue()
        assertThat(inside(200f, 139f)).isTrue()
        assertThat(inside(3f, 137f)).isFalse()
        assertThat(inside(397f, 3f)).isFalse()
    }
}
