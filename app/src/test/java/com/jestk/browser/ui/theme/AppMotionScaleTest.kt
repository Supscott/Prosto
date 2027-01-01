package com.jestk.browser.ui.theme

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.slideInVertically
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.MotionMode
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppMotionScaleTest {
    private val resolver = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver

    private fun scale(): AppMotionScale {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }
        return AppMotionScale(resolver, owner.lifecycle as Lifecycle)
    }

    @After
    fun reset() {
        Motion.mode = MotionMode.NORMAL
    }

    @Test
    fun onlyOffStopsAnimations() {
        val scale = scale()
        assertThat(scale.scaleFactor).isEqualTo(1f)
        Motion.mode = MotionMode.REDUCED
        assertThat(scale.scaleFactor).isEqualTo(1f)
        Motion.mode = MotionMode.OFF
        assertThat(scale.scaleFactor).isEqualTo(0f)
    }

    @Test
    fun followsTheSystemScale() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertThat(scale().scaleFactor).isEqualTo(0f)
    }

    @Test
    fun movementIsDroppedUnlessFull() {
        val slide = slideInVertically { it }
        assertThat(Motion.moving(slide)).isEqualTo(slide)
        Motion.mode = MotionMode.REDUCED
        assertThat(Motion.moving(slide)).isEqualTo(EnterTransition.None)
    }
}
