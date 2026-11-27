package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.EaseOut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabStripCenteringMathTest {
    // 1000 px viewport with the start padding at -20: the centred start of a 300 px pill is -20 + 350.
    private val viewportStart = -20f
    private val viewportWidth = 1000f
    private val activeWidth = 300f
    private val collapsed = 100f
    private val centredStart = viewportStart + (viewportWidth - activeWidth) / 2f

    @Test
    fun targetAlreadyCentredNeedsNoScroll() {
        assertEquals(0f, centeringScrollDelta(centredStart, 0f, viewportStart, viewportWidth, activeWidth), 0.001f)
    }

    @Test
    fun targetRightOfCentreScrollsForward() {
        assertEquals(120f, centeringScrollDelta(centredStart + 120f, 0f, viewportStart, viewportWidth, activeWidth), 0.001f)
    }

    @Test
    fun targetLeftOfCentreScrollsBackward() {
        assertEquals(-80f, centeringScrollDelta(centredStart - 80f, 0f, viewportStart, viewportWidth, activeWidth), 0.001f)
    }

    @Test
    fun oldPillBeforeTargetShiftsTheFinalStartLeft() {
        // The old pill (400 px now, 100 px later) sits before the target: it will pull the target 300 px left.
        val shrink = pillShrinkBeforeTarget(pillIndex = 2, pillSizePx = 400, targetIndex = 5, collapsedWidthPx = collapsed)
        assertEquals(300f, shrink, 0.001f)
        // Target now 300 px right of the centred start: after the shrink it already is centred.
        assertEquals(0f, centeringScrollDelta(centredStart + 300f, shrink, viewportStart, viewportWidth, activeWidth), 0.001f)
    }

    @Test
    fun oldPillAfterTargetDoesNotMoveIt() {
        assertEquals(0f, pillShrinkBeforeTarget(pillIndex = 7, pillSizePx = 400, targetIndex = 5, collapsedWidthPx = collapsed), 0f)
    }

    @Test
    fun invisibleOrSamePillDoesNotShrink() {
        // A pill before the first visible item is not in the layout info: LazyList keeps visible items in place.
        assertEquals(0f, pillShrinkBeforeTarget(pillIndex = null, pillSizePx = 0, targetIndex = 5, collapsedWidthPx = collapsed), 0f)
    }

    @Test
    fun alreadyCollapsedPillShrinksNothing() {
        assertEquals(0f, pillShrinkBeforeTarget(pillIndex = 1, pillSizePx = 100, targetIndex = 5, collapsedWidthPx = collapsed), 0f)
        assertEquals(0f, pillShrinkBeforeTarget(pillIndex = 1, pillSizePx = 60, targetIndex = 5, collapsedWidthPx = collapsed), 0f)
    }

    @Test
    fun wideTargetNeverAsksForANegativeCentringOffset() {
        // A target wider than the viewport is aligned to the viewport start, as before.
        assertEquals(0f, centeringScrollDelta(viewportStart, 0f, viewportStart, viewportWidth, 1200f), 0.001f)
    }

    @Test
    fun easedStepsLandExactlyOnAMovingTarget() {
        // Simulate the frame loop: the remaining distance changes under the animation (the old pill collapsing
        // pulls the target 300 px left over the first 7 frames); the scroll must end exactly on the final value.
        var remaining = 500f
        var position = 0f
        var previous = 0f
        val frames = 19
        for (frame in 1..frames) {
            if (frame <= 7) remaining -= 300f / 7f
            val progress = EaseOut.transform(frame / frames.toFloat())
            val step = remaining * easedStepFraction(previous, progress)
            position += step
            remaining -= step
            previous = progress
            assertTrue("never overshoots", remaining >= -0.001f)
        }
        assertEquals(200f, position, 0.01f)
        assertEquals(0f, remaining, 0.01f)
    }

    @Test
    fun stepFractionAfterTheCurveEndedTakesEverything() {
        assertEquals(1f, easedStepFraction(1f, 1f), 0f)
        assertEquals(1f, easedStepFraction(0.4f, 1f), 0.0001f)
        assertEquals(0f, easedStepFraction(0f, 0f), 0f)
    }
}
