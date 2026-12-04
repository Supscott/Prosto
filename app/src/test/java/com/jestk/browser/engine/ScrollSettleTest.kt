package com.jestk.browser.engine

import android.app.Activity
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class ScrollSettleTest {
    private var settles = 0
    private val settle: ScrollSettle by lazy {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = View(activity).also { activity.setContentView(it) }
        ScrollSettle(view) { settles++ }
    }

    private fun advance(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun touch(action: Int, y: Float) {
        val event = MotionEvent.obtain(0L, 0L, action, 100f, y, 0)
        settle.onTouch(event)
        event.recycle()
    }

    private fun down() = touch(MotionEvent.ACTION_DOWN, 600f)

    private fun drag() = touch(MotionEvent.ACTION_MOVE, 300f)

    private fun up(y: Float = 300f) = touch(MotionEvent.ACTION_UP, y)

    @Test
    fun runsOnceAfterTheScrollHasBeenStill() {
        down()
        drag()
        settle.onScroll()
        up()
        advance(ScrollSettle.QUIET_MS - 1)
        assertThat(settles).isEqualTo(0)

        advance(1)
        assertThat(settles).isEqualTo(1)

        advance(5_000)
        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun everyNewScrollStepPutsItOff() {
        down()
        up(600f)
        repeat(20) {
            settle.onScroll()
            advance(ScrollSettle.QUIET_MS - 50)
        }
        assertThat(settles).isEqualTo(0)

        advance(50)
        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun aFlingThatPausesIsSampledAgainAfterItsLaterSteps() {
        down()
        drag()
        settle.onScroll()
        up()
        advance(ScrollSettle.QUIET_MS + 100)
        assertThat(settles).isEqualTo(1)

        settle.onScroll()
        advance(ScrollSettle.QUIET_MS)

        assertThat(settles).isEqualTo(2)
    }

    @Test
    fun aDragWithoutADocumentScrollIsSampledTwiceThenNeverAgain() {
        down()
        drag()
        up()
        advance(ScrollSettle.QUIET_MS)
        assertThat(settles).isEqualTo(1)

        advance(ScrollSettle.INNER_FLING_MS - ScrollSettle.QUIET_MS)
        assertThat(settles).isEqualTo(2)

        advance(60_000)
        assertThat(settles).isEqualTo(2)
    }

    @Test
    fun aCancelledDragWithoutADocumentScrollIsSampled() {
        down()
        drag()
        touch(MotionEvent.ACTION_CANCEL, 300f)
        advance(ScrollSettle.QUIET_MS)

        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun aDocumentScrollThatStartsAfterTheFingerLiftsReplacesTheLateSample() {
        down()
        drag()
        up()
        advance(50)
        settle.onScroll()
        advance(60_000)

        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun aNewDragCancelsWhatThePreviousOneScheduled() {
        down()
        drag()
        up()
        advance(500)
        assertThat(settles).isEqualTo(1)

        down()
        drag()
        advance(5_000)

        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun aTapThatInterruptsAPendingRunBringsItBackOnce() {
        down()
        drag()
        settle.onScroll()
        up()
        advance(50)
        down()
        up(600f)
        advance(5_000)

        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun aTouchWithoutScrollingDoesNothing() {
        down()
        up(600f)
        advance(5_000)

        assertThat(settles).isEqualTo(0)
    }

    @Test
    fun aPageScrollingOnItsOwnIsOnlyAnsweredShortlyAfterATouch() {
        settle.onScroll()
        advance(1_000)
        assertThat(settles).isEqualTo(0)

        down()
        up(600f)
        advance(ScrollSettle.FLING_MS)
        settle.onScroll()
        advance(1_000)

        assertThat(settles).isEqualTo(0)
    }
}
