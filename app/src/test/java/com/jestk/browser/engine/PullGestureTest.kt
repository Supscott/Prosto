package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PullGestureTest {
    private val answers = mutableListOf<(Boolean) -> Unit>()
    private val pull = PullGesture(density = 2f) { answers += it }

    @Test
    fun gesture_pullsOnceThePageOverscrollsAndAllowsIt() {
        pull.onDown(1000f)
        assertThat(pull.mayPull).isFalse()

        pull.onPageOverscrolled(fingerY = 1030f)
        pull.onPageOverscrolled(fingerY = 1060f)
        answers.single()(true)

        assertThat(pull.mayPull).isTrue()
    }

    @Test
    fun pageThatOptsOut_isNotPulled() {
        pull.onDown(1000f)
        pull.onPageOverscrolled(fingerY = 1030f)

        answers.single()(false)

        assertThat(pull.mayPull).isFalse()
    }

    @Test
    fun overscrollWhileTheFingerGoesUp_doesNotCount() {
        pull.onDown(1000f)

        pull.onPageOverscrolled(fingerY = 900f)

        assertThat(answers).isEmpty()
    }

    @Test
    fun lateAnswer_doesNotReachTheNextGesture() {
        pull.onDown(1000f)
        pull.onPageOverscrolled(fingerY = 1030f)
        pull.onDown(1000f)

        answers.single()(true)

        assertThat(pull.mayPull).isFalse()
    }
}
