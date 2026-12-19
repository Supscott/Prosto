package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs

/** How long a finger rests on a card before the magnifying starts. */
internal const val PREVIEW_HOLD_MILLIS = 180L

private enum class Outcome { TAP, DRAG, CANCEL }

/** What a card's finger does (PRO-574): a tap opens, a rest magnifies, a drag scrolls the dock or lowers it. */
internal class PreviewGestureActions(
    val onTap: () -> Unit,
    val onScroll: (Float) -> Unit,
    val onSwipeDown: () -> Unit,
    val onDragging: (Boolean) -> Unit,
    /** The finger in the card's own coordinates while it magnifies; null when it lifts. */
    val onHold: (Offset?) -> Unit,
)

/** [downwardSign] is `1` when swiping towards the dock's edge is a swipe down (bottom dock), `-1` for a top dock. */
internal fun Modifier.previewGestures(
    key: Any,
    downwardSign: Float,
    closePx: Float,
    actions: () -> PreviewGestureActions,
): Modifier = pointerInput(key, downwardSign) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val a = actions()
        val outcome =
            withTimeoutOrNull(PREVIEW_HOLD_MILLIS) {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull Outcome.CANCEL
                    if (change.changedToUp()) {
                        change.consume()
                        return@withTimeoutOrNull Outcome.TAP
                    }
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull Outcome.DRAG
                }
                @Suppress("UNREACHABLE_CODE")
                Outcome.CANCEL
            }
        when (outcome) {
            Outcome.TAP -> a.onTap()
            Outcome.CANCEL -> Unit
            Outcome.DRAG -> {
                a.onDragging(true)
                var closed = 0f
                var closedDone = false
                trackUntilUp(down.id) { change ->
                    val d = change.positionChange()
                    change.consume()
                    if (abs(d.x) >= abs(d.y)) {
                        a.onScroll(d.x)
                    } else if (!closedDone) {
                        closed += d.y * downwardSign
                        if (closed > closePx) {
                            closedDone = true
                            a.onSwipeDown()
                        }
                    }
                }
                a.onDragging(false)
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
) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return
        if (change.changedToUp() || !change.pressed) return
        onMove(change)
    }
}
