package com.jestk.browser.ui

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Nothing of the browser is drawn before a window without a dock is composed (APP-653). */
@RunWith(RobolectricTestRunner::class)
class StaleFrameGateTest {
    private val root = View(ApplicationProvider.getApplicationContext<Context>())

    /** True when the frame is held back. */
    private fun frame(): Boolean = root.viewTreeObserver.dispatchOnPreDraw()

    @Test
    fun framesWaitForTheWindowToBeComposed() {
        root.setTag(R.id.simple_window_composed, false)
        root.holdDrawingForSimpleWindow()

        assertThat(frame()).isTrue()
        root.setTag(R.id.simple_window_composed, true)

        assertThat(frame()).isFalse()
    }

    @Test
    fun aWindowAlreadyOnScreenHoldsNothing() {
        root.setTag(R.id.simple_window_composed, true)
        root.holdDrawingForSimpleWindow()

        assertThat(frame()).isFalse()
    }

    @Test
    fun theWaitEndsByItself() {
        root.holdDrawingForSimpleWindow()

        val held = generateSequence { frame() }.take(100).takeWhile { it }.count()

        assertThat(held).isEqualTo(30)
    }
}
