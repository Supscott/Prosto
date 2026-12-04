package com.jestk.browser.engine

import android.app.Activity
import android.os.Looper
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

    @Test
    fun runsOnceAfterTheScrollHasBeenStill() {
        settle.onTouch()
        settle.onScroll()
        advance(ScrollSettle.QUIET_MS - 1)
        assertThat(settles).isEqualTo(0)

        advance(1)
        assertThat(settles).isEqualTo(1)

        advance(5_000)
        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun everyNewScrollStepPutsItOff() {
        settle.onTouch()
        repeat(20) {
            settle.onScroll()
            advance(ScrollSettle.QUIET_MS - 50)
        }
        assertThat(settles).isEqualTo(0)

        advance(50)
        assertThat(settles).isEqualTo(1)
    }

    @Test
    fun aTouchWithoutScrollingDoesNothing() {
        settle.onTouch()
        advance(5_000)

        assertThat(settles).isEqualTo(0)
    }

    @Test
    fun aPageScrollingOnItsOwnIsNotAnsweredUntilTheNextTouch() {
        settle.onScroll()
        advance(1_000)
        assertThat(settles).isEqualTo(0)

        settle.onTouch()
        settle.onScroll()
        advance(1_000)
        settle.onScroll()
        advance(1_000)

        assertThat(settles).isEqualTo(1)
    }
}
