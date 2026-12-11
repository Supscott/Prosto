package com.jestk.browser.engine

import android.view.MotionEvent
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FingerDirectionTest {
    private val finger = FingerDirection(slop = 20)

    private fun touch(action: Int, y: Float, time: Long = 0L) {
        val event = MotionEvent.obtain(0L, time, action, 100f, y, 0)
        finger.onTouch(event)
        event.recycle()
    }

    @Test
    fun aScrollBackUnderAFingerThatWentOnIsNotTheUsers() {
        touch(MotionEvent.ACTION_DOWN, 1000f)
        touch(MotionEvent.ACTION_MOVE, 900f)
        // A held finger trembles within the slop.
        touch(MotionEvent.ACTION_MOVE, 910f)

        assertThat(finger.opposes(-200, now = 0L)).isTrue()
        assertThat(finger.opposes(30, now = 0L)).isFalse()
    }

    @Test
    fun aFingerThatTurnsBackScrollsBack() {
        touch(MotionEvent.ACTION_DOWN, 1000f)
        touch(MotionEvent.ACTION_MOVE, 900f)
        touch(MotionEvent.ACTION_MOVE, 940f)

        assertThat(finger.opposes(-30, now = 0L)).isFalse()
        assertThat(finger.opposes(30, now = 0L)).isTrue()
    }

    @Test
    fun theRuleEndsSoonAfterTheFingerLiftsAndWithTheNextTouch() {
        touch(MotionEvent.ACTION_DOWN, 1000f)
        touch(MotionEvent.ACTION_MOVE, 900f)
        touch(MotionEvent.ACTION_UP, 900f, time = 1_000L)

        assertThat(finger.opposes(-30, now = 1_100L)).isTrue()
        assertThat(finger.opposes(-30, now = 1_000L + FingerDirection.SETTLE_MS)).isFalse()

        touch(MotionEvent.ACTION_DOWN, 500f, time = 1_100L)
        assertThat(finger.opposes(-30, now = 1_100L)).isFalse()
    }
}
