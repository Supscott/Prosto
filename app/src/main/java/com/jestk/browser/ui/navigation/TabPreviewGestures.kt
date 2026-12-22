package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs

/** How long a finger rests on a card before the magnifying starts. */
internal const val PREVIEW_HOLD_MILLIS = 180L

/** A finger still for this long before it lifts leaves the strip where it is, as Compose's own drags do. */
private const val REST_MILLIS = 40L

private enum class Outcome { TAP, DRAG, CANCEL }

/** What a card's finger does (PRO-574): a tap opens, a rest magnifies, a drag scrolls the dock or lowers it. */
internal class PreviewGestureActions(
    /** A finger is down on the card. True when that only caught a moving strip, so its lift opens nothing. */
    val onDown: () -> Boolean,
    val onTap: () -> Unit,
    /** The finger's step along the strip. */
    val onScroll: (Float) -> Unit,
    /** The finger left a scroll at this speed, px/s. */
    val onFling: (Float) -> Unit,
    val onSwipeDown: () -> Unit,
    /** The finger in the card's own coordinates while it magnifies; null when it lifts. */
    val onHold: (Offset?) -> Unit,
)

/**
 * [downwardSign] is `1` when swiping towards the dock's edge is a swipe down (bottom dock), `-1` for a top dock.
 * [onScreen] places a point of the card on the screen: the card travels with the strip it scrolls, so a drag
 * measured in the card's own coordinates loses most of its way.
 */
internal fun Modifier.previewGestures(
    key: Any,
    downwardSign: Float,
    closePx: Float,
    onScreen: (Offset) -> Offset,
    actions: () -> PreviewGestureActions,
): Modifier = pointerInput(key, downwardSign) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val a = actions()
        val start = onScreen(down.position)
        val caughtMoving = a.onDown()
        val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, start) }
        var at = start
        val outcome =
            withTimeoutOrNull(PREVIEW_HOLD_MILLIS) {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull Outcome.CANCEL
                    if (change.changedToUp()) {
                        change.consume()
                        return@withTimeoutOrNull Outcome.TAP
                    }
                    at = onScreen(change.position)
                    velocity.addPosition(change.uptimeMillis, at)
                    if ((at - start).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull Outcome.DRAG
                }
                @Suppress("UNREACHABLE_CODE")
                Outcome.CANCEL
            }
        when (outcome) {
            Outcome.TAP -> if (!caughtMoving) a.onTap()
            Outcome.CANCEL -> Unit
            Outcome.DRAG -> {
                val isSideways = abs(at.x - start.x) >= abs(at.y - start.y)
                var closed = 0f
                var closedDone = false
                var movedAt = down.uptimeMillis
                val liftedAt = trackUntilUp(down.id) { change ->
                    change.consume()
                    val next = onScreen(change.position)
                    velocity.addPosition(change.uptimeMillis, next)
                    movedAt = change.uptimeMillis
                    if (isSideways) {
                        a.onScroll(next.x - at.x)
                    } else if (!closedDone) {
                        closed += (next.y - at.y) * downwardSign
                        if (closed > closePx) {
                            closedDone = true
                            a.onSwipeDown()
                        }
                    }
                    at = next
                }
                // Moves that change nothing never arrive, so the tracker cannot see the finger resting.
                if (isSideways && liftedAt - movedAt <= REST_MILLIS) a.onFling(velocity.calculateVelocity().x)
            }
            null -> {
                a.onHold(down.position)
                trackUntilUp(down.id) { change ->
                    change.consume()
                    a.onHold(change.position)
                }
                a.onHold(null)
            }
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.trackUntilUp(
    id: androidx.compose.ui.input.pointer.PointerId,
    onMove: (PointerInputChange) -> Unit,
): Long {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return 0L
        if (change.changedToUp() || !change.pressed) return change.uptimeMillis
        onMove(change)
    }
}
